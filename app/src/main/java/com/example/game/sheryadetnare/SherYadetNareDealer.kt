package com.example.game.sheryadetnare

import com.example.game.carddeck.DeckShuffleUtil
import com.example.game.core.GameBinaryReader
import com.example.game.core.GameBinaryWriter
import com.example.game.core.HiddenStateCommitHelper
import com.example.game.core.HiddenStateSealerHook
import com.example.game.core.HpkeHiddenStateSealerHook
import com.example.game.core.SealedPrivateGamePayload
import com.example.governance.PlayerId
import com.example.governance.RoomId
import com.example.security.CryptoSecureRandom
import com.example.security.HpkePublicKey
import com.example.security.PeerId
import com.example.security.PrivatePayloadSealer
import com.example.security.SecurityRandom
import java.nio.ByteBuffer

data class SherYadetNareSealedPromptBundle(
    val fullPrompt: SherYadetNarePrompt,
    val maskedPrompt: SherYadetNarePrompt,
    val salt: ByteArray,
    val commitmentHash: ByteArray,
    val dealerSealedEnvelope: ByteArray,
    val command: SherYadetNareCommand.CommitSealedPrompt
)

data class SherYadetNareOpenedAnswer(
    val coupletId: String,
    val missingPhraseFa: String,
    val correctOptionIndex: Int,
    val hintTextFa: String,
    val salt: ByteArray
)

/**
 * CSPRNG couplet selector & fixed-length padded HPKE dealer for Sher Yadet Nare (`sher_yadet_nare`).
 * - Public Raft state receives only masked hemistichs, shuffled options, and `correctOptionIndex = -1` / `missingPhraseFa = ""`.
 * - Answer commitment is domain-separated SHA-256 bound to `(roomId, gameId, matchId, turnNumber, dealerPlayerId, salt)`.
 * - Secret `(coupletId, missingPhraseFa, correctOptionIndex, hintTextFa, salt)` is sealed to the dealer in a 512-byte padded block.
 */
object SherYadetNareDealer {

    private const val PADDED_ANSWER_VERSION: Int = 1
    const val FIXED_ANSWER_BLOCK_BYTES: Int = 512

    fun dealerAnswerPurpose(matchId: String, turnNumber: Int): String =
        "syn-ans:$matchId:t$turnNumber"

    fun encodeCanonicalAnswer(
        coupletId: String,
        missingPhraseFa: String,
        correctOptionIndex: Int,
        hintTextFa: String
    ): ByteArray {
        val w = GameBinaryWriter()
        w.writeString(coupletId)
        w.writeString(missingPhraseFa)
        w.writeInt(correctOptionIndex)
        w.writeString(hintTextFa)
        return w.toByteArray()
    }

    private fun encodeSealedBody(
        coupletId: String,
        missingPhraseFa: String,
        correctOptionIndex: Int,
        hintTextFa: String,
        salt: ByteArray
    ): ByteArray {
        val w = GameBinaryWriter()
        w.writeString(coupletId)
        w.writeString(missingPhraseFa)
        w.writeInt(correctOptionIndex)
        w.writeString(hintTextFa)
        w.writeBytes(salt)
        return w.toByteArray()
    }

    fun selectAndSealPrompt(
        roomId: RoomId,
        matchId: String,
        turnNumber: Int,
        dealerPlayerId: PlayerId,
        dealerHpkeKey: HpkePublicKey,
        enabledCollections: Set<PoetryCollection>,
        preferredDifficulty: PoetryDifficulty,
        usedCoupletIds: Set<String>,
        nowLogicalMs: Long,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook(),
        random: SecurityRandom = CryptoSecureRandom()
    ): Result<SherYadetNareSealedPromptBundle> {
        val seedLong = ByteBuffer.wrap(random.nextBytes(8)).long
        val couplet = PersianPoetryBank.drawCouplet(
            enabledCollections = enabledCollections,
            preferredDifficulty = preferredDifficulty,
            usedCoupletIds = usedCoupletIds,
            seed = seedLong
        )
        val rawOptions = listOf(couplet.missingPhraseFa) + couplet.distractorsFa
        val shuffledOptions = DeckShuffleUtil.shuffle(rawOptions, random)
        val correctIndex = shuffledOptions.indexOf(couplet.missingPhraseFa)
        val fullPrompt = SherYadetNarePrompt(
            couplet = couplet,
            maskedFirstHemistichFa = couplet.maskedFirstHemistichFa,
            maskedSecondHemistichFa = couplet.maskedSecondHemistichFa,
            optionsFa = shuffledOptions,
            correctOptionIndex = correctIndex
        )
        return sealExplicitPrompt(
            roomId = roomId,
            matchId = matchId,
            turnNumber = turnNumber,
            dealerPlayerId = dealerPlayerId,
            dealerHpkeKey = dealerHpkeKey,
            fullPrompt = fullPrompt,
            nowLogicalMs = nowLogicalMs,
            sealerHook = sealerHook,
            random = random
        )
    }

    fun sealExplicitPrompt(
        roomId: RoomId,
        matchId: String,
        turnNumber: Int,
        dealerPlayerId: PlayerId,
        dealerHpkeKey: HpkePublicKey,
        fullPrompt: SherYadetNarePrompt,
        nowLogicalMs: Long,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook(),
        random: SecurityRandom = CryptoSecureRandom()
    ): Result<SherYadetNareSealedPromptBundle> {
        val c = fullPrompt.couplet
        val salt = HiddenStateCommitHelper.generateSalt(random)
        val commitHash = HiddenStateCommitHelper.computeScopedCommitment(
            roomId = roomId,
            gameId = SherYadetNareConstants.GAME_ID,
            matchId = matchId,
            roundNumber = turnNumber,
            playerId = dealerPlayerId,
            payload = encodeCanonicalAnswer(c.id, c.missingPhraseFa, fullPrompt.correctOptionIndex, c.hintTextFa),
            salt = salt
        )
        val padded = HiddenStateCommitHelper.padToFixedBlock(
            version = PADDED_ANSWER_VERSION,
            payload = encodeSealedBody(c.id, c.missingPhraseFa, fullPrompt.correctOptionIndex, c.hintTextFa, salt),
            blockSize = FIXED_ANSWER_BLOCK_BYTES
        )
        val sealed = sealerHook.sealForPlayer(
            roomId = roomId,
            gameId = SherYadetNareConstants.GAME_ID,
            purpose = dealerAnswerPurpose(matchId, turnNumber),
            recipientPeerId = PeerId(dealerPlayerId.value),
            recipientPublicKeysetBytes = dealerHpkeKey.keysetBytes,
            plaintext = padded
        ).getOrElse { return Result.failure(it) }.ciphertext

        val maskedCouplet = c.copy(
            firstHemistichFa = fullPrompt.maskedFirstHemistichFa,
            secondHemistichFa = fullPrompt.maskedSecondHemistichFa,
            missingPhraseFa = "",
            distractorsFa = emptyList(),
            hintTextFa = ""
        )
        val maskedPrompt = SherYadetNarePrompt(
            couplet = maskedCouplet,
            maskedFirstHemistichFa = fullPrompt.maskedFirstHemistichFa,
            maskedSecondHemistichFa = fullPrompt.maskedSecondHemistichFa,
            optionsFa = fullPrompt.optionsFa,
            correctOptionIndex = -1
        )
        val cmd = SherYadetNareCommand.CommitSealedPrompt(
            turnNumber = turnNumber,
            coupletId = c.id,
            collection = c.collection,
            difficulty = c.difficulty,
            poetNameFa = c.poetNameFa,
            maskedFirstHemistichFa = fullPrompt.maskedFirstHemistichFa,
            maskedSecondHemistichFa = fullPrompt.maskedSecondHemistichFa,
            optionsFa = fullPrompt.optionsFa,
            answerCommitmentHash = commitHash,
            dealerSealedAnswerEnvelope = sealed,
            nowLogicalMs = nowLogicalMs
        )
        return Result.success(
            SherYadetNareSealedPromptBundle(
                fullPrompt = fullPrompt,
                maskedPrompt = maskedPrompt,
                salt = salt,
                commitmentHash = commitHash,
                dealerSealedEnvelope = sealed,
                command = cmd
            )
        )
    }

    fun openSealedAnswer(
        roomId: RoomId,
        matchId: String,
        turnNumber: Int,
        dealerPlayerId: PlayerId,
        ciphertext: ByteArray,
        dealerKeyPair: PrivatePayloadSealer.HpkeRecipientKeyPair,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook()
    ): Result<SherYadetNareOpenedAnswer> =
        sealerHook.openForPlayer(
            roomId = roomId,
            sealedPayload = SealedPrivateGamePayload(
                gameId = SherYadetNareConstants.GAME_ID,
                recipientPeerId = PeerId(dealerPlayerId.value),
                purpose = dealerAnswerPurpose(matchId, turnNumber),
                ciphertext = ciphertext
            ),
            recipientKeyPair = dealerKeyPair
        ).mapCatching { padded ->
            val raw = HiddenStateCommitHelper.unpadFromFixedBlock(padded, PADDED_ANSWER_VERSION)
            val r = GameBinaryReader(raw)
            SherYadetNareOpenedAnswer(
                coupletId = r.readString(),
                missingPhraseFa = r.readString(),
                correctOptionIndex = r.readInt(),
                hintTextFa = r.readString(),
                salt = r.readBytes()
            )
        }
}

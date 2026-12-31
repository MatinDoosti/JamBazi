package com.example.game.pantomime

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

data class PantomimeSealedWordPackage(
    val word: PantomimeWordEntry,
    val salt: ByteArray,
    val sealedWordCiphertext: ByteArray,
    val wordCommitmentHash: ByteArray,
    val command: PantomimeCommand.CommitSealedWord
)

/**
 * CSPRNG word selector and fixed-length padded HPKE sealer for Pantomime (`pantomime`).
 * Ensures every sealed word ciphertext is uniform size (256-byte padded block) regardless of word length,
 * and binds both HPKE AAD and SHA-256 commitment to `(roomId, gameId, matchId, turnNumber, actorPlayerId, salt)`.
 */
object PantomimeWordSealer {

    private const val PADDED_WORD_VERSION: Int = 1
    const val FIXED_WORD_BLOCK_BYTES: Int = 256

    fun wordPurpose(matchId: String, turnNumber: Int, swapIndex: Int): String =
        "word:$matchId:t$turnNumber:sw$swapIndex"

    fun encodeCanonicalWordPayload(
        wordId: String,
        textFa: String,
        category: PantomimeCategory,
        difficulty: PantomimeDifficulty
    ): ByteArray {
        val w = GameBinaryWriter()
        w.writeString(wordId)
        w.writeString(textFa)
        w.writeString(category.wireCode)
        w.writeString(difficulty.wireCode)
        return w.toByteArray()
    }

    private fun encodeSealedBody(
        word: PantomimeWordEntry,
        salt: ByteArray
    ): ByteArray {
        val w = GameBinaryWriter()
        w.writeString(word.id)
        w.writeString(word.textFa)
        w.writeString(word.category.wireCode)
        w.writeString(word.difficulty.wireCode)
        w.writeBytes(salt)
        return w.toByteArray()
    }

    fun selectAndSealWord(
        roomId: RoomId,
        matchId: String,
        turnNumber: Int,
        swapIndex: Int,
        dealerPlayerId: PlayerId,
        actorPlayerId: PlayerId,
        actorHpkeKey: HpkePublicKey,
        category: PantomimeCategory,
        difficulty: PantomimeDifficulty,
        usedWordIds: Set<String>,
        nowLogicalMs: Long,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook(),
        random: SecurityRandom = CryptoSecureRandom()
    ): Result<PantomimeSealedWordPackage> {
        val seedBytes = random.nextBytes(8)
        val seedLong = java.nio.ByteBuffer.wrap(seedBytes).long
        val word = PantomimeWordBank.drawWord(
            category = category,
            difficulty = difficulty,
            usedWordIds = usedWordIds,
            seed = seedLong
        )
        return sealExplicitWord(
            roomId = roomId,
            matchId = matchId,
            turnNumber = turnNumber,
            swapIndex = swapIndex,
            dealerPlayerId = dealerPlayerId,
            actorPlayerId = actorPlayerId,
            actorHpkeKey = actorHpkeKey,
            word = word,
            nowLogicalMs = nowLogicalMs,
            sealerHook = sealerHook,
            random = random
        )
    }

    fun sealExplicitWord(
        roomId: RoomId,
        matchId: String,
        turnNumber: Int,
        swapIndex: Int,
        dealerPlayerId: PlayerId,
        actorPlayerId: PlayerId,
        actorHpkeKey: HpkePublicKey,
        word: PantomimeWordEntry,
        nowLogicalMs: Long,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook(),
        random: SecurityRandom = CryptoSecureRandom()
    ): Result<PantomimeSealedWordPackage> {
        val salt = HiddenStateCommitHelper.generateSalt(random)
        val commitmentPayload = encodeCanonicalWordPayload(word.id, word.textFa, word.category, word.difficulty)
        val wordCommitment = HiddenStateCommitHelper.computeScopedCommitment(
            roomId = roomId,
            gameId = PantomimeConstants.GAME_ID,
            matchId = matchId,
            roundNumber = turnNumber,
            playerId = actorPlayerId,
            payload = commitmentPayload,
            salt = salt
        )
        val padded = HiddenStateCommitHelper.padToFixedBlock(
            version = PADDED_WORD_VERSION,
            payload = encodeSealedBody(word, salt),
            blockSize = FIXED_WORD_BLOCK_BYTES
        )
        val sealed = sealerHook.sealForPlayer(
            roomId = roomId,
            gameId = PantomimeConstants.GAME_ID,
            purpose = wordPurpose(matchId, turnNumber, swapIndex),
            recipientPeerId = PeerId(actorPlayerId.value),
            recipientPublicKeysetBytes = actorHpkeKey.keysetBytes,
            plaintext = padded
        ).getOrElse { return Result.failure(it) }

        val cmd = PantomimeCommand.CommitSealedWord(
            dealerPlayerId = dealerPlayerId,
            category = word.category,
            difficulty = word.difficulty,
            sealedWordForActor = sealed.ciphertext,
            wordCommitmentHash = wordCommitment,
            isSwap = swapIndex > 0,
            nowLogicalMs = nowLogicalMs
        )
        return Result.success(
            PantomimeSealedWordPackage(
                word = word,
                salt = salt,
                sealedWordCiphertext = sealed.ciphertext,
                wordCommitmentHash = wordCommitment,
                command = cmd
            )
        )
    }

    fun openWordForActor(
        roomId: RoomId,
        state: PantomimeState,
        actorPlayerId: PlayerId,
        actorHpkeKeyPair: PrivatePayloadSealer.HpkeRecipientKeyPair,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook()
    ): Result<Pair<PantomimeWordEntry, ByteArray>> {
        if (state.sealedWordForActor.isEmpty()) {
            return Result.failure(IllegalStateException("No sealed Pantomime word available"))
        }
        return sealerHook.openForPlayer(
            roomId = roomId,
            sealedPayload = SealedPrivateGamePayload(
                gameId = PantomimeConstants.GAME_ID,
                recipientPeerId = PeerId(actorPlayerId.value),
                purpose = wordPurpose(state.matchId, state.turnNumber, state.wordSwapCount),
                ciphertext = state.sealedWordForActor
            ),
            recipientKeyPair = actorHpkeKeyPair
        ).mapCatching { padded ->
            val raw = HiddenStateCommitHelper.unpadFromFixedBlock(padded, PADDED_WORD_VERSION)
            val r = GameBinaryReader(raw)
            val id = r.readString()
            val textFa = r.readString()
            val cat = PantomimeCategory.fromWireCode(r.readString())
                ?: throw IllegalArgumentException("Unknown category")
            val diff = PantomimeDifficulty.fromWireCode(r.readString())
                ?: throw IllegalArgumentException("Unknown difficulty")
            val salt = r.readBytes()
            PantomimeWordEntry(id = id, category = cat, difficulty = diff, textFa = textFa) to salt
        }
    }
}

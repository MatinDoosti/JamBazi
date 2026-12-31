package com.example.game.trivia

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

data class TriviaSealedQuestionBundle(
    val fullQuestion: TriviaQuestion,
    val maskedQuestion: TriviaQuestion,
    val salt: ByteArray,
    val commitmentHash: ByteArray,
    val dealerSealedEnvelope: ByteArray,
    val command: TriviaCommand.CommitSealedQuestion
)

data class TriviaOpenedAnswer(
    val questionId: String,
    val correctIndex: Int,
    val funFact: String,
    val salt: ByteArray
)

/**
 * CSPRNG question selector & fixed-length padded HPKE dealer for Trivia (`trivia`).
 * - Public Raft state receives only the prompt, 4 shuffled options, and `correctIndex = -1` / `funFact = ""`.
 * - Answer commitment is domain-separated SHA-256 bound to `(roomId, gameId, matchId, questionIndex + 1, dealerPlayerId, salt)`.
 * - Secret `(questionId, correctIndex, funFact, salt)` is sealed strictly to the dealer's HPKE public key in a 512-byte padded block.
 */
object TriviaQuestionDealer {

    private const val PADDED_ANSWER_VERSION: Int = 1
    const val FIXED_ANSWER_BLOCK_BYTES: Int = 512

    fun dealerAnswerPurpose(matchId: String, questionIndex: Int): String =
        "trivia-ans:$matchId:q$questionIndex"

    fun encodeCanonicalAnswer(questionId: String, correctIndex: Int, funFact: String): ByteArray {
        val w = GameBinaryWriter()
        w.writeString(questionId)
        w.writeInt(correctIndex)
        w.writeString(funFact)
        return w.toByteArray()
    }

    private fun encodeSealedBody(
        questionId: String,
        correctIndex: Int,
        funFact: String,
        salt: ByteArray
    ): ByteArray {
        val w = GameBinaryWriter()
        w.writeString(questionId)
        w.writeInt(correctIndex)
        w.writeString(funFact)
        w.writeBytes(salt)
        return w.toByteArray()
    }

    fun pickAndSealQuestion(
        roomId: RoomId,
        matchId: String,
        questionIndex: Int,
        dealerPlayerId: PlayerId,
        dealerHpkeKey: HpkePublicKey,
        category: TriviaCategory?,
        focusCategories: Set<TriviaCategory>,
        excludeIds: Set<String>,
        timerDurationSeconds: Int,
        isDoublePoints: Boolean,
        nowLogicalMs: Long,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook(),
        random: SecurityRandom = CryptoSecureRandom()
    ): Result<TriviaSealedQuestionBundle> {
        val seedLong = ByteBuffer.wrap(random.nextBytes(8)).long
        val selected = if (category != null) {
            TriviaQuestionBank.pickFreshQuestion(
                category = category,
                excludeIds = excludeIds,
                seed = seedLong
            )
        } else {
            TriviaQuestionBank.buildBalancedDeck(
                count = 1 + excludeIds.size.coerceAtMost(300),
                seed = seedLong,
                focusCategories = focusCategories
            ).firstOrNull { it.id !in excludeIds }
                ?: TriviaQuestionBank.buildBalancedDeck(1, seedLong, focusCategories).firstOrNull()
        } ?: return Result.failure(IllegalStateException("No fresh trivia question available"))

        return sealExplicitQuestion(
            roomId = roomId,
            matchId = matchId,
            questionIndex = questionIndex,
            dealerPlayerId = dealerPlayerId,
            dealerHpkeKey = dealerHpkeKey,
            question = selected,
            timerDurationSeconds = timerDurationSeconds,
            isDoublePoints = isDoublePoints,
            nowLogicalMs = nowLogicalMs,
            sealerHook = sealerHook,
            random = random
        )
    }

    fun sealExplicitQuestion(
        roomId: RoomId,
        matchId: String,
        questionIndex: Int,
        dealerPlayerId: PlayerId,
        dealerHpkeKey: HpkePublicKey,
        question: TriviaQuestion,
        timerDurationSeconds: Int,
        isDoublePoints: Boolean,
        nowLogicalMs: Long,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook(),
        random: SecurityRandom = CryptoSecureRandom()
    ): Result<TriviaSealedQuestionBundle> {
        val salt = HiddenStateCommitHelper.generateSalt(random)
        val commitmentHash = HiddenStateCommitHelper.computeScopedCommitment(
            roomId = roomId,
            gameId = TriviaConstants.GAME_ID,
            matchId = matchId,
            roundNumber = questionIndex + 1,
            playerId = dealerPlayerId,
            payload = encodeCanonicalAnswer(question.id, question.correctIndex, question.funFact),
            salt = salt
        )
        val padded = HiddenStateCommitHelper.padToFixedBlock(
            version = PADDED_ANSWER_VERSION,
            payload = encodeSealedBody(question.id, question.correctIndex, question.funFact, salt),
            blockSize = FIXED_ANSWER_BLOCK_BYTES
        )
        val sealed = sealerHook.sealForPlayer(
            roomId = roomId,
            gameId = TriviaConstants.GAME_ID,
            purpose = dealerAnswerPurpose(matchId, questionIndex),
            recipientPeerId = PeerId(dealerPlayerId.value),
            recipientPublicKeysetBytes = dealerHpkeKey.keysetBytes,
            plaintext = padded
        ).getOrElse { return Result.failure(it) }.ciphertext

        val masked = question.copy(correctIndex = -1, funFact = "")
        val cmd = TriviaCommand.CommitSealedQuestion(
            questionIndex = questionIndex,
            questionId = question.id,
            category = question.category,
            difficulty = question.difficulty,
            prompt = question.prompt,
            options = question.options,
            timerDurationSeconds = timerDurationSeconds,
            isDoublePoints = isDoublePoints,
            answerCommitmentHash = commitmentHash,
            dealerSealedAnswerEnvelope = sealed,
            nowLogicalMs = nowLogicalMs
        )
        return Result.success(
            TriviaSealedQuestionBundle(
                fullQuestion = question,
                maskedQuestion = masked,
                salt = salt,
                commitmentHash = commitmentHash,
                dealerSealedEnvelope = sealed,
                command = cmd
            )
        )
    }

    fun openSealedAnswer(
        roomId: RoomId,
        matchId: String,
        questionIndex: Int,
        dealerPlayerId: PlayerId,
        ciphertext: ByteArray,
        dealerKeyPair: PrivatePayloadSealer.HpkeRecipientKeyPair,
        sealerHook: HiddenStateSealerHook = HpkeHiddenStateSealerHook()
    ): Result<TriviaOpenedAnswer> =
        sealerHook.openForPlayer(
            roomId = roomId,
            sealedPayload = SealedPrivateGamePayload(
                gameId = TriviaConstants.GAME_ID,
                recipientPeerId = PeerId(dealerPlayerId.value),
                purpose = dealerAnswerPurpose(matchId, questionIndex),
                ciphertext = ciphertext
            ),
            recipientKeyPair = dealerKeyPair
        ).mapCatching { padded ->
            val raw = HiddenStateCommitHelper.unpadFromFixedBlock(padded, PADDED_ANSWER_VERSION)
            val r = GameBinaryReader(raw)
            val qId = r.readString()
            val correctIdx = r.readInt()
            val funFact = r.readString()
            val salt = r.readBytes()
            TriviaOpenedAnswer(qId, correctIdx, funFact, salt)
        }
}

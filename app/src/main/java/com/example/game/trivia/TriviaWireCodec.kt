package com.example.game.trivia

import com.example.game.core.GameBinaryReader
import com.example.game.core.GameBinaryWriter
import com.example.game.core.GameCommandCodec
import com.example.raft.model.PayloadEnvelopeCodecException

/**
 * فرمان‌های قطعی ماشین وضعیت و شبکه محلی بازی «اطلاعات عمومی».
 */
sealed interface TriviaCommand {
    data class SubmitAnswer(
        val questionIndex: Int,
        val optionIndex: Int, // 0..3 یا -1 برای پایان زمان
        val elapsedMs: Long,
        val nowLogicalMs: Long = 0L
    ) : TriviaCommand

    data class UseLifeline(
        val lifeline: TriviaLifeline,
        val nowLogicalMs: Long = 0L
    ) : TriviaCommand

    data class PickCategory(
        val category: TriviaCategory,
        val nowLogicalMs: Long = 0L
    ) : TriviaCommand

    data class AdvanceRound(
        val nowLogicalMs: Long = 0L
    ) : TriviaCommand

    data class SelectVariant(
        val variant: TriviaVariant,
        val nowLogicalMs: Long = 0L
    ) : TriviaCommand

    data class TimeoutRound(
        val questionIndex: Int,
        val nowLogicalMs: Long = 0L
    ) : TriviaCommand

    data class CommitSealedQuestion(
        val questionIndex: Int,
        val questionId: String,
        val category: TriviaCategory,
        val difficulty: TriviaDifficulty,
        val prompt: String,
        val options: List<String>,
        val timerDurationSeconds: Int,
        val isDoublePoints: Boolean,
        val answerCommitmentHash: ByteArray,
        val dealerSealedAnswerEnvelope: ByteArray,
        val nowLogicalMs: Long = 0L
    ) : TriviaCommand

    data class RevealQuestionAnswer(
        val questionIndex: Int,
        val correctIndex: Int,
        val funFact: String,
        val salt: ByteArray,
        val nowLogicalMs: Long = 0L
    ) : TriviaCommand

    data class RevealFiftyFifty(
        val questionIndex: Int,
        val targetPlayerId: com.example.governance.PlayerId,
        val eliminatedIndices: Set<Int>,
        val nowLogicalMs: Long = 0L
    ) : TriviaCommand
}

/**
 * کدگذار باینری فشرده Big-Endian با هدر جادویی `JBTR` برای همگام‌سازی بازی «اطلاعات عمومی» روی شبکه محلی.
 *
 * قالب: `[4B MAGIC='JBTR'][4B schemaVersion=1][1B tag][payload...]`
 */
object TriviaWireCodec : GameCommandCodec<TriviaCommand> {

    override val gameId: String = TriviaConstants.GAME_ID
    const val MAGIC: Int = 0x4A425452 // "JBTR"
    override val schemaVersion: Int = 1

    const val MIN_PAYLOAD_BYTES: Int = 9
    const val MAX_PAYLOAD_BYTES: Int = 4_096

    private const val TAG_SUBMIT_ANSWER: Byte = 1
    private const val TAG_USE_LIFELINE: Byte = 2
    private const val TAG_PICK_CATEGORY: Byte = 3
    private const val TAG_ADVANCE_ROUND: Byte = 4
    private const val TAG_SELECT_VARIANT: Byte = 5
    private const val TAG_TIMEOUT_ROUND: Byte = 6
    private const val TAG_COMMIT_SEALED_QUESTION: Byte = 7
    private const val TAG_REVEAL_QUESTION_ANSWER: Byte = 8
    private const val TAG_REVEAL_FIFTY_FIFTY: Byte = 9

    override fun encodePayload(command: TriviaCommand): ByteArray {
        val writer = GameBinaryWriter()
        writer.writeInt(MAGIC)
        writer.writeInt(schemaVersion)

        when (command) {
            is TriviaCommand.SubmitAnswer -> {
                if (command.optionIndex !in -1..3) {
                    throw PayloadEnvelopeCodecException("Invalid Trivia optionIndex: ${command.optionIndex}")
                }
                writer.writeByte(TAG_SUBMIT_ANSWER)
                writer.writeInt(command.questionIndex.coerceAtLeast(0))
                writer.writeByte(command.optionIndex.toByte())
                writer.writeLong(command.elapsedMs.coerceAtLeast(0L))
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is TriviaCommand.UseLifeline -> {
                writer.writeByte(TAG_USE_LIFELINE)
                writer.writeByte(command.lifeline.ordinal.toByte())
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is TriviaCommand.PickCategory -> {
                writer.writeByte(TAG_PICK_CATEGORY)
                writer.writeByte(command.category.ordinal.toByte())
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is TriviaCommand.AdvanceRound -> {
                writer.writeByte(TAG_ADVANCE_ROUND)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is TriviaCommand.SelectVariant -> {
                writer.writeByte(TAG_SELECT_VARIANT)
                writer.writeByte(command.variant.ordinal.toByte())
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is TriviaCommand.TimeoutRound -> {
                writer.writeByte(TAG_TIMEOUT_ROUND)
                writer.writeInt(command.questionIndex.coerceAtLeast(0))
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is TriviaCommand.CommitSealedQuestion -> {
                writer.writeByte(TAG_COMMIT_SEALED_QUESTION)
                writer.writeInt(command.questionIndex.coerceAtLeast(0))
                writer.writeString(command.questionId)
                writer.writeByte(command.category.ordinal.toByte())
                writer.writeByte(command.difficulty.ordinal.toByte())
                writer.writeString(command.prompt)
                writer.writeInt(command.options.size)
                for (opt in command.options) writer.writeString(opt)
                writer.writeInt(command.timerDurationSeconds)
                writer.writeBoolean(command.isDoublePoints)
                writer.writeBytes(command.answerCommitmentHash)
                writer.writeBytes(command.dealerSealedAnswerEnvelope)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is TriviaCommand.RevealQuestionAnswer -> {
                writer.writeByte(TAG_REVEAL_QUESTION_ANSWER)
                writer.writeInt(command.questionIndex.coerceAtLeast(0))
                writer.writeByte(command.correctIndex.toByte())
                writer.writeString(command.funFact)
                writer.writeBytes(command.salt)
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
            is TriviaCommand.RevealFiftyFifty -> {
                writer.writeByte(TAG_REVEAL_FIFTY_FIFTY)
                writer.writeInt(command.questionIndex.coerceAtLeast(0))
                writer.writeString(command.targetPlayerId.value)
                writer.writeInt(command.eliminatedIndices.size)
                for (idx in command.eliminatedIndices.sorted()) writer.writeByte(idx.toByte())
                writer.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
        }
        return writer.toByteArray()
    }

    override fun decodePayload(bytes: ByteArray): TriviaCommand {
        if (bytes.size < MIN_PAYLOAD_BYTES || bytes.size > MAX_PAYLOAD_BYTES) {
            throw PayloadEnvelopeCodecException("Invalid Trivia payload length: ${bytes.size}")
        }
        val reader = GameBinaryReader(bytes)
        val magic = reader.readInt()
        if (magic != MAGIC) {
            throw PayloadEnvelopeCodecException("Invalid Trivia magic header: 0x${magic.toString(16)}")
        }
        val ver = reader.readInt()
        if (ver != schemaVersion) {
            throw PayloadEnvelopeCodecException("Unsupported Trivia wire schemaVersion: $ver")
        }
        val cmd = when (val tag = reader.readByte()) {
            TAG_SUBMIT_ANSWER -> {
                val qIdx = reader.readInt()
                val optIdx = reader.readByte().toInt()
                if (optIdx !in -1..3) {
                    throw PayloadEnvelopeCodecException("Invalid Trivia optionIndex: $optIdx")
                }
                val elapsed = reader.readLong()
                val logical = reader.readLong()
                TriviaCommand.SubmitAnswer(
                    questionIndex = qIdx,
                    optionIndex = optIdx,
                    elapsedMs = elapsed,
                    nowLogicalMs = logical
                )
            }
            TAG_USE_LIFELINE -> {
                val ord = reader.readByte().toInt() and 0xFF
                val lifeline = TriviaLifeline.entries.getOrNull(ord)
                    ?: throw PayloadEnvelopeCodecException("Invalid Trivia lifeline ordinal: $ord")
                TriviaCommand.UseLifeline(lifeline = lifeline, nowLogicalMs = reader.readLong())
            }
            TAG_PICK_CATEGORY -> {
                val ord = reader.readByte().toInt() and 0xFF
                val category = TriviaCategory.entries.getOrNull(ord)
                    ?: throw PayloadEnvelopeCodecException("Invalid Trivia category ordinal: $ord")
                TriviaCommand.PickCategory(category = category, nowLogicalMs = reader.readLong())
            }
            TAG_ADVANCE_ROUND -> TriviaCommand.AdvanceRound(nowLogicalMs = reader.readLong())
            TAG_SELECT_VARIANT -> {
                val ord = reader.readByte().toInt() and 0xFF
                val variant = TriviaVariant.entries.getOrNull(ord)
                    ?: throw PayloadEnvelopeCodecException("Invalid Trivia variant ordinal: $ord")
                TriviaCommand.SelectVariant(variant = variant, nowLogicalMs = reader.readLong())
            }
            TAG_TIMEOUT_ROUND -> {
                val qIdx = reader.readInt()
                TriviaCommand.TimeoutRound(questionIndex = qIdx, nowLogicalMs = reader.readLong())
            }
            TAG_COMMIT_SEALED_QUESTION -> {
                val qIdx = reader.readInt()
                val qId = reader.readString()
                val catOrd = reader.readByte().toInt() and 0xFF
                val category = TriviaCategory.entries.getOrNull(catOrd)
                    ?: throw PayloadEnvelopeCodecException("Invalid Trivia category ordinal: $catOrd")
                val diffOrd = reader.readByte().toInt() and 0xFF
                val difficulty = TriviaDifficulty.entries.getOrNull(diffOrd)
                    ?: throw PayloadEnvelopeCodecException("Invalid Trivia difficulty ordinal: $diffOrd")
                val prompt = reader.readString()
                val optCount = reader.readInt()
                if (optCount != 4) throw PayloadEnvelopeCodecException("Invalid Trivia option count: $optCount")
                val options = List(4) { reader.readString() }
                val timerSec = reader.readInt()
                val isDouble = reader.readBoolean()
                val commitHash = reader.readBytes()
                val sealedEnv = reader.readBytes()
                TriviaCommand.CommitSealedQuestion(
                    questionIndex = qIdx,
                    questionId = qId,
                    category = category,
                    difficulty = difficulty,
                    prompt = prompt,
                    options = options,
                    timerDurationSeconds = timerSec,
                    isDoublePoints = isDouble,
                    answerCommitmentHash = commitHash,
                    dealerSealedAnswerEnvelope = sealedEnv,
                    nowLogicalMs = reader.readLong()
                )
            }
            TAG_REVEAL_QUESTION_ANSWER -> {
                val qIdx = reader.readInt()
                val correctIdx = reader.readByte().toInt()
                if (correctIdx !in 0..3) {
                    throw PayloadEnvelopeCodecException("Invalid Trivia revealed correctIndex: $correctIdx")
                }
                val funFact = reader.readString()
                val salt = reader.readBytes()
                TriviaCommand.RevealQuestionAnswer(
                    questionIndex = qIdx,
                    correctIndex = correctIdx,
                    funFact = funFact,
                    salt = salt,
                    nowLogicalMs = reader.readLong()
                )
            }
            TAG_REVEAL_FIFTY_FIFTY -> {
                val qIdx = reader.readInt()
                val target = com.example.governance.PlayerId(reader.readString())
                val count = reader.readInt()
                if (count !in 1..2) throw PayloadEnvelopeCodecException("Invalid Trivia 50/50 count: $count")
                val eliminated = LinkedHashSet<Int>(count)
                repeat(count) {
                    val idx = reader.readByte().toInt()
                    if (idx !in 0..3) throw PayloadEnvelopeCodecException("Invalid Trivia 50/50 option: $idx")
                    eliminated += idx
                }
                TriviaCommand.RevealFiftyFifty(
                    questionIndex = qIdx,
                    targetPlayerId = target,
                    eliminatedIndices = eliminated,
                    nowLogicalMs = reader.readLong()
                )
            }
            else -> throw PayloadEnvelopeCodecException("Unknown Trivia command tag: $tag")
        }
        if (reader.hasRemaining()) {
            throw PayloadEnvelopeCodecException("Trailing bytes in Trivia payload: ${reader.remaining()} bytes left")
        }
        return cmd
    }
}

package com.example.game.sheryadetnare

import com.example.game.core.GameBinaryReader
import com.example.game.core.GameBinaryWriter
import com.example.game.core.GameCommandCodec
import com.example.governance.PlayerId
import com.example.raft.model.PayloadEnvelopeCodecException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

/**
 * فرمان‌های قطعی ماشین وضعیت بازی «شعر یادت نره».
 */
sealed interface SherYadetNareCommand {
    /**
     * استفاده از راهنما در نوبت فعال:
     * - در حالت ۴گزینه‌ای: حذف قطعی ۲ گزینه نادرست (۵۰/۵۰).
     * - در حالت شفاهی: نمایش سرنخ ادبی و حرف نخست عبارت جاافتاده.
     */
    data class UseHint(
        val actorPlayerId: PlayerId,
        val nowLogicalMs: Long
    ) : SherYadetNareCommand

    /**
     * ثبت گزینه انتخاب‌شده (۰ تا ۳) در حالت ۴گزینه‌ای رقابتی.
     */
    data class SubmitChoice(
        val actorPlayerId: PlayerId,
        val optionIndex: Int,
        val nowLogicalMs: Long
    ) : SherYadetNareCommand

    /**
     * داوری شفاهی گروه در حالت دورهمی و خواندن شفاهی.
     */
    data class JudgeReciteOutcome(
        val judgePlayerId: PlayerId,
        val outcome: ReciteJudgeOutcome,
        val nowLogicalMs: Long
    ) : SherYadetNareCommand

    /**
     * پایان قطعی نوبت در صورت رسیدن ساعت منطقی به مهلت نوبت.
     */
    data class ExpireTurnTimer(
        val expectedTurnNumber: Int,
        val logicalNowMs: Long
    ) : SherYadetNareCommand

    /**
     * رفتن از صفحه نمایش بیت کامل به نوبت بعدی (یا پایان مسابقه).
     */
    data class AdvanceNextTurn(
        val actorPlayerId: PlayerId,
        val nowLogicalMs: Long
    ) : SherYadetNareCommand

    data class CommitSealedPrompt(
        val turnNumber: Int,
        val coupletId: String,
        val collection: PoetryCollection,
        val difficulty: PoetryDifficulty,
        val poetNameFa: String,
        val maskedFirstHemistichFa: String,
        val maskedSecondHemistichFa: String,
        val optionsFa: List<String>,
        val answerCommitmentHash: ByteArray,
        val dealerSealedAnswerEnvelope: ByteArray,
        val nowLogicalMs: Long
    ) : SherYadetNareCommand

    data class RevealTurnAnswer(
        val turnNumber: Int,
        val coupletId: String,
        val missingPhraseFa: String,
        val correctOptionIndex: Int,
        val hintTextFa: String,
        val salt: ByteArray,
        val nowLogicalMs: Long
    ) : SherYadetNareCommand

    data class RevealHint(
        val turnNumber: Int,
        val eliminatedOptionIndices: Set<Int>,
        val hintTextFa: String,
        val firstLetterFa: String,
        val nowLogicalMs: Long
    ) : SherYadetNareCommand
}

/**
 * کدگذار و رمزگشای باینری Big-Endian سخت‌گیرانه برای فرمان‌های «شعر یادت نره» (`JBSY`).
 *
 * ضمانت‌های امنیتی:
 * - بررسی Magic Number (`0x4A425359` = `"JBSY"`) و نسخه اسکیما (`1`).
 * - سقف بایت کل (`MAX_PAYLOAD_BYTES`) و بررسی طول رشته پیش از تخصیص حافظه.
 * - رمزگشایی سخت‌گیرانه UTF-8 و رد کردن بایت‌های اضافی انتهای پیام.
 */
object SherYadetNareBinaryCodec : GameCommandCodec<SherYadetNareCommand> {

    override val gameId: String = SherYadetNareConstants.GAME_ID
    const val MAGIC: Int = 0x4A425359 // "JBSY"
    override val schemaVersion: Int = 1

    const val MAX_PAYLOAD_BYTES: Int = 4_096
    const val MAX_PLAYER_ID_BYTES: Int = 128

    private const val TAG_USE_HINT: Byte = 1
    private const val TAG_SUBMIT_CHOICE: Byte = 2
    private const val TAG_JUDGE_RECITE_OUTCOME: Byte = 3
    private const val TAG_EXPIRE_TURN_TIMER: Byte = 4
    private const val TAG_ADVANCE_NEXT_TURN: Byte = 5
    private const val TAG_COMMIT_SEALED_PROMPT: Byte = 6
    private const val TAG_REVEAL_TURN_ANSWER: Byte = 7
    private const val TAG_REVEAL_HINT: Byte = 8

    override fun encodePayload(command: SherYadetNareCommand): ByteArray {
        val w = GameBinaryWriter()
        w.writeInt(MAGIC)
        w.writeInt(schemaVersion)

        when (command) {
            is SherYadetNareCommand.UseHint -> {
                w.writeByte(TAG_USE_HINT)
                writeBoundedString(w, command.actorPlayerId.value, MAX_PLAYER_ID_BYTES, "actorPlayerId")
                w.writeLong(command.nowLogicalMs)
            }

            is SherYadetNareCommand.SubmitChoice -> {
                w.writeByte(TAG_SUBMIT_CHOICE)
                writeBoundedString(w, command.actorPlayerId.value, MAX_PLAYER_ID_BYTES, "actorPlayerId")
                w.writeInt(command.optionIndex)
                w.writeLong(command.nowLogicalMs)
            }

            is SherYadetNareCommand.JudgeReciteOutcome -> {
                w.writeByte(TAG_JUDGE_RECITE_OUTCOME)
                writeBoundedString(w, command.judgePlayerId.value, MAX_PLAYER_ID_BYTES, "judgePlayerId")
                writeBoundedString(w, command.outcome.wireCode, 32, "outcome")
                w.writeLong(command.nowLogicalMs)
            }

            is SherYadetNareCommand.ExpireTurnTimer -> {
                w.writeByte(TAG_EXPIRE_TURN_TIMER)
                w.writeInt(command.expectedTurnNumber)
                w.writeLong(command.logicalNowMs)
            }

            is SherYadetNareCommand.AdvanceNextTurn -> {
                w.writeByte(TAG_ADVANCE_NEXT_TURN)
                writeBoundedString(w, command.actorPlayerId.value, MAX_PLAYER_ID_BYTES, "actorPlayerId")
                w.writeLong(command.nowLogicalMs)
            }

            is SherYadetNareCommand.CommitSealedPrompt -> {
                w.writeByte(TAG_COMMIT_SEALED_PROMPT)
                w.writeInt(command.turnNumber)
                w.writeString(command.coupletId)
                w.writeByte(command.collection.ordinal.toByte())
                w.writeByte(command.difficulty.ordinal.toByte())
                w.writeString(command.poetNameFa)
                w.writeString(command.maskedFirstHemistichFa)
                w.writeString(command.maskedSecondHemistichFa)
                w.writeInt(command.optionsFa.size)
                for (opt in command.optionsFa) w.writeString(opt)
                w.writeBytes(command.answerCommitmentHash)
                w.writeBytes(command.dealerSealedAnswerEnvelope)
                w.writeLong(command.nowLogicalMs)
            }

            is SherYadetNareCommand.RevealTurnAnswer -> {
                w.writeByte(TAG_REVEAL_TURN_ANSWER)
                w.writeInt(command.turnNumber)
                w.writeString(command.coupletId)
                w.writeString(command.missingPhraseFa)
                w.writeInt(command.correctOptionIndex)
                w.writeString(command.hintTextFa)
                w.writeBytes(command.salt)
                w.writeLong(command.nowLogicalMs)
            }

            is SherYadetNareCommand.RevealHint -> {
                w.writeByte(TAG_REVEAL_HINT)
                w.writeInt(command.turnNumber)
                w.writeInt(command.eliminatedOptionIndices.size)
                for (idx in command.eliminatedOptionIndices.sorted()) w.writeByte(idx.toByte())
                w.writeString(command.hintTextFa)
                w.writeString(command.firstLetterFa)
                w.writeLong(command.nowLogicalMs)
            }
        }

        val bytes = w.toByteArray()
        if (bytes.size > MAX_PAYLOAD_BYTES) {
            throw PayloadEnvelopeCodecException(
                "Encoded SherYadetNare command exceeds max payload bytes (${bytes.size} > $MAX_PAYLOAD_BYTES)"
            )
        }
        return bytes
    }

    override fun decodePayload(bytes: ByteArray): SherYadetNareCommand {
        if (bytes.isEmpty() || bytes.size > MAX_PAYLOAD_BYTES) {
            throw PayloadEnvelopeCodecException(
                "Invalid SherYadetNare payload size: ${bytes.size} (allowed 1..$MAX_PAYLOAD_BYTES)"
            )
        }
        val r = GameBinaryReader(bytes)
        val magic = r.readInt()
        if (magic != MAGIC) {
            throw PayloadEnvelopeCodecException(
                "Invalid SherYadetNare magic: 0x${magic.toString(16)}"
            )
        }
        val version = r.readInt()
        if (version != schemaVersion) {
            throw PayloadEnvelopeCodecException(
                "Unsupported SherYadetNare schema version: $version (expected $schemaVersion)"
            )
        }

        val command = when (val tag = r.readByte()) {
            TAG_USE_HINT -> {
                val actorId = readStrictPlayerId(r, "actorPlayerId")
                val now = r.readLong()
                SherYadetNareCommand.UseHint(actorId, now)
            }

            TAG_SUBMIT_CHOICE -> {
                val actorId = readStrictPlayerId(r, "actorPlayerId")
                val optionIndex = r.readInt()
                val now = r.readLong()
                SherYadetNareCommand.SubmitChoice(actorId, optionIndex, now)
            }

            TAG_JUDGE_RECITE_OUTCOME -> {
                val judgeId = readStrictPlayerId(r, "judgePlayerId")
                val code = readStrictString(r, 32, "outcome")
                val outcome = ReciteJudgeOutcome.fromWireCode(code)
                    ?: throw PayloadEnvelopeCodecException("Unknown ReciteJudgeOutcome code: $code")
                val now = r.readLong()
                SherYadetNareCommand.JudgeReciteOutcome(judgeId, outcome, now)
            }

            TAG_EXPIRE_TURN_TIMER -> {
                val expectedTurn = r.readInt()
                val now = r.readLong()
                SherYadetNareCommand.ExpireTurnTimer(expectedTurn, now)
            }

            TAG_ADVANCE_NEXT_TURN -> {
                val actorId = readStrictPlayerId(r, "actorPlayerId")
                val now = r.readLong()
                SherYadetNareCommand.AdvanceNextTurn(actorId, now)
            }

            TAG_COMMIT_SEALED_PROMPT -> {
                val turnNum = r.readInt()
                val coupletId = r.readString()
                val collOrd = r.readByte().toInt() and 0xFF
                val coll = PoetryCollection.entries.getOrNull(collOrd)
                    ?: throw PayloadEnvelopeCodecException("Invalid PoetryCollection ordinal: $collOrd")
                val diffOrd = r.readByte().toInt() and 0xFF
                val diff = PoetryDifficulty.entries.getOrNull(diffOrd)
                    ?: throw PayloadEnvelopeCodecException("Invalid PoetryDifficulty ordinal: $diffOrd")
                val poet = r.readString()
                val h1 = r.readString()
                val h2 = r.readString()
                val optCount = r.readInt()
                if (optCount !in 1..8) throw PayloadEnvelopeCodecException("Invalid options count: $optCount")
                val opts = List(optCount) { r.readString() }
                val commitHash = r.readBytes()
                val sealedEnv = r.readBytes()
                SherYadetNareCommand.CommitSealedPrompt(
                    turnNumber = turnNum,
                    coupletId = coupletId,
                    collection = coll,
                    difficulty = diff,
                    poetNameFa = poet,
                    maskedFirstHemistichFa = h1,
                    maskedSecondHemistichFa = h2,
                    optionsFa = opts,
                    answerCommitmentHash = commitHash,
                    dealerSealedAnswerEnvelope = sealedEnv,
                    nowLogicalMs = r.readLong()
                )
            }

            TAG_REVEAL_TURN_ANSWER -> {
                val turnNum = r.readInt()
                val coupletId = r.readString()
                val missing = r.readString()
                val correctIdx = r.readInt()
                val hint = r.readString()
                val salt = r.readBytes()
                SherYadetNareCommand.RevealTurnAnswer(
                    turnNumber = turnNum,
                    coupletId = coupletId,
                    missingPhraseFa = missing,
                    correctOptionIndex = correctIdx,
                    hintTextFa = hint,
                    salt = salt,
                    nowLogicalMs = r.readLong()
                )
            }

            TAG_REVEAL_HINT -> {
                val turnNum = r.readInt()
                val elimCount = r.readInt()
                if (elimCount !in 0..3) throw PayloadEnvelopeCodecException("Invalid eliminated count: $elimCount")
                val eliminated = LinkedHashSet<Int>(elimCount)
                repeat(elimCount) {
                    val idx = r.readByte().toInt()
                    if (idx !in 0..3) throw PayloadEnvelopeCodecException("Invalid eliminated index: $idx")
                    eliminated += idx
                }
                val hint = r.readString()
                val firstLetter = r.readString()
                SherYadetNareCommand.RevealHint(
                    turnNumber = turnNum,
                    eliminatedOptionIndices = eliminated,
                    hintTextFa = hint,
                    firstLetterFa = firstLetter,
                    nowLogicalMs = r.readLong()
                )
            }

            else -> throw PayloadEnvelopeCodecException("Unknown SherYadetNare command tag: $tag")
        }

        if (r.hasRemaining()) {
            throw PayloadEnvelopeCodecException(
                "Trailing ${r.remaining()} bytes in SherYadetNare command payload"
            )
        }
        return command
    }

    private fun writeBoundedString(
        writer: GameBinaryWriter,
        value: String,
        maxBytes: Int,
        fieldName: String
    ) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        if (bytes.size > maxBytes) {
            throw PayloadEnvelopeCodecException(
                "Field '$fieldName' exceeds max UTF-8 bytes (${bytes.size} > $maxBytes)"
            )
        }
        writer.writeString(value)
    }

    private fun readStrictPlayerId(reader: GameBinaryReader, fieldName: String): PlayerId {
        val raw = readStrictString(reader, MAX_PLAYER_ID_BYTES, fieldName)
        if (raw.isBlank()) {
            throw PayloadEnvelopeCodecException("Field '$fieldName' must not be blank")
        }
        return PlayerId(raw)
    }

    private fun readStrictString(
        reader: GameBinaryReader,
        maxBytes: Int,
        fieldName: String
    ): String {
        val len = reader.readInt()
        if (len < 0 || len > maxBytes || len > reader.remaining()) {
            throw PayloadEnvelopeCodecException(
                "Invalid length $len for field '$fieldName' (max=$maxBytes, remaining=${reader.remaining()})"
            )
        }
        val rawBytes = ByteArray(len)
        for (i in 0 until len) {
            rawBytes[i] = reader.readByte()
        }
        return try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(rawBytes))
                .toString()
        } catch (e: CharacterCodingException) {
            throw PayloadEnvelopeCodecException("Invalid UTF-8 bytes in field '$fieldName'", e)
        }
    }
}

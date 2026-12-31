package com.example.game.takhtehgachi

import com.example.game.core.GameBinaryReader
import com.example.game.core.GameBinaryWriter
import com.example.game.core.GameCommandCodec
import com.example.governance.PlayerId
import com.example.raft.model.PayloadEnvelopeCodecException

sealed interface TakhtehGachiCommand {
    /**
     * ثبت ۳ گزینه مهروموم‌شده HPKE برای نقاش نوبت توسط پخش‌کننده فنی.
     */
    data class CommitWordChoices(
        val dealerPlayerId: PlayerId,
        val turnNumber: Int,
        val summaries: List<TakhtehGachiWordChoiceSummary>,
        val sealedChoicesForDrawer: ByteArray,
        val nowLogicalMs: Long = 0L
    ) : TakhtehGachiCommand

    /**
     * ثبت محلی ۳ گزینه (صرفاً یک‌گوشی / تک‌نفره / تست واحد؛ روی شبکه ارسال نمی‌شود).
     */
    data class CommitLocalWordChoices(
        val turnNumber: Int,
        val choices: List<TakhtehGachiWord>,
        val nowLogicalMs: Long = 0L
    ) : TakhtehGachiCommand

    /**
     * انتخاب یکی از ۳ گزینه (`0 | 1 | 2`) و آغاز تایمر نقاشی.
     */
    data class SelectWord(
        val drawerPlayerId: PlayerId,
        val turnNumber: Int,
        val choiceIndex: Int,
        val difficulty: TakhtehGachiDifficulty,
        val category: TakhtehGachiCategory,
        val sealedActiveWordForDrawer: ByteArray = ByteArray(0),
        val activeWordCommitmentHash: ByteArray = ByteArray(0),
        val normalizedLength: Int = 0,
        val spaceIndices: List<Int> = emptyList(),
        val wordCount: Int = 1,
        val nowLogicalMs: Long = 0L
    ) : TakhtehGachiCommand

    /**
     * تنها تعویض مجاز واژه در هر نوبت با جریمه `-10` ثانیه از زمان باقی‌مانده.
     */
    data class SwapWord(
        val requesterPlayerId: PlayerId,
        val turnNumber: Int,
        val newDifficulty: TakhtehGachiDifficulty,
        val newCategory: TakhtehGachiCategory,
        val newSealedActiveWordForDrawer: ByteArray = ByteArray(0),
        val newWordCommitmentHash: ByteArray = ByteArray(0),
        val newNormalizedLength: Int = 0,
        val newSpaceIndices: List<Int> = emptyList(),
        val newWordCount: Int = 1,
        val localReplacementWord: TakhtehGachiWord? = null,
        val nowLogicalMs: Long = 0L
    ) : TakhtehGachiCommand

    /**
     * ثبت دسته فشرده و کوانتیزه‌شده حرکات گچ در Raft (`<= 8 KiB/turn`).
     */
    data class CommitStrokeBatch(
        val drawerPlayerId: PlayerId,
        val turnNumber: Int,
        val strokes: List<ChalkStroke>,
        val nowLogicalMs: Long = 0L
    ) : TakhtehGachiCommand

    /**
     * واگردانی آخرین حرکت با ارجاع قطعی به `strokeSeq`.
     */
    data class UndoStroke(
        val drawerPlayerId: PlayerId,
        val turnNumber: Int,
        val expectedStrokeSeq: Int,
        val nowLogicalMs: Long = 0L
    ) : TakhtehGachiCommand

    /**
     * پاک کردن کل تخته (فرمان چند بایتی قطعی).
     */
    data class ClearBoard(
        val drawerPlayerId: PlayerId,
        val turnNumber: Int,
        val nowLogicalMs: Long = 0L
    ) : TakhtehGachiCommand

    /**
     * ارسال حدس متنی در حالت محلی/غیرمهروموم (هرگز متن حدس درست/نزدیک در فید عمومی منعکس نمی‌شود!).
     */
    data class SubmitGuess(
        val guesserPlayerId: PlayerId,
        val turnNumber: Int,
        val guessText: String,
        val nowLogicalMs: Long = 0L
    ) : TakhtehGachiCommand

    /**
     * ثبت نتیجه تاییدشده حدس توسط پخش‌کننده در حالت مهروموم‌شده LAN:
     * در `CORRECT` و `CLOSE_PRIVATE` متن حدس هرگز در Raft یا فید عمومی قرار نمی‌گیرد!
     */
    data class RecordGuessOutcome(
        val dealerPlayerId: PlayerId,
        val guesserPlayerId: PlayerId,
        val turnNumber: Int,
        val outcome: TakhtehGachiGuessOutcome,
        val publicWrongGuessLabel: String = "",
        val nowLogicalMs: Long = 0L
    ) : TakhtehGachiCommand

    /**
     * آشکارسازی ۱ حرف راهنما در ثانیه ۳۰ (یا اختیاری ۶۰) توسط رهبر فنی.
     */
    data class RevealHintLetter(
        val turnNumber: Int,
        val swapCount: Int,
        val charIndex: Int,
        val charValue: Char,
        val isEarlyHint60s: Boolean = false,
        val nowLogicalMs: Long = 0L
    ) : TakhtehGachiCommand

    /**
     * تنها حدس سرقت تیم حریف در پنجره ۱۰ ثانیه‌ای پس از پایان زمان نقاشی.
     */
    data class TeamStealGuess(
        val guesserPlayerId: PlayerId,
        val turnNumber: Int,
        val isCorrect: Boolean,
        val revealedWordFa: String = "",
        val nowLogicalMs: Long = 0L
    ) : TakhtehGachiCommand

    /**
     * شروع یا ثبت رای ابطال نوبت به‌دلیل تقلب (نوشتن حرف/عدد).
     */
    data class CastCheatVote(
        val voterPlayerId: PlayerId,
        val turnNumber: Int,
        val revealedWordFa: String = "",
        val nowLogicalMs: Long = 0L
    ) : TakhtehGachiCommand

    /**
     * اعلام نتیجه تیمی در حالت تیمی یک‌گوشی / تایید میزبان.
     */
    data class MarkTeamResult(
        val actorPlayerId: PlayerId,
        val turnNumber: Int,
        val isCorrect: Boolean,
        val isCheatAnnul: Boolean = false,
        val revealedWordFa: String = "",
        val nowLogicalMs: Long = 0L
    ) : TakhtehGachiCommand

    /**
     * اتمام زمان نقاشی یا سرقت توسط رهبر فنی.
     */
    data class TimeoutPhase(
        val turnNumber: Int,
        val expectedPhaseCode: Int,
        val revealedWordFa: String = "",
        val nowLogicalMs: Long = 0L
    ) : TakhtehGachiCommand

    /**
     * پیشروی به نوبت بعدی یا پایان مسابقه.
     */
    data class AdvanceTurn(
        val completedTurnNumber: Int,
        val nowLogicalMs: Long = 0L
    ) : TakhtehGachiCommand

    /**
     * انتقال ایمن نوبت در صورت عدم بازگشت نقاش پس از مهلت ۱۰ ثانیه.
     */
    data class DisconnectHandoff(
        val turnNumber: Int,
        val disconnectedDrawerId: PlayerId,
        val revealedWordFa: String = "",
        val nowLogicalMs: Long = 0L
    ) : TakhtehGachiCommand

    /**
     * لغو ایمن نوبت در صورت خروج پخش‌کننده فنی.
     */
    data class CancelDealerUnavailable(
        val turnNumber: Int,
        val nowLogicalMs: Long = 0L
    ) : TakhtehGachiCommand
}

/**
 * کدک باینری Big-Endian با هدر جادویی یکتای `JBTG` (`0x4A425447`, `schemaVersion = 1`)
 * برای همگام‌سازی بازی «تخته گچی» درون `JGM1`.
 */
object TakhtehGachiWireCodec : GameCommandCodec<TakhtehGachiCommand> {
    override val gameId: String = TakhtehGachiConstants.GAME_ID
    const val MAGIC: Int = 0x4A425447 // "JBTG"
    override val schemaVersion: Int = 1

    const val MIN_PAYLOAD_BYTES: Int = 9
    const val MAX_PAYLOAD_BYTES: Int = 65_536

    private const val OP_COMMIT_WORD_CHOICES: Byte = 1
    private const val OP_SELECT_WORD: Byte = 2
    private const val OP_SWAP_WORD: Byte = 3
    private const val OP_COMMIT_STROKE_BATCH: Byte = 4
    private const val OP_UNDO_STROKE: Byte = 5
    private const val OP_CLEAR_BOARD: Byte = 6
    private const val OP_SUBMIT_GUESS: Byte = 7
    private const val OP_RECORD_GUESS_OUTCOME: Byte = 8
    private const val OP_REVEAL_HINT_LETTER: Byte = 9
    private const val OP_TEAM_STEAL_GUESS: Byte = 10
    private const val OP_CAST_CHEAT_VOTE: Byte = 11
    private const val OP_MARK_TEAM_RESULT: Byte = 12
    private const val OP_TIMEOUT_PHASE: Byte = 13
    private const val OP_ADVANCE_TURN: Byte = 14
    private const val OP_DISCONNECT_HANDOFF: Byte = 15
    private const val OP_CANCEL_DEALER_UNAVAILABLE: Byte = 16

    override fun encodePayload(command: TakhtehGachiCommand): ByteArray {
        val w = GameBinaryWriter()
        w.writeInt(MAGIC)
        w.writeInt(schemaVersion)
        when (command) {
            is TakhtehGachiCommand.CommitWordChoices -> {
                w.writeByte(OP_COMMIT_WORD_CHOICES)
                w.writeString(command.dealerPlayerId.value)
                w.writeInt(command.turnNumber)
                w.writeInt(command.summaries.size)
                command.summaries.forEach { s ->
                    w.writeInt(s.choiceIndex)
                    w.writeString(s.difficulty.wireCode)
                    w.writeString(s.category.wireCode)
                    w.writeBytes(s.commitmentHash)
                }
                w.writeBytes(command.sealedChoicesForDrawer)
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is TakhtehGachiCommand.CommitLocalWordChoices -> {
                throw PayloadEnvelopeCodecException("CommitLocalWordChoices is local-only and never transmitted on LAN")
            }

            is TakhtehGachiCommand.SelectWord -> {
                w.writeByte(OP_SELECT_WORD)
                w.writeString(command.drawerPlayerId.value)
                w.writeInt(command.turnNumber)
                w.writeInt(command.choiceIndex)
                w.writeString(command.difficulty.wireCode)
                w.writeString(command.category.wireCode)
                w.writeBytes(command.sealedActiveWordForDrawer)
                w.writeBytes(command.activeWordCommitmentHash)
                w.writeInt(command.normalizedLength)
                w.writeInt(command.spaceIndices.size)
                command.spaceIndices.forEach { w.writeInt(it) }
                w.writeInt(command.wordCount)
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is TakhtehGachiCommand.SwapWord -> {
                w.writeByte(OP_SWAP_WORD)
                w.writeString(command.requesterPlayerId.value)
                w.writeInt(command.turnNumber)
                w.writeString(command.newDifficulty.wireCode)
                w.writeString(command.newCategory.wireCode)
                w.writeBytes(command.newSealedActiveWordForDrawer)
                w.writeBytes(command.newWordCommitmentHash)
                w.writeInt(command.newNormalizedLength)
                w.writeInt(command.newSpaceIndices.size)
                command.newSpaceIndices.forEach { w.writeInt(it) }
                w.writeInt(command.newWordCount)
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is TakhtehGachiCommand.CommitStrokeBatch -> {
                val batchBytes = TakhtehGachiStrokeCodec.encodeStrokeBatch(command.strokes)
                if (batchBytes.size > TakhtehGachiStrokeCodec.MAX_TURN_BYTES) {
                    throw PayloadEnvelopeCodecException("Stroke batch exceeds 8 KiB cap (${batchBytes.size} bytes)")
                }
                w.writeByte(OP_COMMIT_STROKE_BATCH)
                w.writeString(command.drawerPlayerId.value)
                w.writeInt(command.turnNumber)
                w.writeBytes(batchBytes)
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is TakhtehGachiCommand.UndoStroke -> {
                w.writeByte(OP_UNDO_STROKE)
                w.writeString(command.drawerPlayerId.value)
                w.writeInt(command.turnNumber)
                w.writeInt(command.expectedStrokeSeq)
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is TakhtehGachiCommand.ClearBoard -> {
                w.writeByte(OP_CLEAR_BOARD)
                w.writeString(command.drawerPlayerId.value)
                w.writeInt(command.turnNumber)
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is TakhtehGachiCommand.SubmitGuess -> {
                w.writeByte(OP_SUBMIT_GUESS)
                w.writeString(command.guesserPlayerId.value)
                w.writeInt(command.turnNumber)
                w.writeString(command.guessText.take(64))
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is TakhtehGachiCommand.RecordGuessOutcome -> {
                w.writeByte(OP_RECORD_GUESS_OUTCOME)
                w.writeString(command.dealerPlayerId.value)
                w.writeString(command.guesserPlayerId.value)
                w.writeInt(command.turnNumber)
                w.writeInt(command.outcome.wireCode)
                // ضمانت ضد نشت: روی سیم، برچسب متن عمومی صرفاً برای حدس غلط مجاز است.
                val safeLabel = if (command.outcome == TakhtehGachiGuessOutcome.WRONG) {
                    command.publicWrongGuessLabel.take(40)
                } else {
                    ""
                }
                w.writeString(safeLabel)
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is TakhtehGachiCommand.RevealHintLetter -> {
                w.writeByte(OP_REVEAL_HINT_LETTER)
                w.writeInt(command.turnNumber)
                w.writeInt(command.swapCount)
                w.writeInt(command.charIndex)
                w.writeInt(command.charValue.code)
                w.writeBoolean(command.isEarlyHint60s)
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is TakhtehGachiCommand.TeamStealGuess -> {
                w.writeByte(OP_TEAM_STEAL_GUESS)
                w.writeString(command.guesserPlayerId.value)
                w.writeInt(command.turnNumber)
                w.writeBoolean(command.isCorrect)
                w.writeString(command.revealedWordFa.take(64))
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is TakhtehGachiCommand.CastCheatVote -> {
                w.writeByte(OP_CAST_CHEAT_VOTE)
                w.writeString(command.voterPlayerId.value)
                w.writeInt(command.turnNumber)
                w.writeString(command.revealedWordFa.take(64))
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is TakhtehGachiCommand.MarkTeamResult -> {
                w.writeByte(OP_MARK_TEAM_RESULT)
                w.writeString(command.actorPlayerId.value)
                w.writeInt(command.turnNumber)
                w.writeBoolean(command.isCorrect)
                w.writeBoolean(command.isCheatAnnul)
                w.writeString(command.revealedWordFa.take(64))
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is TakhtehGachiCommand.TimeoutPhase -> {
                w.writeByte(OP_TIMEOUT_PHASE)
                w.writeInt(command.turnNumber)
                w.writeInt(command.expectedPhaseCode)
                w.writeString(command.revealedWordFa.take(64))
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is TakhtehGachiCommand.AdvanceTurn -> {
                w.writeByte(OP_ADVANCE_TURN)
                w.writeInt(command.completedTurnNumber)
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is TakhtehGachiCommand.DisconnectHandoff -> {
                w.writeByte(OP_DISCONNECT_HANDOFF)
                w.writeInt(command.turnNumber)
                w.writeString(command.disconnectedDrawerId.value)
                w.writeString(command.revealedWordFa.take(64))
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }

            is TakhtehGachiCommand.CancelDealerUnavailable -> {
                w.writeByte(OP_CANCEL_DEALER_UNAVAILABLE)
                w.writeInt(command.turnNumber)
                w.writeLong(command.nowLogicalMs.coerceAtLeast(0L))
            }
        }
        val out = w.toByteArray()
        if (out.size > MAX_PAYLOAD_BYTES) {
            throw PayloadEnvelopeCodecException("JBTG payload exceeds $MAX_PAYLOAD_BYTES bytes: ${out.size}")
        }
        return out
    }

    override fun decodePayload(bytes: ByteArray): TakhtehGachiCommand {
        if (bytes.size < MIN_PAYLOAD_BYTES || bytes.size > MAX_PAYLOAD_BYTES) {
            throw PayloadEnvelopeCodecException("Invalid JBTG payload length: ${bytes.size}")
        }
        val r = GameBinaryReader(bytes)
        val magic = r.readInt()
        if (magic != MAGIC) {
            throw PayloadEnvelopeCodecException("Invalid JBTG magic: 0x${magic.toString(16)}")
        }
        val version = r.readInt()
        if (version != schemaVersion) {
            throw PayloadEnvelopeCodecException("Unsupported JBTG schema version: $version")
        }
        val op = r.readByte()
        val cmd = when (op) {
            OP_COMMIT_WORD_CHOICES -> {
                val dealer = PlayerId(r.readString())
                val turn = r.readInt()
                val count = readBoundedCount(r, TakhtehGachiConstants.WORD_CHOICE_COUNT, "choices")
                val summaries = List(count) {
                    val idx = r.readInt()
                    val diff = TakhtehGachiDifficulty.fromWireCode(r.readString())
                        ?: throw PayloadEnvelopeCodecException("Invalid difficulty")
                    val cat = TakhtehGachiCategory.fromWireCode(r.readString())
                        ?: throw PayloadEnvelopeCodecException("Invalid category")
                    val hash = r.readBytes()
                    TakhtehGachiWordChoiceSummary(idx, diff, cat, hash)
                }
                val sealed = r.readBytes()
                val nowMs = r.readLong()
                TakhtehGachiCommand.CommitWordChoices(dealer, turn, summaries, sealed, nowMs)
            }

            OP_SELECT_WORD -> {
                val drawer = PlayerId(r.readString())
                val turn = r.readInt()
                val idx = r.readInt()
                val diff = TakhtehGachiDifficulty.fromWireCode(r.readString())
                    ?: throw PayloadEnvelopeCodecException("Invalid difficulty")
                val cat = TakhtehGachiCategory.fromWireCode(r.readString())
                    ?: throw PayloadEnvelopeCodecException("Invalid category")
                val sealed = r.readBytes()
                val hash = r.readBytes()
                val normLen = r.readInt()
                val spCount = readBoundedCount(r, 64, "spaceIndices")
                val spaces = List(spCount) { r.readInt() }
                val wordCount = r.readInt()
                val nowMs = r.readLong()
                TakhtehGachiCommand.SelectWord(
                    drawerPlayerId = drawer,
                    turnNumber = turn,
                    choiceIndex = idx,
                    difficulty = diff,
                    category = cat,
                    sealedActiveWordForDrawer = sealed,
                    activeWordCommitmentHash = hash,
                    normalizedLength = normLen,
                    spaceIndices = spaces,
                    wordCount = wordCount,
                    nowLogicalMs = nowMs
                )
            }

            OP_SWAP_WORD -> {
                val req = PlayerId(r.readString())
                val turn = r.readInt()
                val diff = TakhtehGachiDifficulty.fromWireCode(r.readString())
                    ?: throw PayloadEnvelopeCodecException("Invalid difficulty")
                val cat = TakhtehGachiCategory.fromWireCode(r.readString())
                    ?: throw PayloadEnvelopeCodecException("Invalid category")
                val sealed = r.readBytes()
                val hash = r.readBytes()
                val normLen = r.readInt()
                val spCount = readBoundedCount(r, 64, "spaceIndices")
                val spaces = List(spCount) { r.readInt() }
                val wordCount = r.readInt()
                val nowMs = r.readLong()
                TakhtehGachiCommand.SwapWord(
                    requesterPlayerId = req,
                    turnNumber = turn,
                    newDifficulty = diff,
                    newCategory = cat,
                    newSealedActiveWordForDrawer = sealed,
                    newWordCommitmentHash = hash,
                    newNormalizedLength = normLen,
                    newSpaceIndices = spaces,
                    newWordCount = wordCount,
                    nowLogicalMs = nowMs
                )
            }

            OP_COMMIT_STROKE_BATCH -> {
                val drawer = PlayerId(r.readString())
                val turn = r.readInt()
                val batchBytes = r.readBytes()
                if (batchBytes.size > TakhtehGachiStrokeCodec.MAX_TURN_BYTES) {
                    throw PayloadEnvelopeCodecException("Stroke batch exceeds 8 KiB cap")
                }
                val strokes = runCatching { TakhtehGachiStrokeCodec.decodeStrokeBatch(batchBytes) }
                    .getOrElse { throw PayloadEnvelopeCodecException("Invalid stroke batch: ${it.message}") }
                val nowMs = r.readLong()
                TakhtehGachiCommand.CommitStrokeBatch(drawer, turn, strokes, nowMs)
            }

            OP_UNDO_STROKE -> TakhtehGachiCommand.UndoStroke(
                drawerPlayerId = PlayerId(r.readString()),
                turnNumber = r.readInt(),
                expectedStrokeSeq = r.readInt(),
                nowLogicalMs = r.readLong()
            )

            OP_CLEAR_BOARD -> TakhtehGachiCommand.ClearBoard(
                drawerPlayerId = PlayerId(r.readString()),
                turnNumber = r.readInt(),
                nowLogicalMs = r.readLong()
            )

            OP_SUBMIT_GUESS -> TakhtehGachiCommand.SubmitGuess(
                guesserPlayerId = PlayerId(r.readString()),
                turnNumber = r.readInt(),
                guessText = r.readString(),
                nowLogicalMs = r.readLong()
            )

            OP_RECORD_GUESS_OUTCOME -> {
                val dealer = PlayerId(r.readString())
                val guesser = PlayerId(r.readString())
                val turn = r.readInt()
                val outcome = TakhtehGachiGuessOutcome.fromWireCode(r.readInt())
                val label = r.readString()
                val nowMs = r.readLong()
                TakhtehGachiCommand.RecordGuessOutcome(
                    dealerPlayerId = dealer,
                    guesserPlayerId = guesser,
                    turnNumber = turn,
                    outcome = outcome,
                    publicWrongGuessLabel = if (outcome == TakhtehGachiGuessOutcome.WRONG) label else "",
                    nowLogicalMs = nowMs
                )
            }

            OP_REVEAL_HINT_LETTER -> TakhtehGachiCommand.RevealHintLetter(
                turnNumber = r.readInt(),
                swapCount = r.readInt(),
                charIndex = r.readInt(),
                charValue = r.readInt().coerceIn(0, 0xFFFF).toChar(),
                isEarlyHint60s = r.readBoolean(),
                nowLogicalMs = r.readLong()
            )

            OP_TEAM_STEAL_GUESS -> TakhtehGachiCommand.TeamStealGuess(
                guesserPlayerId = PlayerId(r.readString()),
                turnNumber = r.readInt(),
                isCorrect = r.readBoolean(),
                revealedWordFa = r.readString(),
                nowLogicalMs = r.readLong()
            )

            OP_CAST_CHEAT_VOTE -> TakhtehGachiCommand.CastCheatVote(
                voterPlayerId = PlayerId(r.readString()),
                turnNumber = r.readInt(),
                revealedWordFa = r.readString(),
                nowLogicalMs = r.readLong()
            )

            OP_MARK_TEAM_RESULT -> TakhtehGachiCommand.MarkTeamResult(
                actorPlayerId = PlayerId(r.readString()),
                turnNumber = r.readInt(),
                isCorrect = r.readBoolean(),
                isCheatAnnul = r.readBoolean(),
                revealedWordFa = r.readString(),
                nowLogicalMs = r.readLong()
            )

            OP_TIMEOUT_PHASE -> TakhtehGachiCommand.TimeoutPhase(
                turnNumber = r.readInt(),
                expectedPhaseCode = r.readInt(),
                revealedWordFa = r.readString(),
                nowLogicalMs = r.readLong()
            )

            OP_ADVANCE_TURN -> TakhtehGachiCommand.AdvanceTurn(
                completedTurnNumber = r.readInt(),
                nowLogicalMs = r.readLong()
            )

            OP_DISCONNECT_HANDOFF -> TakhtehGachiCommand.DisconnectHandoff(
                turnNumber = r.readInt(),
                disconnectedDrawerId = PlayerId(r.readString()),
                revealedWordFa = r.readString(),
                nowLogicalMs = r.readLong()
            )

            OP_CANCEL_DEALER_UNAVAILABLE -> TakhtehGachiCommand.CancelDealerUnavailable(
                turnNumber = r.readInt(),
                nowLogicalMs = r.readLong()
            )

            else -> throw PayloadEnvelopeCodecException("Unknown JBTG opcode: $op")
        }
        if (r.hasRemaining()) {
            throw PayloadEnvelopeCodecException("Unexpected trailing bytes in JBTG frame (${r.remaining()})")
        }
        return cmd
    }

    private fun readBoundedCount(r: GameBinaryReader, max: Int, label: String): Int {
        val count = r.readInt()
        if (count < 0 || count > max) {
            throw PayloadEnvelopeCodecException("Invalid JBTG $label count: $count (max=$max)")
        }
        return count
    }
}

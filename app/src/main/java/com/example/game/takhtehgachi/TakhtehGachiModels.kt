package com.example.game.takhtehgachi

import com.example.core.gameapi.ConfigValidationResult
import com.example.game.esmfamil.PersianWordNormalizer
import com.example.governance.PlayerId

/**
 * ثابت‌ها و کلیدهای پیکربندی بازی #۲۶: «تخته گچی» (`takhteh_gachi` / `JBTG`).
 */
object TakhtehGachiConstants {
    const val GAME_ID: String = "takhteh_gachi"
    const val TEAM_MIN_PLAYERS: Int = 4
    const val TEAM_MAX_PLAYERS: Int = 12
    const val INDIVIDUAL_MIN_PLAYERS: Int = 3
    const val INDIVIDUAL_MAX_PLAYERS: Int = 10
    const val MIN_PLAYERS: Int = 3
    const val MAX_PLAYERS: Int = 12

    const val DEFAULT_DRAW_DURATION_SEC: Int = 90
    const val DEFAULT_TURNS_PER_PLAYER: Int = 2
    const val WORD_SWAP_PENALTY_MS: Long = 10_000L
    const val STEAL_WINDOW_MS: Long = 10_000L
    const val HINT_REVEAL_AT_REMAINING_MS: Long = 30_000L
    const val OPTIONAL_EARLY_HINT_AT_REMAINING_MS: Long = 60_000L
    const val DISCONNECT_GRACE_MS: Long = 10_000L
    const val TURN_RESULTS_AUTO_ADVANCE_MS: Long = 4_200L
    const val WORD_SELECT_TIMEOUT_MS: Long = 15_000L
    const val MAX_SWAPS_PER_TURN: Int = 1
    const val WORD_CHOICE_COUNT: Int = 3
    const val MAX_CUSTOM_WORDS: Int = 100
    const val MAX_CUSTOM_WORD_LENGTH: Int = 36

    // امتیازهای حالت انفرادی
    val INDIVIDUAL_FINISH_POINTS: IntArray = intArrayOf(10, 8, 6, 5)
    const val INDIVIDUAL_DRAWER_BONUS_PER_CORRECT: Int = 2
    const val CHEAT_PENALTY_PRO: Int = -1

    // کلیدهای پیکربندی
    const val KEY_MODE: String = "mode"
    const val KEY_DRAW_DURATION_SEC: String = "draw_duration_sec"
    const val KEY_TURNS_PER_PLAYER: String = "turns_per_player"
    const val KEY_BOARD_THEME: String = "board_theme"
    const val KEY_EARLY_HINT_60S: String = "early_hint_60s"
    const val KEY_CHEAT_PENALTY: String = "cheat_penalty_minus_one"
    const val KEY_CUSTOM_WORDS: String = "custom_words"
    const val KEY_ENABLED_CATEGORIES: String = "enabled_categories"
}

enum class TakhtehGachiMode(
    val wireCode: String,
    val titleFa: String,
    val subtitleFa: String,
    val minPlayers: Int,
    val maxPlayers: Int,
    val isTeamMode: Boolean
) {
    TEAM_LIVE(
        wireCode = "team_live",
        titleFa = "تیمی زنده",
        subtitleFa = "۴ تا ۱۲ نفر در ۲ تیم — نقاشی همگام روی همه گوشی‌ها + فرصت سرقت ۱۰ ثانیه‌ای",
        minPlayers = TakhtehGachiConstants.TEAM_MIN_PLAYERS,
        maxPlayers = TakhtehGachiConstants.TEAM_MAX_PLAYERS,
        isTeamMode = true
    ),
    TEAM_PASS_AND_PLAY(
        wireCode = "team_pnp",
        titleFa = "تیمی یک‌گوشی",
        subtitleFa = "۴ تا ۱۲ نفر با یک گوشی رو به تیم — بدون نیاز به تایپ",
        minPlayers = TakhtehGachiConstants.TEAM_MIN_PLAYERS,
        maxPlayers = TakhtehGachiConstants.TEAM_MAX_PLAYERS,
        isTeamMode = true
    ),
    INDIVIDUAL_TYPING(
        wireCode = "individual",
        titleFa = "انفرادی تایپی",
        subtitleFa = "۳ تا ۱۰ نفر — حدس تایپی روی گوشی، امتیاز ۱۰/۸/۶/۵ + ۲ برای نقاش",
        minPlayers = TakhtehGachiConstants.INDIVIDUAL_MIN_PLAYERS,
        maxPlayers = TakhtehGachiConstants.INDIVIDUAL_MAX_PLAYERS,
        isTeamMode = false
    );

    companion object {
        fun fromWireCode(code: String?): TakhtehGachiMode =
            entries.firstOrNull { it.wireCode == code } ?: TEAM_LIVE
    }
}

enum class TakhtehGachiBoardTheme(val wireCode: String, val titleFa: String) {
    GREEN("green", "تخته سبز کلاسیک"),
    BLACK("black", "تخته مشکی مدرن");

    companion object {
        fun fromWireCode(code: String?): TakhtehGachiBoardTheme =
            entries.firstOrNull { it.wireCode == code } ?: GREEN
    }
}

enum class TakhtehGachiDifficulty(
    val wireCode: String,
    val titleFa: String,
    val teamPoints: Int
) {
    EASY("easy", "آسان", 1),
    MEDIUM("medium", "متوسط", 2),
    HARD("hard", "سخت", 3);

    companion object {
        fun fromWireCode(code: String?): TakhtehGachiDifficulty? =
            entries.firstOrNull { it.wireCode == code }
    }
}

enum class TakhtehGachiCategory(
    val wireCode: String,
    val titleFa: String
) {
    ANIMALS("animals", "حیوانات"),
    OBJECTS("objects", "اشیاء و ابزار"),
    FOOD("food", "غذا و خوراکی"),
    JOBS("jobs", "مشاغل"),
    PLACES("places", "مکان‌ها"),
    PROVERBS("proverbs", "ضرب‌المثل‌های فارسی"),
    MOVIES("movies", "فیلم و سریال"),
    ACTIONS("actions", "افعال و مفاهیم"),
    CUSTOM("custom", "واژگان دلخواه");

    companion object {
        val BUILT_IN: List<TakhtehGachiCategory> = entries.filter { it != CUSTOM }

        fun fromWireCode(code: String?): TakhtehGachiCategory? =
            entries.firstOrNull { it.wireCode == code }
    }
}

enum class TakhtehGachiPhase {
    WORD_CHOICES_PENDING,
    WORD_SELECTION,
    DRAWING,
    STEAL_WINDOW,
    TURN_RESULTS,
    MATCH_FINISHED
}

enum class TakhtehGachiTeam(val index: Int, val titleFa: String) {
    TEAM_A(0, "تیم آبی"),
    TEAM_B(1, "تیم طلایی");

    fun opposite(): TakhtehGachiTeam = if (this == TEAM_A) TEAM_B else TEAM_A

    companion object {
        fun fromIndex(index: Int): TakhtehGachiTeam = if (index == 1) TEAM_B else TEAM_A
    }
}

enum class TakhtehGachiGuessOutcome(val wireCode: Int) {
    WRONG(0),
    CLOSE_PRIVATE(1),
    CORRECT(2);

    companion object {
        fun fromWireCode(code: Int): TakhtehGachiGuessOutcome =
            entries.firstOrNull { it.wireCode == code } ?: WRONG
    }
}

enum class TakhtehGachiTurnEndReason(val wireCode: Int, val titleFa: String) {
    ALL_GUESSED(1, "همه درست حدس زدند!"),
    TEAM_GUESSED(2, "تیم درست حدس زد!"),
    TEAM_STOLEN(3, "سرقت موفق تیم حریف!"),
    STEAL_MISSED(4, "فرصت سرقت از دست رفت"),
    TIMEOUT(5, "زمان نقاشی تمام شد"),
    CHEAT_ANNULLED(6, "دور به‌دلیل تقلب باطل شد"),
    DRAWER_DISCONNECTED(7, "نقاش از بازی خارج شد"),
    DEALER_UNAVAILABLE(8, "پخش‌کننده در دسترس نیست");

    companion object {
        fun fromWireCode(code: Int): TakhtehGachiTurnEndReason =
            entries.firstOrNull { it.wireCode == code } ?: TIMEOUT
    }
}

data class TakhtehGachiWord(
    val id: String,
    val textFa: String,
    val category: TakhtehGachiCategory,
    val difficulty: TakhtehGachiDifficulty,
    val synonymsFa: List<String> = emptyList(),
    val hintTagFa: String = category.titleFa
)

data class TakhtehGachiWordChoiceSummary(
    val choiceIndex: Int,
    val difficulty: TakhtehGachiDifficulty,
    val category: TakhtehGachiCategory,
    val commitmentHash: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TakhtehGachiWordChoiceSummary) return false
        return choiceIndex == other.choiceIndex &&
            difficulty == other.difficulty &&
            category == other.category &&
            commitmentHash.contentEquals(other.commitmentHash)
    }

    override fun hashCode(): Int {
        var r = choiceIndex
        r = 31 * r + difficulty.hashCode()
        r = 31 * r + category.hashCode()
        r = 31 * r + commitmentHash.contentHashCode()
        return r
    }
}

/**
 * نقطه کوانتیزه‌شده در فضای نرمال‌شده `[0..1000]` (مستقل از اندازه صفحه و نسبت تصویر).
 */
data class ChalkPoint(
    val x: Int,
    val y: Int
)

/**
 * یک حرکت گچ یا پاک‌کن ذخیره‌شده با `strokeSeq` قطعی برای همگام‌سازی Undo/Clear.
 */
data class ChalkStroke(
    val strokeSeq: Int,
    val colorIndex: Int, // 0..6 (white + 6 pastels)
    val widthIndex: Int, // 0=fine, 1=medium, 2=bold
    val isEraser: Boolean,
    val points: List<ChalkPoint>
)

/**
 * پیام رویداد عمومی ایمن (هرگز حدس درست یا نزدیک در این پیام قرار نمی‌گیرد!).
 */
data class TakhtehGachiFeedEvent(
    val eventSeq: Int,
    val textFa: String,
    val kind: Kind
) {
    enum class Kind {
        INFO,
        WRONG_GUESS_PUBLIC,
        CORRECT_ANNOUNCEMENT,
        HINT_REVEALED,
        CHEAT_VOTE,
        DISCONNECT,
        SWAP_PENALTY
    }
}

data class TakhtehGachiTurnResult(
    val turnNumber: Int,
    val drawerPlayerId: PlayerId,
    val drawerTeamIndex: Int?,
    val revealedWordFa: String,
    val difficulty: TakhtehGachiDifficulty,
    val endReason: TakhtehGachiTurnEndReason,
    val pointsDeltaByPlayer: Map<PlayerId, Int>,
    val teamPointsDelta: Map<Int, Int>,
    val correctGuessersInOrder: List<PlayerId>,
    val stealingTeamIndex: Int?
)

data class TakhtehGachiConfig(
    val mode: TakhtehGachiMode = TakhtehGachiMode.TEAM_LIVE,
    val drawDurationSec: Int = TakhtehGachiConstants.DEFAULT_DRAW_DURATION_SEC,
    val turnsPerPlayer: Int = TakhtehGachiConstants.DEFAULT_TURNS_PER_PLAYER,
    val boardTheme: TakhtehGachiBoardTheme = TakhtehGachiBoardTheme.GREEN,
    val earlyHint60s: Boolean = false,
    val cheatPenaltyMinusOne: Boolean = false,
    val enabledCategories: Set<TakhtehGachiCategory> = TakhtehGachiCategory.BUILT_IN.toSet(),
    val customWords: List<String> = emptyList()
) {
    val drawDurationMs: Long get() = drawDurationSec * 1_000L

    fun toRawConfigMap(): Map<String, String> = mapOf(
        TakhtehGachiConstants.KEY_MODE to mode.wireCode,
        TakhtehGachiConstants.KEY_DRAW_DURATION_SEC to drawDurationSec.toString(),
        TakhtehGachiConstants.KEY_TURNS_PER_PLAYER to turnsPerPlayer.toString(),
        TakhtehGachiConstants.KEY_BOARD_THEME to boardTheme.wireCode,
        TakhtehGachiConstants.KEY_EARLY_HINT_60S to earlyHint60s.toString(),
        TakhtehGachiConstants.KEY_CHEAT_PENALTY to cheatPenaltyMinusOne.toString(),
        TakhtehGachiConstants.KEY_ENABLED_CATEGORIES to enabledCategories
            .sortedBy { it.ordinal }
            .joinToString(",") { it.wireCode },
        TakhtehGachiConstants.KEY_CUSTOM_WORDS to customWords.joinToString("\n")
    )

    fun validate(playerCount: Int): ConfigValidationResult {
        val errors = ArrayList<String>()
        if (playerCount < TakhtehGachiConstants.MIN_PLAYERS || playerCount > TakhtehGachiConstants.MAX_PLAYERS) {
            errors += "بازی «تخته گچی» نیازمند ${TakhtehGachiConstants.MIN_PLAYERS} تا ${TakhtehGachiConstants.MAX_PLAYERS} بازیکن است (تیمی ۴ تا ۱۲، انفرادی ۳ تا ۱۰)."
        }
        if (drawDurationSec !in listOf(60, 90, 120)) {
            errors += "زمان نقاشی باید ۶۰، ۹۰ یا ۱۲۰ ثانیه باشد."
        }
        if (turnsPerPlayer !in 1..3) {
            errors += "تعداد نوبت نقاشی هر بازیکن باید بین ۱ تا ۳ باشد."
        }
        if (enabledCategories.isEmpty() && customWords.isEmpty()) {
            errors += "حداقل یک دسته‌بندی یا واژه دلخواه باید فعال باشد."
        }
        if (customWords.size > TakhtehGachiConstants.MAX_CUSTOM_WORDS) {
            errors += "حداکثر ${TakhtehGachiConstants.MAX_CUSTOM_WORDS} واژه دلخواه مجاز است."
        }
        return if (errors.isEmpty()) ConfigValidationResult.Valid else ConfigValidationResult.Invalid(errors)
    }

    companion object {
        fun parseCustomWords(raw: String?): List<String> {
            if (raw.isNullOrBlank()) return emptyList()
            val seen = HashSet<String>()
            val out = ArrayList<String>()
            raw.split('\n', ',', '،', ';')
                .map { it.trim() }
                .filter { it.length in 2..TakhtehGachiConstants.MAX_CUSTOM_WORD_LENGTH }
                .forEach { candidate ->
                    val norm = PersianWordNormalizer.normalize(candidate)
                    if (norm.length >= 2 && seen.add(norm)) {
                        out += candidate
                    }
                }
            return out.take(TakhtehGachiConstants.MAX_CUSTOM_WORDS)
        }

        fun fromRawConfigMap(raw: Map<String, String>): Result<TakhtehGachiConfig> = runCatching {
            val mode = TakhtehGachiMode.fromWireCode(raw[TakhtehGachiConstants.KEY_MODE])
            val duration = raw[TakhtehGachiConstants.KEY_DRAW_DURATION_SEC]?.toIntOrNull()
                ?.takeIf { it in listOf(60, 90, 120) } ?: TakhtehGachiConstants.DEFAULT_DRAW_DURATION_SEC
            val turns = raw[TakhtehGachiConstants.KEY_TURNS_PER_PLAYER]?.toIntOrNull()?.coerceIn(1, 3)
                ?: TakhtehGachiConstants.DEFAULT_TURNS_PER_PLAYER
            val theme = TakhtehGachiBoardTheme.fromWireCode(raw[TakhtehGachiConstants.KEY_BOARD_THEME])
            val earlyHint = raw[TakhtehGachiConstants.KEY_EARLY_HINT_60S]?.toBooleanStrictOrNull() ?: false
            val cheatPenalty = raw[TakhtehGachiConstants.KEY_CHEAT_PENALTY]?.toBooleanStrictOrNull() ?: false
            val rawCats = raw[TakhtehGachiConstants.KEY_ENABLED_CATEGORIES]
            val categories = if (rawCats.isNullOrBlank()) {
                TakhtehGachiCategory.BUILT_IN.toSet()
            } else {
                rawCats.split(',')
                    .mapNotNull { TakhtehGachiCategory.fromWireCode(it.trim()) }
                    .filter { it != TakhtehGachiCategory.CUSTOM }
                    .toSet()
                    .ifEmpty { TakhtehGachiCategory.BUILT_IN.toSet() }
            }
            val customWords = parseCustomWords(raw[TakhtehGachiConstants.KEY_CUSTOM_WORDS])
            TakhtehGachiConfig(
                mode = mode,
                drawDurationSec = duration,
                turnsPerPlayer = turns,
                boardTheme = theme,
                earlyHint60s = earlyHint,
                cheatPenaltyMinusOne = cheatPenalty,
                enabledCategories = categories,
                customWords = customWords
            )
        }
    }
}

/**
 * وضعیت کامل و قطعی بازی «تخته گچی» درون Raft.
 * - `sealedChoicesForDrawer` و `sealedActiveWordForDrawer` صرفاً به کلید HPKE نقاش قفل هستند.
 * - `activeWordPlaintextLocalOnly` در حالت مهروموم‌شده LAN همیشه تهی (`""`) است!
 */
data class TakhtehGachiState(
    val matchId: String,
    val config: TakhtehGachiConfig,
    val phase: TakhtehGachiPhase,
    val isSealedMode: Boolean,
    val seatOrder: List<PlayerId>,
    val displayNames: Map<PlayerId, String>,
    val teamByPlayer: Map<PlayerId, Int>,
    val totalTurnsPlanned: Int,
    val turnNumber: Int, // 1-based
    val drawerPlayerId: PlayerId,
    val dealerPlayerId: PlayerId?,
    val swapCount: Int, // 0 or 1
    val usedWordIds: Set<String>,
    val wordChoices: List<TakhtehGachiWordChoiceSummary>,
    val sealedChoicesForDrawer: ByteArray,
    val selectedChoiceIndex: Int?,
    val activeDifficulty: TakhtehGachiDifficulty?,
    val activeCategory: TakhtehGachiCategory?,
    val sealedActiveWordForDrawer: ByteArray,
    val activeWordCommitmentHash: ByteArray,
    val activeWordLengthChars: Int,
    val activeWordSpaceIndices: List<Int>,
    val activeWordWordCount: Int,
    val revealedHintIndices: Map<Int, Char>,
    val earlyHintApplied: Boolean,
    val hint30sApplied: Boolean,
    val activeWordPlaintextLocalOnly: String,
    val activeWordSynonymsLocalOnly: List<String>,
    val turnSelectionStartedLogicalMs: Long,
    val drawStartedLogicalMs: Long,
    val drawDurationEffectiveMs: Long,
    val stealStartedLogicalMs: Long,
    val stealTeamIndex: Int?,
    val stealGuessUsed: Boolean,
    val drawerDisconnectedAtLogicalMs: Long?,
    val disconnectedPauseAccumMs: Long,
    val scoresByPlayer: Map<PlayerId, Int>,
    val teamScores: Map<Int, Int>,
    val correctGuessersInOrder: List<PlayerId>,
    val cheatVotesByPlayer: Set<PlayerId>,
    val strokes: List<ChalkStroke>,
    val strokeBytesThisTurn: Int,
    val nextStrokeSeq: Int,
    val clearBoardSeq: Int,
    val feedEvents: List<TakhtehGachiFeedEvent>,
    val nextFeedSeq: Int,
    val lastTurnResult: TakhtehGachiTurnResult?,
    val drawPointsEarnedByPlayer: Map<PlayerId, Int>,
    val correctGuessesCountByPlayer: Map<PlayerId, Int>,
    val fastestGuessMsByPlayer: Map<PlayerId, Long>,
    val dealerUnavailable: Boolean,
    val lastEventLogicalMs: Long,
    val disconnectedPlayers: Set<PlayerId>,
    val winners: List<PlayerId>,
    val winningTeamIndex: Int?
) {
    /**
     * نسخه سانسورشده و ایمن برای نمایش در UI یا لایه اسنپ‌شات عمومی.
     */
    fun redactedForViewer(viewerId: PlayerId): TakhtehGachiState {
        val showLocalPlaintext = !isSealedMode &&
            (phase == TakhtehGachiPhase.TURN_RESULTS ||
                phase == TakhtehGachiPhase.MATCH_FINISHED ||
                viewerId == drawerPlayerId)
        val allowChoices = viewerId == drawerPlayerId || phase == TakhtehGachiPhase.TURN_RESULTS
        return copy(
            activeWordPlaintextLocalOnly = if (showLocalPlaintext) activeWordPlaintextLocalOnly else "",
            activeWordSynonymsLocalOnly = if (showLocalPlaintext) activeWordSynonymsLocalOnly else emptyList(),
            sealedChoicesForDrawer = if (allowChoices) sealedChoicesForDrawer else ByteArray(0),
            sealedActiveWordForDrawer = if (viewerId == drawerPlayerId) sealedActiveWordForDrawer else ByteArray(0)
        )
    }

    /**
     * ساخت الگوی ماسک‌شده فارسی با فاصله و حروف آشکارشده در ثانیه ۳۰.
     */
    fun maskedWordPattern(): String {
        val len = activeWordLengthChars.coerceAtLeast(0)
        if (len == 0) return ""
        val spaceSet = activeWordSpaceIndices.toSet()
        val parts = ArrayList<String>(len)
        for (i in 0 until len) {
            parts += when {
                i in spaceSet -> "   "
                i in revealedHintIndices -> revealedHintIndices.getValue(i).toString()
                else -> "ـ"
            }
        }
        return parts.joinToString(" ")
    }

    fun nonDrawerActiveCount(): Int = seatOrder.count {
        it != drawerPlayerId && it !in disconnectedPlayers
    }.coerceAtLeast(1)

    fun cheatVoteThreshold(): Int = (nonDrawerActiveCount() / 2) + 1

    fun activeTeamIndex(): Int? = if (config.mode.isTeamMode) teamByPlayer[drawerPlayerId] else null

    fun canSwapWord(): Boolean =
        phase == TakhtehGachiPhase.DRAWING && swapCount < TakhtehGachiConstants.MAX_SWAPS_PER_TURN

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TakhtehGachiState) return false
        return matchId == other.matchId &&
            config == other.config &&
            phase == other.phase &&
            isSealedMode == other.isSealedMode &&
            seatOrder == other.seatOrder &&
            displayNames == other.displayNames &&
            teamByPlayer == other.teamByPlayer &&
            totalTurnsPlanned == other.totalTurnsPlanned &&
            turnNumber == other.turnNumber &&
            drawerPlayerId == other.drawerPlayerId &&
            dealerPlayerId == other.dealerPlayerId &&
            swapCount == other.swapCount &&
            usedWordIds == other.usedWordIds &&
            wordChoices == other.wordChoices &&
            sealedChoicesForDrawer.contentEquals(other.sealedChoicesForDrawer) &&
            selectedChoiceIndex == other.selectedChoiceIndex &&
            activeDifficulty == other.activeDifficulty &&
            activeCategory == other.activeCategory &&
            sealedActiveWordForDrawer.contentEquals(other.sealedActiveWordForDrawer) &&
            activeWordCommitmentHash.contentEquals(other.activeWordCommitmentHash) &&
            activeWordLengthChars == other.activeWordLengthChars &&
            activeWordSpaceIndices == other.activeWordSpaceIndices &&
            activeWordWordCount == other.activeWordWordCount &&
            revealedHintIndices == other.revealedHintIndices &&
            earlyHintApplied == other.earlyHintApplied &&
            hint30sApplied == other.hint30sApplied &&
            activeWordPlaintextLocalOnly == other.activeWordPlaintextLocalOnly &&
            activeWordSynonymsLocalOnly == other.activeWordSynonymsLocalOnly &&
            turnSelectionStartedLogicalMs == other.turnSelectionStartedLogicalMs &&
            drawStartedLogicalMs == other.drawStartedLogicalMs &&
            drawDurationEffectiveMs == other.drawDurationEffectiveMs &&
            stealStartedLogicalMs == other.stealStartedLogicalMs &&
            stealTeamIndex == other.stealTeamIndex &&
            stealGuessUsed == other.stealGuessUsed &&
            drawerDisconnectedAtLogicalMs == other.drawerDisconnectedAtLogicalMs &&
            disconnectedPauseAccumMs == other.disconnectedPauseAccumMs &&
            scoresByPlayer == other.scoresByPlayer &&
            teamScores == other.teamScores &&
            correctGuessersInOrder == other.correctGuessersInOrder &&
            cheatVotesByPlayer == other.cheatVotesByPlayer &&
            strokes == other.strokes &&
            strokeBytesThisTurn == other.strokeBytesThisTurn &&
            nextStrokeSeq == other.nextStrokeSeq &&
            clearBoardSeq == other.clearBoardSeq &&
            feedEvents == other.feedEvents &&
            nextFeedSeq == other.nextFeedSeq &&
            lastTurnResult == other.lastTurnResult &&
            drawPointsEarnedByPlayer == other.drawPointsEarnedByPlayer &&
            correctGuessesCountByPlayer == other.correctGuessesCountByPlayer &&
            fastestGuessMsByPlayer == other.fastestGuessMsByPlayer &&
            dealerUnavailable == other.dealerUnavailable &&
            lastEventLogicalMs == other.lastEventLogicalMs &&
            disconnectedPlayers == other.disconnectedPlayers &&
            winners == other.winners &&
            winningTeamIndex == other.winningTeamIndex
    }

    override fun hashCode(): Int {
        var r = matchId.hashCode()
        r = 31 * r + phase.hashCode()
        r = 31 * r + turnNumber
        r = 31 * r + swapCount
        r = 31 * r + nextStrokeSeq
        r = 31 * r + nextFeedSeq
        r = 31 * r + lastEventLogicalMs.hashCode()
        return r
    }
}

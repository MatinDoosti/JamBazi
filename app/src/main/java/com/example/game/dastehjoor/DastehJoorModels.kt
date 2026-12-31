package com.example.game.dastehjoor

import com.example.core.gameapi.ConfigValidationResult
import com.example.game.carddeck.DeckSlotRef
import com.example.game.core.GameParticipantSnapshot
import com.example.game.core.PlayerMatchStanding
import com.example.governance.PlayerId
import com.example.security.ConstantTime

object DastehJoorConstants {
    const val GAME_ID = "dasteh_joor"
    const val MIN_PLAYERS = 3
    const val MAX_PLAYERS = 8
    const val DEFAULT_TOTAL_PLAYERS = 5
    const val CARDS_PER_CATEGORY = 4

    const val KEY_MODE = "mode"
    const val KEY_BLUFF_ENABLED = "bluff_enabled"
    const val KEY_BLUFF_FOOL_BONUS = "bluff_fool_bonus"
    const val KEY_TURN_TIMER_SEC = "turn_timer_sec"
    const val KEY_TOTAL_ROUNDS = "total_rounds"
    const val KEY_ENABLED_CATEGORIES = "enabled_categories"
    const val KEY_CUSTOM_CATEGORIES = "custom_categories"

    const val DEFAULT_TURN_TIMER_SEC = 10
    val ALLOWED_TURN_TIMER_SECS: Set<Int> = setOf(8, 10, 15)

    const val DEFAULT_TOTAL_ROUNDS = 5
    val ALLOWED_TOTAL_ROUNDS: Set<Int> = setOf(3, 5, 7)

    const val SLAP_RACE_GRACE_MS = 10_000L
    const val BLUFF_RACE_GRACE_MS = 3_500L
    const val MIN_VALID_REACTION_MS = 80L
    const val MAX_VALID_REACTION_MS = 10_000L
    const val MAX_RTT_TOLERANCE_MS = 1_200L
    const val NETWORK_GRACE_MS = 1_500L
    const val MAX_REDEAL_ATTEMPTS = 8
    const val MAX_CUSTOM_CATEGORIES = 8
    const val ROUND_RESULTS_AUTO_ADVANCE_MS = 4_200L

    const val FIXED_INITIAL_HAND_BLOCK_BYTES = 512
    const val FIXED_SINGLE_CARD_BLOCK_BYTES = 128
    const val FIXED_DEALER_BUNDLE_BLOCK_BYTES = 4_096
}

enum class DastehJoorMode(
    val wireCode: String,
    val titleFa: String,
    val subtitleFa: String
) {
    CLASSIC(
        wireCode = "CLASSIC",
        titleFa = "کلاسیک نوبتی",
        subtitleFa = "پاس چرخشی یک‌نفره‌با تایمر ۱۰ ثانیه"
    ),
    FAST_SIMULTANEOUS(
        wireCode = "FAST_SIMULTANEOUS",
        titleFa = "سریع هم‌زمان",
        subtitleFa = "همه هم‌زمان یک کارت می‌دهند؛ چرخش یکجا!"
    );

    companion object {
        fun fromWireCode(raw: String?): DastehJoorMode =
            entries.firstOrNull { it.wireCode.equals(raw?.trim(), ignoreCase = true) } ?: CLASSIC
    }
}

enum class DastehJoorPhase {
    DEALING_PENDING,
    PASSING_TURN,
    PASSING_SIMULTANEOUS,
    HAND_SLAP_RACE,
    BLUFF_RESOLVE,
    ROUND_RESULTS,
    MATCH_FINISHED
}

enum class DastehJoorSlapFlag {
    VALID,
    INITIATOR,
    SUSPICIOUS_FAST,
    DRIFT_CLAMPED,
    TIMEOUT_DNF
}

data class DastehJoorCategory(
    val id: String,
    val titleFa: String,
    val iconKey: String,
    val colorHex: Long,
    val itemsFa: List<String>,
    val isCustom: Boolean = false
) {
    init {
        require(id.isNotBlank()) { "category id must not be blank" }
        require(itemsFa.size == DastehJoorConstants.CARDS_PER_CATEGORY) {
            "category '$id' must have exactly ${DastehJoorConstants.CARDS_PER_CATEGORY} items"
        }
    }
}

data class DastehJoorCard(
    val cardCode: String,
    val categoryId: String,
    val variantIndex: Int,
    val titleFa: String,
    val categoryTitleFa: String,
    val iconKey: String,
    val colorHex: Long
) {
    companion object {
        fun parseCode(code: String): Pair<String, Int>? {
            val sep = code.lastIndexOf(':')
            if (sep <= 0 || sep >= code.lastIndex) return null
            val catId = code.substring(0, sep)
            val idx = code.substring(sep + 1).toIntOrNull() ?: return null
            if (idx !in 0 until DastehJoorConstants.CARDS_PER_CATEGORY) return null
            return catId to idx
        }
    }
}

data class DastehJoorCardInstance(
    val slotRef: DeckSlotRef,
    val card: DastehJoorCard,
    val receivedAtPassSeq: Int = 0
)

data class DastehJoorConfig(
    val mode: DastehJoorMode = DastehJoorMode.CLASSIC,
    val bluffEnabled: Boolean = false,
    val bluffBonusForFooling: Boolean = false,
    val turnTimerSec: Int = DastehJoorConstants.DEFAULT_TURN_TIMER_SEC,
    val totalRounds: Int = DastehJoorConstants.DEFAULT_TOTAL_ROUNDS,
    val enabledCategoryIds: List<String> = emptyList(),
    val customCategories: List<DastehJoorCategory> = emptyList()
) {
    val turnTimerMs: Long
        get() = turnTimerSec.toLong() * 1_000L

    fun toRawConfigMap(): Map<String, String> = linkedMapOf(
        DastehJoorConstants.KEY_MODE to mode.wireCode,
        DastehJoorConstants.KEY_BLUFF_ENABLED to bluffEnabled.toString(),
        DastehJoorConstants.KEY_BLUFF_FOOL_BONUS to bluffBonusForFooling.toString(),
        DastehJoorConstants.KEY_TURN_TIMER_SEC to turnTimerSec.toString(),
        DastehJoorConstants.KEY_TOTAL_ROUNDS to totalRounds.toString(),
        DastehJoorConstants.KEY_ENABLED_CATEGORIES to enabledCategoryIds.joinToString(","),
        DastehJoorConstants.KEY_CUSTOM_CATEGORIES to DastehJoorCategoryCatalog.encodeCustomCategories(customCategories)
    )

    fun validate(playerCount: Int): ConfigValidationResult {
        val errors = mutableListOf<String>()
        if (playerCount !in DastehJoorConstants.MIN_PLAYERS..DastehJoorConstants.MAX_PLAYERS) {
            errors += "تعداد بازیکنان «دسته‌جور» باید بین ۳ تا ۸ نفر باشد."
        }
        if (turnTimerSec !in DastehJoorConstants.ALLOWED_TURN_TIMER_SECS) {
            errors += "زمان نوبت باید یکی از مقادیر ۸، ۱۰ یا ۱۵ ثانیه باشد."
        }
        if (totalRounds !in DastehJoorConstants.ALLOWED_TOTAL_ROUNDS) {
            errors += "تعداد دور باید ۳، ۵ یا ۷ باشد."
        }
        if (customCategories.size > DastehJoorConstants.MAX_CUSTOM_CATEGORIES) {
            errors += "حداکثر ۸ دسته سفارشی مجاز است."
        }
        if (enabledCategoryIds.isNotEmpty()) {
            val allKnown = (DastehJoorCategoryCatalog.builtInCategories + customCategories).map { it.id }.toSet()
            val validEnabled = enabledCategoryIds.filter { it in allKnown }.distinct()
            if (validEnabled.size < playerCount) {
                errors += "حداقل باید به تعداد بازیکنان ($playerCount) دسته فعال انتخاب شود."
            }
        }
        return if (errors.isEmpty()) ConfigValidationResult.Valid else ConfigValidationResult.Invalid(errors)
    }

    companion object {
        fun fromRawConfigMap(raw: Map<String, String>): Result<DastehJoorConfig> = runCatching {
            val mode = DastehJoorMode.fromWireCode(raw[DastehJoorConstants.KEY_MODE])
            val bluffEnabled = raw[DastehJoorConstants.KEY_BLUFF_ENABLED]?.equals("true", ignoreCase = true) ?: false
            val bluffBonus = raw[DastehJoorConstants.KEY_BLUFF_FOOL_BONUS]?.equals("true", ignoreCase = true) ?: false
            val timerSec = raw[DastehJoorConstants.KEY_TURN_TIMER_SEC]?.toIntOrNull()
                ?.takeIf { it in DastehJoorConstants.ALLOWED_TURN_TIMER_SECS }
                ?: DastehJoorConstants.DEFAULT_TURN_TIMER_SEC
            val rounds = raw[DastehJoorConstants.KEY_TOTAL_ROUNDS]?.toIntOrNull()
                ?.takeIf { it in DastehJoorConstants.ALLOWED_TOTAL_ROUNDS }
                ?: DastehJoorConstants.DEFAULT_TOTAL_ROUNDS
            val enabledIds = raw[DastehJoorConstants.KEY_ENABLED_CATEGORIES]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.distinct()
                ?: emptyList()
            val customCats = DastehJoorCategoryCatalog.decodeCustomCategories(
                raw[DastehJoorConstants.KEY_CUSTOM_CATEGORIES].orEmpty()
            )
            DastehJoorConfig(
                mode = mode,
                bluffEnabled = bluffEnabled,
                bluffBonusForFooling = bluffBonus,
                turnTimerSec = timerSec,
                totalRounds = rounds,
                enabledCategoryIds = enabledIds,
                customCategories = customCats
            )
        }
    }
}

data class DastehJoorSlapEntry(
    val playerId: PlayerId,
    val localReactionMs: Long,
    val effectiveReactionMs: Long,
    val consensusLogicalMs: Long,
    val flag: DastehJoorSlapFlag
)

data class DastehJoorPendingPass(
    val fromPlayerId: PlayerId,
    val toPlayerId: PlayerId,
    val passSeq: Int,
    val outgoingSlotRef: DeckSlotRef,
    val sealedCardForRecipient: ByteArray,
    val submittedLogicalMs: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DastehJoorPendingPass) return false
        return fromPlayerId == other.fromPlayerId &&
            toPlayerId == other.toPlayerId &&
            passSeq == other.passSeq &&
            outgoingSlotRef == other.outgoingSlotRef &&
            ConstantTime.equals(sealedCardForRecipient, other.sealedCardForRecipient) &&
            submittedLogicalMs == other.submittedLogicalMs
    }

    override fun hashCode(): Int {
        var r = fromPlayerId.hashCode()
        r = 31 * r + toPlayerId.hashCode()
        r = 31 * r + passSeq
        r = 31 * r + outgoingSlotRef.hashCode()
        r = 31 * r + sealedCardForRecipient.contentHashCode()
        return r
    }
}

data class DastehJoorPassEvent(
    val passSeq: Int,
    val fromPlayerId: PlayerId,
    val toPlayerId: PlayerId,
    val wasTimeoutAutoPass: Boolean,
    val timestampLogicalMs: Long
)

data class DastehJoorRoundResult(
    val roundIndex: Int,
    val initiatorPlayerId: PlayerId,
    val wasBluff: Boolean,
    val matchedCategoryTitleFa: String?,
    val finishOrder: List<PlayerId>,
    val fooledPlayerIds: List<PlayerId>,
    val pointDeltasByPlayer: Map<PlayerId, Int>,
    val reactionMsByPlayer: Map<PlayerId, Long>,
    val suspiciousPlayers: List<PlayerId>
)

data class DastehJoorMatchStats(
    val fastestSlapPlayerId: PlayerId? = null,
    val fastestSlapMs: Long = Long.MAX_VALUE,
    val successfulBluffFoolsByPlayer: Map<PlayerId, Int> = emptyMap(),
    val falseSlapsByPlayer: Map<PlayerId, Int> = emptyMap(),
    val totalPassesByPlayer: Map<PlayerId, Int> = emptyMap(),
    val winsByPlayer: Map<PlayerId, Int> = emptyMap()
)

data class DastehJoorState(
    val matchId: String,
    val config: DastehJoorConfig,
    val participants: List<GameParticipantSnapshot>,
    val seatOrder: List<PlayerId>,
    val activeCategoryIds: List<String> = emptyList(),
    val phase: DastehJoorPhase = DastehJoorPhase.DEALING_PENDING,
    val roundIndex: Int = 1,
    val deckEpoch: Int = 1,
    val redealAttempt: Int = 0,
    val isSealedMode: Boolean = false,
    val dealerPlayerId: PlayerId? = null,
    val dealerUnavailable: Boolean = false,
    val slotCommitments: List<ByteArray> = emptyList(),
    val fullDeckCommitmentHash: ByteArray = ByteArray(0),
    val dealerSealedDeckEnvelope: ByteArray = ByteArray(0),
    val sealedInitialHandsByPlayer: Map<PlayerId, ByteArray> = emptyMap(),
    val handSlotRefsByPlayer: Map<PlayerId, List<DeckSlotRef>> = emptyMap(),
    val unsealedHandsByPlayer: Map<PlayerId, List<DastehJoorCardInstance>> = emptyMap(),
    val lastReceivedSlotByPlayer: Map<PlayerId, DeckSlotRef> = emptyMap(),
    val receivedOrderBySlot: Map<DeckSlotRef, Int> = emptyMap(),
    val activePlayerId: PlayerId? = null,
    val passSeq: Int = 0,
    val lastTransferBySeq: Map<Int, DastehJoorPendingPass> = emptyMap(),
    val pendingSimultaneousPasses: Map<PlayerId, DastehJoorPendingPass> = emptyMap(),
    val simultaneousReadyPlayers: Set<PlayerId> = emptySet(),
    val lastPassEvent: DastehJoorPassEvent? = null,
    val raceEpoch: Int = 0,
    val raceInitiatorPlayerId: PlayerId? = null,
    val raceIsBluff: Boolean = false,
    val raceMatchedCategoryId: String? = null,
    val raceStartedLogicalMs: Long = 0L,
    val raceSlapsByPlayer: Map<PlayerId, DastehJoorSlapEntry> = emptyMap(),
    val turnStartedLogicalMs: Long = 0L,
    val lastEventLogicalMs: Long = 0L,
    val sequenceNumber: Long = 0L,
    val scoresByPlayer: Map<PlayerId, Int> = emptyMap(),
    val disconnectedPlayers: Set<PlayerId> = emptySet(),
    val lastRoundResult: DastehJoorRoundResult? = null,
    val roundHistory: List<DastehJoorRoundResult> = emptyList(),
    val standings: List<PlayerMatchStanding> = emptyList(),
    val stats: DastehJoorMatchStats = DastehJoorMatchStats(),
    val statusMessageFa: String? = null
) {
    /**
     * سانسور قطعی وضعیت برای هر بیننده (هم‌تیمی، رقیب، ربات یا ناظر):
     * - فقط کارت‌های دست/محموله مهروموم‌شده مربوط به [viewerId] نگه‌داری می‌شود.
     * - هیچ کارت در حال عبور متعلق به دیگران افشا نمی‌شود.
     * - در فاز مسابقه اسلپ، هیچ نشانگر بلوف/واقعی‌بودن تا پایان مسابقه لو نمی‌رود!
     */
    fun redactedForViewer(viewerId: PlayerId?): DastehJoorState {
        val redactedSealedInitial = if (viewerId == null) {
            emptyMap()
        } else {
            sealedInitialHandsByPlayer[viewerId]?.let { mapOf(viewerId to it) } ?: emptyMap()
        }
        val redactedUnsealed = if (viewerId == null) {
            emptyMap()
        } else {
            unsealedHandsByPlayer[viewerId]?.let { mapOf(viewerId to it) } ?: emptyMap()
        }
        val redactedTransfers = if (viewerId == null) {
            emptyMap()
        } else {
            lastTransferBySeq.filterValues { it.toPlayerId == viewerId }
        }
        val redactedPending = pendingSimultaneousPasses.mapValues { (_, p) ->
            if (viewerId != null && (p.fromPlayerId == viewerId || p.toPlayerId == viewerId)) {
                p
            } else {
                p.copy(sealedCardForRecipient = ByteArray(0))
            }
        }
        val hideRaceTruth = phase == DastehJoorPhase.HAND_SLAP_RACE
        return copy(
            dealerSealedDeckEnvelope = if (viewerId != null && viewerId == dealerPlayerId) {
                dealerSealedDeckEnvelope
            } else {
                ByteArray(0)
            },
            sealedInitialHandsByPlayer = redactedSealedInitial,
            unsealedHandsByPlayer = redactedUnsealed,
            lastTransferBySeq = redactedTransfers,
            pendingSimultaneousPasses = redactedPending,
            raceIsBluff = if (hideRaceTruth) false else raceIsBluff,
            raceMatchedCategoryId = if (hideRaceTruth) null else raceMatchedCategoryId
        )
    }
}

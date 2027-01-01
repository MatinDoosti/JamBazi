package com.example.ui.spy

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.util.PersianDigits
import com.example.game.spy.SpyLocation
import com.example.game.spy.SpyMatchState
import com.example.game.spy.SpyPrivateRoleCard
import com.example.game.spy.SpyRoundPhase
import com.example.game.spy.SpySecretRole
import com.example.game.spy.SpyVariantMode
import com.example.governance.PlayerId
import com.example.session.LiveSessionUiSnapshot
import com.example.session.SyncedTimerKeys
import com.example.ui.components.CompactGamePhaseTimerPill
import com.example.ui.components.LocalTabletopAnimationsEnabled
import com.example.ui.components.RadialBurstEffectOverlay
import com.example.ui.components.ShockwaveRippleOverlay
import com.example.ui.components.TabletopEmoteOverlayLayer
import com.example.ui.components.TabletopEmoteTriggerButton
import com.example.ui.components.rememberSyncedCountdownRemainingMs
import com.example.ui.components.screenRecoil
import com.example.ui.esmfamil.EarlyTerminationVoteBanner
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.motion.BeveledGameButton
import com.example.ui.motion.Card3DFlip
import com.example.ui.motion.GamePacingConfig
import com.example.ui.motion.GameSfxCue
import com.example.ui.motion.GameSfxSynthesizer
import com.example.ui.motion.PulsingUrgentTimerBar

/**
 * صفحه انتظار توزیع مهروموم‌شده نقش‌ها در شروع راند (`DEALING_PENDING`).
 */
@Composable
fun SpyDealingPendingScreen(
    snapshot: LiveSessionUiSnapshot,
    spyState: SpyMatchState,
    onRequestLeaveRoom: () -> Unit,
    modifier: Modifier = Modifier
) {
    SpyNoirTableShell(
        mood = SpyNoirMood.BRIEFING,
        modifier = modifier.testTag("spy_dealing_pending_screen")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = SpyNoirPalette.WalnutCard,
                border = BorderStroke(1.5.dp, spyBrassBorderBrush())
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SpyTopSecretStamp(textFa = "محرمانه • در حال آماده‌سازی")
                    CircularProgressIndicator(
                        color = SpyNoirPalette.BrassBright,
                        trackColor = SpyNoirPalette.WalnutCardInner
                    )
                    val roundStr = spyBidiIsolate(PersianDigits.format(spyState.currentRoundIndex))
                    Text(
                        text = "در حال آماده‌سازی نقش‌های راند $roundStr...",
                        style = spyTightTextStyle(
                            MaterialTheme.typography.titleMedium,
                            fontSize = 16.sp,
                            lineHeight = 22.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = SpyNoirPalette.IvoryCream,
                        textAlign = TextAlign.Center
                    )
                    val playerCountStr = spyBidiIsolate(PersianDigits.format(spyState.activePlayerIds.size))
                    Text(
                        text = "توزیع پرونده نقش برای $playerCountStr بازیکن حاضر...",
                        style = spyTightTextStyle(
                            MaterialTheme.typography.bodySmall,
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp
                        ),
                        color = SpyNoirPalette.TextMutedWarm,
                        textAlign = TextAlign.Center
                    )
                    OutlinedButton(
                        onClick = onRequestLeaveRoom,
                        border = BorderStroke(1.dp, SpyNoirPalette.BrassMid.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = SpyNoirPalette.IvoryCream
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("خروج امن از اتاق")
                    }
                }
            }
        }
    }
}

/**
 * صفحه مشاهده خصوصی نقش (`ROLE_REVEAL`):
 * - کارت نقش به‌صورت پیش‌فرض کاملاً پنهان است (Anti-Shoulder-Surfing).
 * - در افقی (`landscape`) به‌صورت میز عملیات دو-بخشی بدون اسکرول اجباری نمایش داده می‌شود.
 * - ناوردای بی‌طرفی کامل در حالت جاسوس کور حفظ می‌شود (`spy_card_neutral_word_title`).
 */
@Composable
fun SpyRoleRevealScreen(
    snapshot: LiveSessionUiSnapshot,
    spyState: SpyMatchState,
    onAcknowledgeRoleSeen: () -> Unit,
    onProposeEarlyTermination: () -> Unit,
    onCastEarlyTerminationVote: (Boolean) -> Unit,
    onRequestLeaveRoom: () -> Unit,
    modifier: Modifier = Modifier
) {
    val round = spyState.currentRound
    val roleCard = snapshot.localSpyRoleCard
    var isCardRevealed by remember(spyState.currentRoundIndex) { mutableStateOf(false) }
    var hasPeekedOnce by remember(spyState.currentRoundIndex) { mutableStateOf(false) }
    var showLeaveConfirm by remember { mutableStateOf(false) }
    val haptics = rememberTabletopHaptics()

    BackHandler { showLeaveConfirm = true }

    val alreadyAcked = round != null && snapshot.localPlayerId in round.acknowledgedPlayers
    val ackCount = round?.acknowledgedPlayers?.size ?: 0
    val totalActive = spyState.activePlayerIds.size

    SpyNoirTableShell(
        mood = SpyNoirMood.BRIEFING,
        modifier = modifier.testTag("spy_role_reveal_screen")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            val isLandscape = maxWidth >= maxHeight
            val isCompactPortrait = !isLandscape && (maxHeight < 560.dp || maxWidth < 360.dp)
            val compact = isLandscape || isCompactPortrait

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = if (isLandscape) 960.dp else 640.dp)
                    .align(Alignment.TopCenter),
                verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
            ) {
                SpyCompactHudBar(
                    phase = SpyRoundPhase.ROLE_REVEAL,
                    mood = SpyNoirMood.BRIEFING,
                    roundIndex = spyState.currentRoundIndex,
                    totalRounds = spyState.config.totalRounds,
                    titleFa = "مشاهده محرمانه نقش",
                    compact = compact,
                    onProposeEarlyTermination = onProposeEarlyTermination,
                    onRequestLeaveRoom = { showLeaveConfirm = true }
                )

                EarlyTerminationVoteBanner(
                    roomState = snapshot.roomState,
                    localPlayerId = snapshot.localPlayerId,
                    nowMonotonicMs = snapshot.currentMonotonicMs,
                    onCastVote = onCastEarlyTerminationVote,
                    syncedVoteRemainingMs = snapshot.syncedTimerRemainingMsByKey[SyncedTimerKeys.EARLY_TERMINATION_VOTE],
                    syncedCooldownRemainingMs = snapshot.syncedTimerRemainingMsByKey[SyncedTimerKeys.EARLY_TERMINATION_COOLDOWN]
                )

                if (isLandscape) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                                .imePadding()
                                .verticalScroll(rememberScrollState()),
                            contentAlignment = Alignment.Center
                        ) {
                            SpyPrivateCardSurface(
                                roleCard = roleCard,
                                isRevealed = isCardRevealed,
                                compact = true,
                                onToggleReveal = {
                                    haptics.lightTap()
                                    GameSfxSynthesizer.play(GameSfxCue.CARD_FLIP)
                                    isCardRevealed = !isCardRevealed
                                    if (isCardRevealed) hasPeekedOnce = true
                                },
                                toggleButtonTestTag = "spy_toggle_role_reveal_button"
                            )
                        }

                        SpyRoleAckPanel(
                            ackCount = ackCount,
                            totalActive = totalActive,
                            alreadyAcked = alreadyAcked,
                            hasPeekedOnce = hasPeekedOnce,
                            canAck = roleCard != null,
                            compact = true,
                            onAck = {
                                haptics.accentPulse()
                                isCardRevealed = false
                                onAcknowledgeRoleSeen()
                            },
                            modifier = Modifier.weight(0.42f)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("spy_role_reveal_list"),
                        contentPadding = PaddingValues(bottom = if (compact) 8.dp else 16.dp),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 14.dp)
                    ) {
                        item(key = "privacy_role_card") {
                            SpyPrivateCardSurface(
                                roleCard = roleCard,
                                isRevealed = isCardRevealed,
                                compact = compact,
                                onToggleReveal = {
                                    haptics.lightTap()
                                    GameSfxSynthesizer.play(GameSfxCue.CARD_FLIP)
                                    isCardRevealed = !isCardRevealed
                                    if (isCardRevealed) hasPeekedOnce = true
                                },
                                toggleButtonTestTag = "spy_toggle_role_reveal_button"
                            )
                        }

                        item(key = "ack_section") {
                            SpyRoleAckPanel(
                                ackCount = ackCount,
                                totalActive = totalActive,
                                alreadyAcked = alreadyAcked,
                                hasPeekedOnce = hasPeekedOnce,
                                canAck = roleCard != null,
                                compact = compact,
                                onAck = {
                                    haptics.accentPulse()
                                    isCardRevealed = false
                                    onAcknowledgeRoleSeen()
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showLeaveConfirm) {
            SpyLeaveMatchConfirmDialog(
                onConfirm = {
                    showLeaveConfirm = false
                    onRequestLeaveRoom()
                },
                onDismiss = { showLeaveConfirm = false }
            )
        }
    }
}

@Composable
private fun SpyRoleAckPanel(
    ackCount: Int,
    totalActive: Int,
    alreadyAcked: Boolean,
    hasPeekedOnce: Boolean,
    canAck: Boolean,
    compact: Boolean,
    onAck: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SpyNoirPalette.WalnutCard,
        border = BorderStroke(1.2.dp, SpyNoirPalette.BrassMid.copy(alpha = 0.56f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "آمادگی بازیکنان برای گفت‌وگو",
                    style = spyTightTextStyle(
                        MaterialTheme.typography.titleSmall,
                        fontSize = if (compact) 12.5.sp else 14.sp,
                        lineHeight = if (compact) 16.sp else 18.sp
                    ),
                    fontWeight = FontWeight.Bold,
                    color = SpyNoirPalette.IvoryCream,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                val progressText = spyBidiIsolate(
                    "${PersianDigits.format(ackCount)} از ${PersianDigits.format(totalActive)}"
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SpyNoirPalette.ObsidianPlaque,
                    border = BorderStroke(1.dp, SpyNoirPalette.BrassMid.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = progressText,
                        style = spyTightTextStyle(
                            MaterialTheme.typography.labelLarge,
                            fontSize = if (compact) 11.sp else 12.sp,
                            lineHeight = 14.sp,
                            tabularNums = true
                        ),
                        fontWeight = FontWeight.Bold,
                        color = SpyNoirPalette.BrassBright,
                        modifier = Modifier
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                            .testTag("spy_role_ack_progress")
                    )
                }
            }

            BeveledGameButton(
                text = when {
                    alreadyAcked -> "تأیید شد • منتظر بقیه..."
                    hasPeekedOnce -> "نقشم را دیدم • شروع گفت‌وگو"
                    else -> "آماده‌ام • شروع گفت‌وگو"
                },
                onClick = onAck,
                enabled = !alreadyAcked && canAck,
                icon = Icons.Filled.CheckCircle,
                topColor = SpyNoirPalette.EmeraldAccent,
                bottomLipColor = Color(0xFF074732),
                contentColor = Color.White,
                cornerRadius = 14.dp,
                lipDepth = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("spy_ack_role_button")
            )
        }
    }
}

/**
 * صفحه پرسش‌وپاسخ و گفت‌وگوی حضوری (`DISCUSSION`):
 * - افقی (`844×390dp`): میز عملیات دو-بخشی بدون اسکرول اجباری (پنل تایمر/عملیات + شبکه کاشی مکان‌ها).
 * - پرتره فشرده (`320×470dp`): فشرده‌سازی هوشمند HUD و تایمر تا تمام دکمه‌های اصلی بدون بریدگی دیده شوند.
 * - یادآوری محرمانه نقش در پوشش جداگانه (sibling scrim) نمایش داده می‌شود تا مکان مخفی فقط برای شهروندان باز شود.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpyDiscussionScreen(
    snapshot: LiveSessionUiSnapshot,
    spyState: SpyMatchState,
    onStartAccusationVote: (PlayerId) -> Unit,
    onSubmitVoluntarySpyGuess: (String) -> Unit,
    onProposeEarlyTermination: () -> Unit,
    onCastEarlyTerminationVote: (Boolean) -> Unit,
    onRequestLeaveRoom: () -> Unit,
    modifier: Modifier = Modifier,
    onSheriffShoot: (PlayerId) -> Unit = {}
) {
    val round = spyState.currentRound ?: return
    val roleCard = snapshot.localSpyRoleCard
    val variantMode = spyState.config.resolvedVariantMode
    val isLocalTrueSpy = roleCard?.secretRole == SpySecretRole.SPY && !variantMode.usesSimilarWordCatalog
    val isLocalSheriff = roleCard?.secretRole == SpySecretRole.SHERIFF &&
        variantMode == SpyVariantMode.BLACK_SPY &&
        spyState.config.enableSheriff &&
        !round.sheriffShotUsed
    val remainingActiveIds = round.remainingActivePlayerIds(spyState.activePlayerIds)
    val isLocalEliminated = snapshot.localPlayerId !in remainingActiveIds

    var showPeekRole by remember(spyState.currentRoundIndex) { mutableStateOf(false) }
    var crossedOutLocationIds by rememberSaveable(spyState.matchId, spyState.currentRoundIndex) {
        mutableStateOf(setOf<String>())
    }
    var showAccuseDialog by remember { mutableStateOf(false) }
    var showSheriffDialog by remember { mutableStateOf(false) }
    var showVoluntaryGuessDialog by remember { mutableStateOf(false) }
    var showLeaveConfirm by remember { mutableStateOf(false) }
    var isEmoteStripOpen by remember(spyState.matchId) { mutableStateOf(false) }
    var sheriffRecoilKey by remember(spyState.matchId, spyState.currentRoundIndex) { mutableStateOf<Int?>(null) }
    var lastUrgentTickSec by remember(spyState.matchId, spyState.currentRoundIndex) { mutableStateOf<Int?>(null) }
    val animationsEnabled = LocalTabletopAnimationsEnabled.current
    val haptics = rememberTabletopHaptics()

    BackHandler {
        if (showPeekRole) {
            showPeekRole = false
        } else {
            showLeaveConfirm = true
        }
    }

    val baseRemainingMs = snapshot.syncedTimerRemainingMsByKey[SyncedTimerKeys.SPY_DISCUSSION]
        ?: round.currentDiscussionRemainingMs(snapshot.currentMonotonicMs)
    val liveRemainingMs = rememberSyncedCountdownRemainingMs(
        phaseInstanceKey = "spy_disc:${spyState.matchId}:${round.roundIndex}:${round.discussionResumedAtLogicalMs}:${round.discussionRemainingMs}",
        baseRemainingMs = baseRemainingMs,
        isActive = spyState.phase == SpyRoundPhase.DISCUSSION && !round.awaitingReveal && round.discussionResumedAtLogicalMs != null
    ) ?: baseRemainingMs
    val totalSec = ((liveRemainingMs + 999L) / 1_000L).toInt().coerceAtLeast(0)
    val isUrgent = totalSec <= 30

    LaunchedEffect(totalSec, spyState.phase) {
        if (spyState.phase == SpyRoundPhase.DISCUSSION && totalSec in 1..10 && totalSec != lastUrgentTickSec) {
            lastUrgentTickSec = totalSec
            GameSfxSynthesizer.play(GameSfxCue.TIMER_TICK_URGENT)
        }
    }

    val startingAskerName = spyState.participants[round.startingAskerPlayerId]?.displayName
        ?: round.startingAskerPlayerId.value

    val lastAccusedAt = round.lastAccusationAtByPlayer[snapshot.localPlayerId]
    val cooldownRemainingSec = if (lastAccusedAt != null) {
        val elapsed = (snapshot.currentMonotonicMs - lastAccusedAt).coerceAtLeast(0L)
        val remain = (spyState.config.accusationCooldownMs - elapsed).coerceAtLeast(0L)
        ((remain + 999L) / 1_000L).toInt()
    } else 0
    val canAccuseNow = cooldownRemainingSec == 0

    val mood = if (isUrgent) SpyNoirMood.ALERT else SpyNoirMood.BRIEFING

    SpyNoirTableShell(
        mood = mood,
        modifier = modifier
            .screenRecoil(
                triggerKey = sheriffRecoilKey,
                amplitudePx = 16f,
                vignetteColor = Color(0xFFFDE68A),
                vignetteMaxAlpha = 0.34f,
                durationMs = 340,
                enabled = animationsEnabled
            )
            .testTag("spy_discussion_screen")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            val isLandscape = maxWidth >= maxHeight
            val isCompactPortrait = !isLandscape && (maxHeight < 560.dp || maxWidth < 360.dp)
            val compact = isLandscape || isCompactPortrait

            RadialBurstEffectOverlay(
                triggerKey = "spy_discuss_${spyState.currentRoundIndex}_${round.eliminatedHistory.size}",
                colors = listOf(
                    SpyNoirPalette.BrassBright,
                    SpyNoirPalette.EmeraldBright,
                    SpyNoirPalette.CrimsonBright
                )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = if (isLandscape) 1040.dp else 700.dp)
                    .align(Alignment.TopCenter),
                verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
            ) {
                SpyCompactHudBar(
                    phase = SpyRoundPhase.DISCUSSION,
                    mood = mood,
                    roundIndex = spyState.currentRoundIndex,
                    totalRounds = spyState.config.totalRounds,
                    titleFa = "گفت‌وگو و بازجویی",
                    compact = compact,
                    onProposeEarlyTermination = onProposeEarlyTermination,
                    onRequestLeaveRoom = { showLeaveConfirm = true },
                    trailingExtra = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TabletopEmoteTriggerButton(
                                isOpen = isEmoteStripOpen,
                                onToggle = { isEmoteStripOpen = !isEmoteStripOpen },
                                compact = compact
                            )
                            CompactGamePhaseTimerPill(
                                remainingMs = liveRemainingMs,
                                urgentThresholdSec = 30,
                                warningThresholdSec = 60,
                                unitSuffix = "ث",
                                testTag = "spy_discussion_timer_pill"
                            )
                        }
                    }
                )

                EarlyTerminationVoteBanner(
                    roomState = snapshot.roomState,
                    localPlayerId = snapshot.localPlayerId,
                    nowMonotonicMs = snapshot.currentMonotonicMs,
                    onCastVote = onCastEarlyTerminationVote,
                    syncedVoteRemainingMs = snapshot.syncedTimerRemainingMsByKey[SyncedTimerKeys.EARLY_TERMINATION_VOTE],
                    syncedCooldownRemainingMs = snapshot.syncedTimerRemainingMsByKey[SyncedTimerKeys.EARLY_TERMINATION_COOLDOWN]
                )

                if (isLandscape) {
                    // میز عملیات دو-بخشی در افقی (Zero-Scroll Operations Desk)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            if (round.eliminatedHistory.isNotEmpty() || isLocalEliminated) {
                                SpyEliminatedPlayersBanner(
                                    spyState = spyState,
                                    eliminatedHistory = round.eliminatedHistory,
                                    localPlayerId = snapshot.localPlayerId
                                )
                            }

                            SpyDiscussionTimerAndAskerCard(
                                liveRemainingMs = liveRemainingMs,
                                totalSec = totalSec,
                                roundDurationSec = spyState.config.roundDurationSeconds,
                                startingAskerName = startingAskerName,
                                isUrgent = isUrgent,
                                compact = true
                            )

                            SpyDiscussionActionsColumn(
                                showPeekRole = showPeekRole,
                                isLocalEliminated = isLocalEliminated,
                                canAccuseNow = canAccuseNow,
                                cooldownRemainingSec = cooldownRemainingSec,
                                isLocalSheriff = isLocalSheriff,
                                isLocalTrueSpy = isLocalTrueSpy,
                                compact = true,
                                onTogglePeek = {
                                    haptics.lightTap()
                                    GameSfxSynthesizer.play(GameSfxCue.CARD_FLIP)
                                    showPeekRole = !showPeekRole
                                },
                                onOpenAccuse = {
                                    haptics.accentPulse()
                                    showAccuseDialog = true
                                },
                                onOpenSheriff = {
                                    haptics.accentPulse()
                                    showSheriffDialog = true
                                },
                                onOpenVoluntaryGuess = {
                                    haptics.lightTap()
                                    showVoluntaryGuessDialog = true
                                }
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                        ) {
                            if (variantMode.usesSimilarWordCatalog) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    SpyWordModeGuidanceCard(
                                        variantMode = variantMode,
                                        hasInformant = spyState.config.enableInformant,
                                        hasUndercover = spyState.config.enableUndercoverInMrWhite
                                    )
                                }
                            } else {
                                SpyLocationsReferenceDesk(
                                    locations = spyState.enabledLocations,
                                    crossedOutLocationIds = crossedOutLocationIds,
                                    compact = true,
                                    useGrid = true,
                                    onToggleLocation = { locId ->
                                        haptics.lightTap()
                                        crossedOutLocationIds = if (locId in crossedOutLocationIds) {
                                            crossedOutLocationIds - locId
                                        } else {
                                            crossedOutLocationIds + locId
                                        }
                                    },
                                    onClearCrossed = { crossedOutLocationIds = emptySet() },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                } else {
                    // پرتره و پرتره فشرده (320×470dp)
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("spy_discussion_list"),
                        contentPadding = PaddingValues(bottom = if (compact) 8.dp else 16.dp),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 12.dp)
                    ) {
                        if (round.eliminatedHistory.isNotEmpty() || isLocalEliminated) {
                            item(key = "eliminated_banner") {
                                SpyEliminatedPlayersBanner(
                                    spyState = spyState,
                                    eliminatedHistory = round.eliminatedHistory,
                                    localPlayerId = snapshot.localPlayerId
                                )
                            }
                        }

                        item(key = "timer_card") {
                            SpyDiscussionTimerAndAskerCard(
                                liveRemainingMs = liveRemainingMs,
                                totalSec = totalSec,
                                roundDurationSec = spyState.config.roundDurationSeconds,
                                startingAskerName = startingAskerName,
                                isUrgent = isUrgent,
                                compact = compact
                            )
                        }

                        item(key = "actions_card") {
                            SpyDiscussionActionsColumn(
                                showPeekRole = showPeekRole,
                                isLocalEliminated = isLocalEliminated,
                                canAccuseNow = canAccuseNow,
                                cooldownRemainingSec = cooldownRemainingSec,
                                isLocalSheriff = isLocalSheriff,
                                isLocalTrueSpy = isLocalTrueSpy,
                                compact = compact,
                                onTogglePeek = {
                                    haptics.lightTap()
                                    GameSfxSynthesizer.play(GameSfxCue.CARD_FLIP)
                                    showPeekRole = !showPeekRole
                                },
                                onOpenAccuse = {
                                    haptics.accentPulse()
                                    showAccuseDialog = true
                                },
                                onOpenSheriff = {
                                    haptics.accentPulse()
                                    showSheriffDialog = true
                                },
                                onOpenVoluntaryGuess = {
                                    haptics.lightTap()
                                    showVoluntaryGuessDialog = true
                                }
                            )
                        }

                        if (variantMode.usesSimilarWordCatalog) {
                            item(key = "word_mode_rules") {
                                SpyWordModeGuidanceCard(
                                    variantMode = variantMode,
                                    hasInformant = spyState.config.enableInformant,
                                    hasUndercover = spyState.config.enableUndercoverInMrWhite
                                )
                            }
                        } else {
                            item(key = "locations_reference_card") {
                                SpyLocationsReferenceDesk(
                                    locations = spyState.enabledLocations,
                                    crossedOutLocationIds = crossedOutLocationIds,
                                    compact = compact,
                                    useGrid = false,
                                    onToggleLocation = { locId ->
                                        haptics.lightTap()
                                        crossedOutLocationIds = if (locId in crossedOutLocationIds) {
                                            crossedOutLocationIds - locId
                                        } else {
                                            crossedOutLocationIds + locId
                                        }
                                    },
                                    onClearCrossed = { crossedOutLocationIds = emptySet() }
                                )
                            }
                        }
                    }
                }
            }
        }

        // یادآوری محرمانه نقش در پوشش جداگانه (بدون جابه‌جایی میز عملیات)
        if (showPeekRole) {
            SpyDossierModalOverlay(
                onDismiss = { showPeekRole = false },
                maxWidth = 420.dp
            ) {
                SpyPrivateCardSurface(
                    roleCard = roleCard,
                    isRevealed = true,
                    compact = true,
                    onToggleReveal = {
                        haptics.lightTap()
                        showPeekRole = false
                    },
                    toggleButtonTestTag = "spy_discussion_hide_peek_button"
                )
            }
        }

        if (showAccuseDialog) {
            val suspectCandidates = remember(spyState.participants, remainingActiveIds, snapshot.localPlayerId) {
                spyState.participants.values
                    .filter { it.playerId in remainingActiveIds && it.playerId != snapshot.localPlayerId }
                    .sortedBy { it.joinOrder }
            }
            AlertDialog(
                onDismissRequest = { showAccuseDialog = false },
                containerColor = SpyNoirPalette.WalnutCard,
                titleContentColor = SpyNoirPalette.IvoryCream,
                textContentColor = SpyNoirPalette.TextMutedWarm,
                modifier = Modifier.testTag("spy_accuse_picker_dialog"),
                title = {
                    Text(
                        text = "چه کسی را متهم می‌کنید؟",
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "با انتخاب مظنون، زمان‌سنج متوقف و رأی‌گیری آغاز می‌شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SpyNoirPalette.TextMutedWarm
                        )
                        suspectCandidates.forEach { candidate ->
                            SpySuspectDossierCard(
                                displayName = candidate.displayName,
                                subtitle = null,
                                trailingBadge = "اتهام",
                                enabled = true,
                                compact = true,
                                testTag = "spy_accuse_candidate_${candidate.playerId.value}",
                                onClick = {
                                    haptics.accentPulse()
                                    showAccuseDialog = false
                                    onStartAccusationVote(candidate.playerId)
                                }
                            )
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(
                        onClick = { showAccuseDialog = false },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("انصراف", color = SpyNoirPalette.BrassBright)
                    }
                }
            )
        }

        if (showSheriffDialog) {
            val shootCandidates = remember(spyState.participants, remainingActiveIds, snapshot.localPlayerId) {
                spyState.participants.values
                    .filter { it.playerId in remainingActiveIds && it.playerId != snapshot.localPlayerId }
                    .sortedBy { it.joinOrder }
            }
            SpySheriffShootPickerDialog(
                candidates = shootCandidates,
                onConfirmShoot = { targetId ->
                    haptics.slapImpact()
                    GameSfxSynthesizer.play(GameSfxCue.BLUFF_EXPOSE_STING)
                    sheriffRecoilKey = (sheriffRecoilKey ?: 0) + 1
                    showSheriffDialog = false
                    onSheriffShoot(targetId)
                },
                onDismiss = { showSheriffDialog = false }
            )
        }

        if (showVoluntaryGuessDialog) {
            SpyLocationPickerDialog(
                title = "حدس داوطلبانه مکان مخفی",
                subtitle = "حدس درست = برد فوری جاسوس‌ها! حدس اشتباه = پیروزی شهروندان.",
                locations = spyState.enabledLocations,
                onSelectLocation = { locId ->
                    haptics.accentPulse()
                    showVoluntaryGuessDialog = false
                    onSubmitVoluntarySpyGuess(locId)
                },
                onDismiss = { showVoluntaryGuessDialog = false }
            )
        }

        ShockwaveRippleOverlay(
            triggerKey = sheriffRecoilKey,
            ringColor = Color(0xFFFDE68A),
            ringCount = 2,
            enabled = animationsEnabled
        )

        TabletopEmoteOverlayLayer(
            localPlayerId = snapshot.localPlayerId,
            seatOrder = spyState.activePlayerIds.toList(),
            isStripOpen = isEmoteStripOpen,
            onDismissStrip = { isEmoteStripOpen = false },
            topClearance = 56.dp,
            bottomStripClearance = 96.dp,
            bottomBubbleClearance = 108.dp
        )

        if (showLeaveConfirm) {
            SpyLeaveMatchConfirmDialog(
                onConfirm = {
                    showLeaveConfirm = false
                    onRequestLeaveRoom()
                },
                onDismiss = { showLeaveConfirm = false }
            )
        }
    }
}

@Composable
private fun SpyDiscussionTimerAndAskerCard(
    liveRemainingMs: Long,
    totalSec: Int,
    roundDurationSec: Int,
    startingAskerName: String,
    isUrgent: Boolean,
    compact: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (isUrgent) Color(0xEC38111A) else SpyNoirPalette.WalnutCard,
        border = BorderStroke(
            width = if (isUrgent) 1.5.dp else 1.2.dp,
            color = if (isUrgent) SpyNoirPalette.CrimsonBright.copy(alpha = 0.78f) else SpyNoirPalette.BrassMid.copy(alpha = 0.56f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = if (compact) 8.dp else 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpyTimerPlaque(
                    remainingMs = liveRemainingMs,
                    urgentThresholdSec = 30,
                    compact = compact,
                    testTag = "spy_discussion_timer"
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SpyNoirPalette.ObsidianPlaque,
                    border = BorderStroke(1.dp, SpyNoirPalette.BrassMid.copy(alpha = 0.4f)),
                    modifier = Modifier.weight(1f, fill = false).padding(start = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 5.dp else 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RecordVoiceOver,
                            contentDescription = null,
                            tint = SpyNoirPalette.BrassBright,
                            modifier = Modifier.size(if (compact) 14.dp else 16.dp)
                        )
                        Text(
                            text = "شروع‌کننده: $startingAskerName",
                            style = spyTightTextStyle(
                                MaterialTheme.typography.labelMedium,
                                fontSize = if (compact) 11.sp else 12.sp,
                                lineHeight = 15.sp
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = SpyNoirPalette.IvoryCream,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("spy_starting_asker_label")
                        )
                    }
                }
            }

            val spyTotalSec = roundDurationSec.coerceAtLeast(1)
            PulsingUrgentTimerBar(
                remainingSeconds = totalSec,
                totalSeconds = maxOf(spyTotalSec, totalSec),
                barHeight = if (compact) 6.dp else 8.dp
            )
        }
    }
}

@Composable
private fun SpyDiscussionActionsColumn(
    showPeekRole: Boolean,
    isLocalEliminated: Boolean,
    canAccuseNow: Boolean,
    cooldownRemainingSec: Int,
    isLocalSheriff: Boolean,
    isLocalTrueSpy: Boolean,
    compact: Boolean,
    onTogglePeek: () -> Unit,
    onOpenAccuse: () -> Unit,
    onOpenSheriff: () -> Unit,
    onOpenVoluntaryGuess: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onTogglePeek,
                border = BorderStroke(1.2.dp, SpyNoirPalette.BrassMid.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SpyNoirPalette.ObsidianDossier,
                    contentColor = SpyNoirPalette.IvoryCream
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(0.46f)
                    .heightIn(min = 48.dp)
                    .testTag("spy_discussion_peek_role_button")
            ) {
                Icon(
                    imageVector = if (showPeekRole) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = null,
                    tint = SpyNoirPalette.BrassBright,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (showPeekRole) "پنهان نقش" else "مشاهده نقش",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = spyTightTextStyle(
                        MaterialTheme.typography.labelLarge,
                        fontSize = if (compact) 11.5.sp else 12.5.sp,
                        lineHeight = 15.sp
                    )
                )
            }

            BeveledGameButton(
                text = when {
                    isLocalEliminated -> "حذف‌شده"
                    canAccuseNow -> "شروع اتهام"
                    else -> "صبر ${spyBidiIsolate("${PersianDigits.format(cooldownRemainingSec)}ث")}"
                },
                onClick = onOpenAccuse,
                enabled = canAccuseNow && !isLocalEliminated,
                icon = Icons.Filled.HowToVote,
                topColor = Color(0xFFD62848),
                bottomLipColor = Color(0xFF88132B),
                contentColor = Color.White,
                cornerRadius = 14.dp,
                lipDepth = 4.dp,
                modifier = Modifier
                    .weight(0.54f)
                    .heightIn(min = 48.dp)
                    .testTag("spy_start_accusation_button")
            )
        }

        if (isLocalSheriff && !isLocalEliminated) {
            BeveledGameButton(
                text = "شلیک کلانتر (یک‌بار در راند)",
                onClick = onOpenSheriff,
                icon = Icons.Filled.Gavel,
                topColor = SpyNoirPalette.CrimsonAccent,
                bottomLipColor = Color(0xFF6B101E),
                contentColor = Color.White,
                cornerRadius = 14.dp,
                lipDepth = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("spy_sheriff_shoot_button")
            )
        }

        if (isLocalTrueSpy && !isLocalEliminated) {
            FilledTonalButton(
                onClick = onOpenVoluntaryGuess,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = Color(0xFF4F2E12),
                    contentColor = SpyNoirPalette.BrassBright
                ),
                border = BorderStroke(1.2.dp, SpyNoirPalette.BrassMid.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("spy_voluntary_guess_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "حدس مکان مخفی (ویژه جاسوس)",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpyLocationsReferenceDesk(
    locations: List<SpyLocation>,
    crossedOutLocationIds: Set<String>,
    compact: Boolean,
    useGrid: Boolean,
    onToggleLocation: (String) -> Unit,
    onClearCrossed: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SpyNoirPalette.ObsidianDossier,
        border = BorderStroke(1.2.dp, SpyNoirPalette.BrassMid.copy(alpha = 0.48f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (useGrid) Modifier.fillMaxHeight() else Modifier)
                .padding(if (compact) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "دفترچه مکان‌های احتمالی",
                    style = spyTightTextStyle(
                        MaterialTheme.typography.titleSmall,
                        fontSize = if (compact) 12.5.sp else 14.sp,
                        lineHeight = 17.sp
                    ),
                    fontWeight = FontWeight.Bold,
                    color = SpyNoirPalette.BrassBright
                )
                if (crossedOutLocationIds.isNotEmpty()) {
                    TextButton(
                        onClick = onClearCrossed,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "پاک کردن",
                            color = SpyNoirPalette.EmeraldBright,
                            style = spyTightTextStyle(
                                MaterialTheme.typography.labelMedium,
                                fontSize = 11.sp,
                                lineHeight = 13.sp
                            )
                        )
                    }
                }
            }
            if (!compact) {
                Text(
                    text = "برای یادداشت شخصی، روی هر مکان بزنید تا خط بخورد.",
                    style = spyTightTextStyle(
                        MaterialTheme.typography.labelSmall,
                        fontSize = 11.sp,
                        lineHeight = 14.sp
                    ),
                    color = SpyNoirPalette.TextMutedWarm
                )
            }

            if (useGrid) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(items = locations, key = { it.id }) { loc ->
                        val isCrossed = loc.id in crossedOutLocationIds
                        SpyLocationTile(
                            location = loc,
                            isCrossed = isCrossed,
                            compact = true,
                            testTag = "spy_location_chip_${loc.id}",
                            onClick = { onToggleLocation(loc.id) }
                        )
                    }
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    locations.forEach { loc ->
                        val isCrossed = loc.id in crossedOutLocationIds
                        SpyLocationTile(
                            location = loc,
                            isCrossed = isCrossed,
                            compact = compact,
                            testTag = "spy_location_chip_${loc.id}",
                            onClick = { onToggleLocation(loc.id) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * صفحات رأی‌گیری میان‌راند (`VOTING`)، رأی‌گیری نهایی (`FINAL_VOTING`) و حدس شانس آخر جاسوس/مستر وایت (`SPY_GUESS`).
 */
@Composable
fun SpyVotingAndGuessScreen(
    snapshot: LiveSessionUiSnapshot,
    spyState: SpyMatchState,
    onCastVote: (PlayerId?) -> Unit,
    onSubmitLastChanceGuess: (String) -> Unit,
    onProposeEarlyTermination: () -> Unit,
    onCastEarlyTerminationVote: (Boolean) -> Unit,
    onRequestLeaveRoom: () -> Unit,
    modifier: Modifier = Modifier,
    onSubmitMrWhiteWordGuess: (String) -> Unit = {}
) {
    val round = spyState.currentRound ?: return
    val remainingActiveIds = round.remainingActivePlayerIds(spyState.activePlayerIds)
    val isLocalEliminated = snapshot.localPlayerId !in remainingActiveIds
    var showLeaveConfirm by remember { mutableStateOf(false) }
    var searchQuery by remember(spyState.currentRoundIndex, spyState.phase) { mutableStateOf("") }
    val haptics = rememberTabletopHaptics()

    BackHandler { showLeaveConfirm = true }

    val screenTitle = when (spyState.phase) {
        SpyRoundPhase.VOTING -> "رأی‌گیری اتهام"
        SpyRoundPhase.FINAL_VOTING -> "رأی‌گیری نهایی"
        SpyRoundPhase.SPY_GUESS -> if (round.pendingMrWhiteGuessMode) "حدس مستر وایت" else "شانس آخر جاسوس"
        else -> "جاسوس"
    }

    val screenTestTag = when (spyState.phase) {
        SpyRoundPhase.VOTING -> "spy_voting_screen"
        SpyRoundPhase.FINAL_VOTING -> "spy_final_voting_screen"
        SpyRoundPhase.SPY_GUESS -> "spy_guess_screen"
        else -> "spy_voting_screen"
    }

    SpyNoirTableShell(
        mood = SpyNoirMood.ALERT,
        modifier = modifier.testTag(screenTestTag)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            val isLandscape = maxWidth >= maxHeight
            val isCompactPortrait = !isLandscape && (maxHeight < 560.dp || maxWidth < 360.dp)
            val compact = isLandscape || isCompactPortrait

            RadialBurstEffectOverlay(
                triggerKey = "spy_vote_${spyState.currentRoundIndex}_${spyState.phase}_${round.voteSeqCounter}_${round.activeVote?.votesByVoter?.size ?: 0}",
                colors = listOf(
                    SpyNoirPalette.CrimsonBright,
                    SpyNoirPalette.BrassBright,
                    SpyNoirPalette.EmeraldBright
                )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = if (isLandscape) 980.dp else 680.dp)
                    .align(Alignment.TopCenter),
                verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
            ) {
                SpyCompactHudBar(
                    phase = spyState.phase,
                    mood = SpyNoirMood.ALERT,
                    roundIndex = spyState.currentRoundIndex,
                    totalRounds = spyState.config.totalRounds,
                    titleFa = screenTitle,
                    compact = compact,
                    onProposeEarlyTermination = onProposeEarlyTermination,
                    onRequestLeaveRoom = { showLeaveConfirm = true }
                )

                EarlyTerminationVoteBanner(
                    roomState = snapshot.roomState,
                    localPlayerId = snapshot.localPlayerId,
                    nowMonotonicMs = snapshot.currentMonotonicMs,
                    onCastVote = onCastEarlyTerminationVote,
                    syncedVoteRemainingMs = snapshot.syncedTimerRemainingMsByKey[SyncedTimerKeys.EARLY_TERMINATION_VOTE],
                    syncedCooldownRemainingMs = snapshot.syncedTimerRemainingMsByKey[SyncedTimerKeys.EARLY_TERMINATION_COOLDOWN]
                )

                when (spyState.phase) {
                    SpyRoundPhase.VOTING -> {
                        val vote = round.activeVote
                        val accusedId = vote?.accusedPlayerId
                        val accusedName = accusedId?.let { spyState.participants[it]?.displayName ?: it.value } ?: "—"
                        val accuserName = vote?.accuserPlayerId?.let { spyState.participants[it]?.displayName ?: it.value } ?: "—"
                        val myVoteRecorded = vote != null && snapshot.localPlayerId in vote.votesByVoter
                        val isAccusedLocal = accusedId == snapshot.localPlayerId
                        val yesCount = if (vote != null && accusedId != null) vote.countVotesFor(accusedId) else 0
                        val noCount = vote?.countRejections() ?: 0
                        val voteRemainingMs = vote?.expiresAtLogicalMs?.let { exp ->
                            (exp - snapshot.currentMonotonicMs).coerceAtLeast(0L)
                        }
                        val liveVoteRemainingMs = rememberSyncedCountdownRemainingMs(
                            phaseInstanceKey = "spy_vote_timer:${spyState.matchId}:${round.roundIndex}:${vote?.voteSeq}",
                            baseRemainingMs = voteRemainingMs,
                            isActive = vote != null && voteRemainingMs != null
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Surface(
                                modifier = Modifier
                                    .widthIn(max = 560.dp)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                shape = RoundedCornerShape(18.dp),
                                color = SpyNoirPalette.WalnutCard,
                                border = BorderStroke(1.5.dp, SpyNoirPalette.CrimsonBright.copy(alpha = 0.68f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(if (compact) 14.dp else 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp)
                                ) {
                                    SpyTopSecretStamp(textFa = "اتهام رسمی", compact = compact)
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_noir_vote_gavel),
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(if (compact) 38.dp else 46.dp),
                                    )
                                    Text(
                                        text = "$accuserName بازیکن «$accusedName» را متهم کرد!",
                                        style = spyTightTextStyle(
                                            MaterialTheme.typography.titleMedium,
                                            fontSize = if (compact) 14.sp else 17.sp,
                                            lineHeight = if (compact) 19.sp else 23.sp
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = SpyNoirPalette.IvoryCream,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "آیا «$accusedName» جاسوس است؟ اکثریت آرای سایر بازیکنان ملاک است.",
                                        style = spyTightTextStyle(
                                            MaterialTheme.typography.bodySmall,
                                            fontSize = if (compact) 11.5.sp else 13.sp,
                                            lineHeight = 17.sp
                                        ),
                                        color = SpyNoirPalette.TextMutedWarm,
                                        textAlign = TextAlign.Center
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val yesStr = spyBidiIsolate(PersianDigits.format(yesCount))
                                        val noStr = spyBidiIsolate(PersianDigits.format(noCount))
                                        Text(
                                            text = "موافق: $yesStr • مخالف: $noStr",
                                            style = spyTightTextStyle(
                                                MaterialTheme.typography.titleSmall,
                                                fontSize = if (compact) 12.5.sp else 14.sp,
                                                lineHeight = 17.sp,
                                                tabularNums = true
                                            ),
                                            fontWeight = FontWeight.Bold,
                                            color = SpyNoirPalette.BrassBright,
                                            modifier = Modifier.testTag("spy_vote_tally")
                                        )
                                        if (liveVoteRemainingMs != null) {
                                            CompactGamePhaseTimerPill(
                                                remainingMs = liveVoteRemainingMs,
                                                urgentThresholdSec = 5,
                                                warningThresholdSec = 12,
                                                unitSuffix = "ث",
                                                testTag = "spy_vote_timer_pill"
                                            )
                                        }
                                    }

                                    if (isAccusedLocal || isLocalEliminated) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = SpyNoirPalette.ObsidianPlaque,
                                            border = BorderStroke(1.dp, SpyNoirPalette.BrassMid.copy(alpha = 0.4f))
                                        ) {
                                            Text(
                                                text = if (isAccusedLocal) {
                                                    "شما متهم این رأی‌گیری هستید و در انتظار نتیجه سایر بازیکنان می‌مانید."
                                                } else {
                                                    "شما قبلاً حذف شده‌اید و در این رأی‌گیری شرکت نمی‌کنید."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SpyNoirPalette.TextMutedWarm,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            BeveledGameButton(
                                                text = "بله، جاسوس است",
                                                onClick = {
                                                    if (accusedId != null) {
                                                        haptics.accentPulse()
                                                        onCastVote(accusedId)
                                                    }
                                                },
                                                enabled = !myVoteRecorded && accusedId != null,
                                                topColor = SpyNoirPalette.CrimsonAccent,
                                                bottomLipColor = Color(0xFF6B101E),
                                                contentColor = Color.White,
                                                cornerRadius = 14.dp,
                                                lipDepth = 4.dp,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("spy_vote_confirm_accused")
                                            )
                                            OutlinedButton(
                                                onClick = {
                                                    haptics.lightTap()
                                                    onCastVote(null)
                                                },
                                                enabled = !myVoteRecorded,
                                                border = BorderStroke(1.2.dp, SpyNoirPalette.BrassMid.copy(alpha = 0.65f)),
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    containerColor = SpyNoirPalette.ObsidianDossier,
                                                    contentColor = SpyNoirPalette.IvoryCream
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("spy_vote_reject_accusation")
                                            ) {
                                                Text(
                                                    text = "خیر، ادامه بازی",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (myVoteRecorded) {
                                            Text(
                                                text = "رأی شما ثبت شد. در انتظار سایر بازیکنان...",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = SpyNoirPalette.EmeraldBright
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SpyRoundPhase.FINAL_VOTING -> {
                        val vote = round.activeVote
                        val myVoteRecorded = vote != null && snapshot.localPlayerId in vote.votesByVoter
                        val candidates = spyState.participants.values
                            .filter { it.playerId in remainingActiveIds && it.playerId != snapshot.localPlayerId }
                            .sortedBy { it.joinOrder }
                        val castCount = vote?.votesByVoter?.size ?: 0
                        val progressStr = spyBidiIsolate(
                            "${PersianDigits.format(castCount)}/${PersianDigits.format(remainingActiveIds.size)}"
                        )

                        val headerContent: @Composable () -> Unit = {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = SpyNoirPalette.WalnutCard,
                                border = BorderStroke(1.4.dp, SpyNoirPalette.CrimsonBright.copy(alpha = 0.65f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(if (compact) 12.dp else 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "زمان گفت‌وگو به پایان رسید!",
                                        style = spyTightTextStyle(
                                            MaterialTheme.typography.titleMedium,
                                            fontSize = if (compact) 14.sp else 17.sp,
                                            lineHeight = 20.sp
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = SpyNoirPalette.IvoryCream
                                    )
                                    Text(
                                        text = "به مشکوک‌ترین بازیکن رأی دهید. در صورت تساوی، جاسوس‌ها پیروز می‌شوند.",
                                        style = spyTightTextStyle(
                                            MaterialTheme.typography.bodySmall,
                                            fontSize = if (compact) 11.sp else 12.5.sp,
                                            lineHeight = 16.sp
                                        ),
                                        color = SpyNoirPalette.TextMutedWarm
                                    )
                                    Text(
                                        text = "آرای ثبت‌شده: $progressStr",
                                        style = spyTightTextStyle(
                                            MaterialTheme.typography.labelLarge,
                                            fontSize = 12.sp,
                                            lineHeight = 15.sp,
                                            tabularNums = true
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = SpyNoirPalette.BrassBright
                                    )
                                }
                            }
                        }

                        if (isLandscape) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(modifier = Modifier.weight(0.38f)) { headerContent() }
                                LazyColumn(
                                    modifier = Modifier
                                        .weight(0.62f)
                                        .fillMaxHeight(),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    items(items = candidates, key = { it.playerId.value }) { candidate ->
                                        val votesForCandidate = vote?.countVotesFor(candidate.playerId) ?: 0
                                        SpySuspectDossierCard(
                                            displayName = candidate.displayName,
                                            subtitle = null,
                                            trailingBadge = "${spyBidiIsolate(PersianDigits.format(votesForCandidate))} رأی",
                                            enabled = !myVoteRecorded && !isLocalEliminated,
                                            compact = true,
                                            testTag = "spy_final_vote_target_${candidate.playerId.value}",
                                            onClick = {
                                                haptics.accentPulse()
                                                onCastVote(candidate.playerId)
                                            }
                                        )
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item(key = "final_vote_header") { headerContent() }
                                items(items = candidates, key = { it.playerId.value }) { candidate ->
                                    val votesForCandidate = vote?.countVotesFor(candidate.playerId) ?: 0
                                    SpySuspectDossierCard(
                                        displayName = candidate.displayName,
                                        subtitle = null,
                                        trailingBadge = "${spyBidiIsolate(PersianDigits.format(votesForCandidate))} رأی",
                                        enabled = !myVoteRecorded && !isLocalEliminated,
                                        compact = compact,
                                        testTag = "spy_final_vote_target_${candidate.playerId.value}",
                                        onClick = {
                                            haptics.accentPulse()
                                            onCastVote(candidate.playerId)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    SpyRoundPhase.SPY_GUESS -> {
                        val caughtSpyId = round.caughtSpyPlayerId
                        val caughtSpyName = caughtSpyId?.let { spyState.participants[it]?.displayName ?: it.value } ?: "—"
                        val isLocalCaughtSpy = caughtSpyId == snapshot.localPlayerId

                        if (round.pendingMrWhiteGuessMode) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                if (isLocalCaughtSpy) {
                                    MrWhiteWordGuessCard(
                                        onSubmitWordGuess = onSubmitMrWhiteWordGuess
                                    )
                                } else {
                                    SpyWaitingGuessCard(
                                        titleFa = "مستر وایت ($caughtSpyName) شناسایی شد!",
                                        subtitleFa = "در حال انتظار برای حدس متنی کلمه شهروندان توسط $caughtSpyName...",
                                        testTag = "spy_waiting_mr_white_guess_card"
                                    )
                                }
                            }
                        } else if (isLocalCaughtSpy) {
                            val filteredLocations = spyState.enabledLocations.filter { loc ->
                                searchQuery.isBlank() || loc.nameFa.contains(searchQuery.trim(), ignoreCase = true)
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    color = SpyNoirPalette.WalnutCard,
                                    border = BorderStroke(1.4.dp, SpyNoirPalette.CrimsonBright.copy(alpha = 0.72f))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(if (compact) 10.dp else 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "شناسایی شدید — فرصت آخر برای حدس مکان!",
                                            style = spyTightTextStyle(
                                                MaterialTheme.typography.titleSmall,
                                                fontSize = if (compact) 13.sp else 15.sp,
                                                lineHeight = 18.sp
                                            ),
                                            fontWeight = FontWeight.Bold,
                                            color = SpyNoirPalette.BrassBright
                                        )
                                        OutlinedTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            label = { Text("جست‌وجوی مکان...") },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Filled.Search,
                                                    contentDescription = null,
                                                    tint = SpyNoirPalette.BrassBright
                                                )
                                            },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = SpyNoirPalette.BrassBright,
                                                unfocusedBorderColor = SpyNoirPalette.BrassMid.copy(alpha = 0.5f),
                                                focusedTextColor = SpyNoirPalette.IvoryCream,
                                                unfocusedTextColor = SpyNoirPalette.IvoryCream,
                                                focusedLabelColor = SpyNoirPalette.BrassBright,
                                                unfocusedLabelColor = SpyNoirPalette.TextMutedWarm
                                            ),
                                            textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Rtl),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("spy_last_chance_search_input")
                                        )
                                    }
                                }

                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = if (isLandscape) 132.dp else 142.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    items(items = filteredLocations, key = { it.id }) { loc ->
                                        SpyLocationTile(
                                            location = loc,
                                            isCrossed = false,
                                            compact = compact,
                                            showCategory = true,
                                            testTag = "spy_last_chance_location_${loc.id}",
                                            onClick = {
                                                haptics.accentPulse()
                                                onSubmitLastChanceGuess(loc.id)
                                            }
                                        )
                                    }
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                SpyWaitingGuessCard(
                                    titleFa = "جاسوس ($caughtSpyName) شناسایی شد!",
                                    subtitleFa = "در حال انتظار برای حدس شانس آخر مکان توسط $caughtSpyName...",
                                    testTag = "spy_waiting_last_chance_card"
                                )
                            }
                        }
                    }

                    else -> Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        if (showLeaveConfirm) {
            SpyLeaveMatchConfirmDialog(
                onConfirm = {
                    showLeaveConfirm = false
                    onRequestLeaveRoom()
                },
                onDismiss = { showLeaveConfirm = false }
            )
        }
    }
}

@Composable
private fun SpyWaitingGuessCard(
    titleFa: String,
    subtitleFa: String,
    testTag: String
) {
    Surface(
        modifier = Modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = SpyNoirPalette.WalnutCard,
        border = BorderStroke(1.4.dp, spyBrassBorderBrush())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(
                color = SpyNoirPalette.BrassBright,
                trackColor = SpyNoirPalette.ObsidianPlaque
            )
            Text(
                text = titleFa,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = SpyNoirPalette.IvoryCream,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitleFa,
                style = MaterialTheme.typography.bodyMedium,
                color = SpyNoirPalette.TextMutedWarm,
                textAlign = TextAlign.Center
            )
        }
    }
}


@Composable
private fun SpyPrivateCardSurface(
    roleCard: SpyPrivateRoleCard?,
    isRevealed: Boolean,
    onToggleReveal: () -> Unit,
    toggleButtonTestTag: String,
    compact: Boolean = false
) {
    // ناوردای ضدافشا: در حالت جاسوس کور/مستر وایت، ظاهر شهروند و جاسوس کور کاملاً خنثی و یکسان است!
    val isAlertStyledCard = roleCard?.secretRole == SpySecretRole.SPY ||
        roleCard?.secretRole == SpySecretRole.MR_WHITE
    val isJokerStyledCard = roleCard?.secretRole == SpySecretRole.JOKER

    val containerColor = when {
        !isRevealed -> SpyNoirPalette.ObsidianDossier
        isAlertStyledCard -> Color(0xFF42111C)
        isJokerStyledCard -> Color(0xFF3E2B0D)
        else -> SpyNoirPalette.ParchmentLight
    }
    val contentColor = when {
        !isRevealed -> SpyNoirPalette.IvoryCream
        isAlertStyledCard -> Color(0xFFFFECEF)
        isJokerStyledCard -> SpyNoirPalette.IvoryCream
        else -> SpyNoirPalette.ParchmentInk
    }

    val animationsEnabled = LocalTabletopAnimationsEnabled.current
    val effectiveFlipMs = if (GamePacingConfig.instantForTests || !animationsEnabled) 0 else 600

    val animatedBorderColor by animateColorAsState(
        targetValue = when {
            !isRevealed -> SpyNoirPalette.CrimsonBright.copy(alpha = 0.65f)
            isAlertStyledCard -> SpyNoirPalette.CrimsonBright.copy(alpha = 0.85f)
            isJokerStyledCard -> SpyNoirPalette.BrassBright.copy(alpha = 0.85f)
            else -> SpyNoirPalette.BrassMid.copy(alpha = 0.9f)
        },
        animationSpec = tween(durationMillis = if (effectiveFlipMs == 0) 0 else 240),
        label = "spy_role_card_border"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("spy_private_role_card"),
        verticalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 10.dp)
    ) {
        Card3DFlip(
            isFaceUp = isRevealed,
            flipDurationMs = effectiveFlipMs,
            modifier = Modifier.fillMaxWidth(),
            backContent = {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = SpyNoirPalette.ObsidianDossier,
                    border = BorderStroke(1.8.dp, SpyNoirPalette.CrimsonBright.copy(alpha = 0.65f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(if (compact) 16.dp else 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 11.dp)
                    ) {
                        SpyTopSecretStamp(textFa = "محرمانه • طبقه یک", compact = compact)
                        Image(
                            painter = painterResource(id = R.drawable.ic_noir_sealed_envelope),
                            contentDescription = "کارت مخفی است",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(if (compact) 84.dp else 108.dp)
                        )
                        Text(
                            text = "کارت نقش شما پنهان است",
                            style = spyTightTextStyle(
                                MaterialTheme.typography.titleLarge,
                                fontSize = if (compact) 16.sp else 19.sp,
                                lineHeight = 23.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = SpyNoirPalette.IvoryCream,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("spy_card_hidden_label")
                        )
                        Text(
                            text = "فقط زمانی که اطرافیان نمی‌بینند دکمه زیر را لمس کنید.",
                            style = spyTightTextStyle(
                                MaterialTheme.typography.bodySmall,
                                fontSize = if (compact) 11.5.sp else 12.5.sp,
                                lineHeight = 16.sp
                            ),
                            color = SpyNoirPalette.TextMutedWarm,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            },
            frontContent = {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = containerColor,
                    border = BorderStroke(2.dp, animatedBorderColor)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(if (compact) 16.dp else 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
                    ) {
                        if (roleCard == null) {
                            CircularProgressIndicator(color = SpyNoirPalette.BrassMid)
                            Text(
                                text = "در حال آماده‌سازی کارت...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = contentColor
                            )
                        } else if (roleCard.variantMode.usesSimilarWordCatalog) {
                            when (roleCard.secretRole) {
                                SpySecretRole.MR_WHITE -> {
                                    SpyTopSecretStamp(textFa = "مأمور بدون کلمه", accent = SpyNoirPalette.CrimsonBright, compact = compact)
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_spy_classified_badge),
                                        contentDescription = "نقش مستر وایت",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(if (compact) 52.dp else 64.dp)
                                    )
                                    Text(
                                        text = "شما مستر وایت هستید!",
                                        style = spyTightTextStyle(
                                            MaterialTheme.typography.headlineSmall,
                                            fontSize = if (compact) 17.sp else 21.sp,
                                            lineHeight = 25.sp
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = contentColor,
                                        modifier = Modifier.testTag("spy_card_mr_white_title")
                                    )
                                    Text(
                                        text = "هیچ کلمه‌ای ندارید! با گوش دادن به توصیف بقیه وانمود کنید کلمه را می‌دانید.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = contentColor,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                else -> {
                                    // هسته کاملاً خنثی و یکسان برای شهروند، خبرچین و جاسوس کور!
                                    SpyTopSecretStamp(textFa = "پرونده محرمانه", accent = SpyNoirPalette.BrassDeep, compact = compact)
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = "کلمه مخفی",
                                        modifier = Modifier.size(if (compact) 38.dp else 46.dp),
                                        tint = SpyNoirPalette.BrassDeep
                                    )
                                    Text(
                                        text = "کلمه مخفی شما:",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = contentColor,
                                        modifier = Modifier.testTag("spy_card_neutral_word_title")
                                    )
                                    Text(
                                        text = roleCard.locationNameFa.orEmpty(),
                                        style = spyTightTextStyle(
                                            MaterialTheme.typography.headlineLarge,
                                            fontSize = if (compact) 24.sp else 28.sp,
                                            lineHeight = 32.sp
                                        ),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = contentColor,
                                        modifier = Modifier.testTag("spy_card_citizen_location")
                                    )
                                    if (!roleCard.locationCategoryFa.isNullOrBlank()) {
                                        Text(
                                            text = "دسته: ${roleCard.locationCategoryFa}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = contentColor.copy(alpha = 0.8f)
                                        )
                                    }
                                    if (roleCard.secretRole == SpySecretRole.INFORMANT) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color(0x20155E75),
                                            border = BorderStroke(1.dp, SpyNoirPalette.BrassMid.copy(alpha = 0.5f))
                                        ) {
                                            val targets = if (roleCard.knownSpyNamesFa.isEmpty()) {
                                                "—"
                                            } else {
                                                roleCard.knownSpyNamesFa.joinToString("، ")
                                            }
                                            Text(
                                                text = "نقش خبرچین • جاسوس‌های کور: $targets",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = contentColor,
                                                modifier = Modifier
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                                    .testTag("spy_card_informant_badge")
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (roleCard.secretRole == SpySecretRole.SPY) {
                            SpyTopSecretStamp(textFa = "مأموریت نفوذ", accent = SpyNoirPalette.CrimsonBright, compact = compact)
                            Image(
                                painter = painterResource(id = R.drawable.ic_spy_classified_badge),
                                contentDescription = "نقش جاسوس",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(if (compact) 52.dp else 64.dp)
                            )
                            Text(
                                text = "شما جاسوس هستید!",
                                style = spyTightTextStyle(
                                    MaterialTheme.typography.headlineSmall,
                                    fontSize = if (compact) 18.sp else 22.sp,
                                    lineHeight = 26.sp
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = contentColor,
                                modifier = Modifier.testTag("spy_card_spy_title")
                            )
                            Text(
                                text = "مکان مخفی را نمی‌دانید! با گوش دادن هوشمندانه مکان را حدس بزنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor.copy(alpha = 0.9f),
                                textAlign = TextAlign.Center
                            )
                            if (!roleCard.hintCategoryFa.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = SpyNoirPalette.ObsidianPlaque,
                                    border = BorderStroke(1.dp, SpyNoirPalette.BrassMid.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "راهنمای دسته مکان: ${roleCard.hintCategoryFa}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SpyNoirPalette.BrassBright,
                                        modifier = Modifier
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                            .testTag("spy_card_spy_hint")
                                    )
                                }
                            }
                            if (roleCard.fellowSpyNamesFa.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = SpyNoirPalette.ObsidianPlaque,
                                    border = BorderStroke(1.dp, SpyNoirPalette.CrimsonBright.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "هم‌تیمی‌های جاسوس شما: ${roleCard.fellowSpyNamesFa.joinToString("، ")}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SpyNoirPalette.IvoryCream,
                                        modifier = Modifier
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                            .testTag("spy_card_fellow_spies")
                                    )
                                }
                            }
                        } else if (roleCard.secretRole == SpySecretRole.JOKER) {
                            SpyTopSecretStamp(textFa = "تیم جاسوس • جوکر", accent = SpyNoirPalette.BrassBright, compact = compact)
                            Icon(
                                imageVector = Icons.Filled.Flag,
                                contentDescription = "نقش جوکر",
                                modifier = Modifier.size(if (compact) 36.dp else 44.dp),
                                tint = SpyNoirPalette.BrassBright
                            )
                            Text(
                                text = "شما جوکر هستید!",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = contentColor,
                                modifier = Modifier.testTag("spy_card_joker_title")
                            )
                            Text(
                                text = roleCard.locationNameFa.orEmpty(),
                                style = spyTightTextStyle(
                                    MaterialTheme.typography.headlineLarge,
                                    fontSize = if (compact) 22.sp else 27.sp,
                                    lineHeight = 31.sp
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = SpyNoirPalette.BrassBright,
                                modifier = Modifier.testTag("spy_card_citizen_location")
                            )
                            Text(
                                text = "طوری رفتار کنید که به شما شک کنند و با رأی‌گیری یا تیر کلانتر حذف شوید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor.copy(alpha = 0.9f),
                                textAlign = TextAlign.Center
                            )
                        } else {
                            SpyTopSecretStamp(
                                textFa = if (roleCard.secretRole == SpySecretRole.SHERIFF) "نشان کلانتر" else "مجوز شهروند",
                                accent = SpyNoirPalette.EmeraldAccent,
                                compact = compact
                            )
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = "نقش شهروند",
                                modifier = Modifier.size(if (compact) 36.dp else 44.dp),
                                tint = SpyNoirPalette.EmeraldAccent
                            )
                            Text(
                                text = if (roleCard.secretRole == SpySecretRole.SHERIFF) "شما کلانتر هستید" else "شما شهروند هستید",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = contentColor,
                                modifier = Modifier.testTag("spy_card_citizen_title")
                            )
                            Text(
                                text = roleCard.locationNameFa.orEmpty(),
                                style = spyTightTextStyle(
                                    MaterialTheme.typography.headlineLarge,
                                    fontSize = if (compact) 24.sp else 28.sp,
                                    lineHeight = 32.sp
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = contentColor,
                                modifier = Modifier.testTag("spy_card_citizen_location")
                            )
                            if (!roleCard.locationCategoryFa.isNullOrBlank()) {
                                Text(
                                    text = "دسته: ${roleCard.locationCategoryFa}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = contentColor.copy(alpha = 0.78f)
                                )
                            }
                            if (roleCard.secretRole == SpySecretRole.SHERIFF) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0x22B42336),
                                    border = BorderStroke(1.dp, SpyNoirPalette.CrimsonAccent.copy(alpha = 0.55f))
                                ) {
                                    Text(
                                        text = "نقش کلانتر • یک بار در گفت‌وگو امکان شلیک دارید",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = contentColor,
                                        modifier = Modifier
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                            .testTag("spy_card_sheriff_badge")
                                    )
                                }
                            } else if (!roleCard.roleNameFa.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0x180E7454),
                                    border = BorderStroke(1.dp, SpyNoirPalette.EmeraldAccent.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "نقش تخصصی شما: ${roleCard.roleNameFa}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = contentColor,
                                        modifier = Modifier
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                            .testTag("spy_card_citizen_role")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        )

        BeveledGameButton(
            text = if (isRevealed) "پنهان کردن کارت" else "نمایش کارت نقش",
            onClick = onToggleReveal,
            icon = if (isRevealed) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
            topColor = if (isRevealed) Color(0xFF475569) else SpyNoirPalette.TealAction,
            bottomLipColor = if (isRevealed) Color(0xFF1E293B) else SpyNoirPalette.TealDeep,
            contentColor = Color.White,
            cornerRadius = 14.dp,
            lipDepth = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(toggleButtonTestTag)
        )
    }
}

@Composable
private fun SpyLocationPickerDialog(
    title: String,
    subtitle: String,
    locations: List<SpyLocation>,
    onSelectLocation: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(locations, query) {
        locations.filter { query.isBlank() || it.nameFa.contains(query.trim(), ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SpyNoirPalette.WalnutCard,
        titleContentColor = SpyNoirPalette.BrassBright,
        textContentColor = SpyNoirPalette.TextMutedWarm,
        modifier = Modifier.testTag("spy_voluntary_guess_dialog"),
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SpyNoirPalette.TextMutedWarm
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("جست‌وجوی مکان...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SpyNoirPalette.BrassBright,
                        unfocusedBorderColor = SpyNoirPalette.BrassMid.copy(alpha = 0.5f),
                        focusedTextColor = SpyNoirPalette.IvoryCream,
                        unfocusedTextColor = SpyNoirPalette.IvoryCream,
                        focusedLabelColor = SpyNoirPalette.BrassBright,
                        unfocusedLabelColor = SpyNoirPalette.TextMutedWarm
                    ),
                    textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Rtl),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(items = filtered, key = { it.id }) { loc ->
                        SpyLocationTile(
                            location = loc,
                            isCrossed = false,
                            compact = true,
                            showCategory = true,
                            testTag = "spy_voluntary_location_${loc.id}",
                            onClick = { onSelectLocation(loc.id) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("انصراف", color = SpyNoirPalette.BrassBright)
            }
        }
    )
}

@Composable
internal fun SpyLeaveMatchConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SpyNoirPalette.WalnutCard,
        titleContentColor = SpyNoirPalette.IvoryCream,
        textContentColor = SpyNoirPalette.TextMutedWarm,
        title = { Text("خروج امن از اتاق", fontWeight = FontWeight.Bold) },
        text = {
            Text("آیا مطمئن هستید می‌خواهید در حین بازی «جاسوس» از اتاق خارج شوید؟")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SpyNoirPalette.CrimsonAccent,
                    contentColor = Color.White
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("خروج امن")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("ادامه بازی", color = SpyNoirPalette.BrassBright)
            }
        }
    )
}


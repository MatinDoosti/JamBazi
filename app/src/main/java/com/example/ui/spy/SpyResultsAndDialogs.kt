package com.example.ui.spy

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.util.PersianDigits
import com.example.game.spy.SpyMatchState
import com.example.game.spy.SpyMatchTerminationReason
import com.example.game.spy.SpyRoundPhase
import com.example.game.spy.SpyRoundResolutionReason
import com.example.game.spy.SpyRoundRevealedOutcome
import com.example.game.spy.SpyRoundWinnerSide
import com.example.game.spy.SpyVariantMode
import com.example.session.LiveSessionUiSnapshot
import com.example.session.SyncedTimerKeys
import com.example.ui.components.RadialBurstEffectOverlay
import com.example.ui.esmfamil.EarlyTerminationVoteBanner
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.motion.BeveledGameButton
import com.example.ui.motion.GameSfxCue
import com.example.ui.motion.GameSfxSynthesizer

/**
 * صفحه افشای رسمی پایان راند و جدول رتبه‌بندی مسابقه (`ROUND_REVEAL` و `MATCH_FINISHED`):
 * - کارت چوب گردو و برنج دوبل با افشای مکان واقعی و جاسوس(ها)
 * - دکمه‌های کنارهم «دست دوباره» (یا ادامه راند بعدی) و «خروج» بلافاصله و بدون اسکرول در افقی (`844×390dp`) و پرتره فشرده (`320×470dp`) دیده می‌شوند.
 */
@Composable
fun SpyRoundRevealAndResultsScreen(
    snapshot: LiveSessionUiSnapshot,
    spyState: SpyMatchState,
    onNextRound: () -> Unit,
    onReturnToLobby: () -> Unit,
    onCastEarlyTerminationVote: (Boolean) -> Unit,
    onRequestLeaveRoom: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showLeaveConfirm by remember { mutableStateOf(false) }
    val haptics = rememberTabletopHaptics()
    BackHandler { showLeaveConfirm = true }

    val outcome = spyState.currentRound?.revealedOutcome ?: spyState.completedRounds.lastOrNull()
    val isMatchFinished = spyState.phase == SpyRoundPhase.MATCH_FINISHED

    LaunchedEffect(spyState.currentRoundIndex, spyState.phase) {
        if (isMatchFinished) {
            haptics.celebrationBurst()
            GameSfxSynthesizer.play(GameSfxCue.VICTORY_FANFARE)
        } else {
            haptics.accentPulse()
            GameSfxSynthesizer.play(GameSfxCue.BLUFF_EXPOSE_STING)
        }
    }

    SpyNoirTableShell(
        mood = SpyNoirMood.VICTORY,
        winnerSide = outcome?.winnerSide,
        modifier = modifier.testTag(if (isMatchFinished) "spy_match_results_screen" else "spy_round_reveal_screen")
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

            if (outcome != null) {
                RadialBurstEffectOverlay(
                    triggerKey = "spy_reveal_${spyState.currentRoundIndex}_${outcome.winnerSide}",
                    colors = listOf(
                        SpyNoirPalette.BrassBright,
                        SpyNoirPalette.EmeraldBright,
                        SpyNoirPalette.CrimsonBright
                    )
                )
                SpyNoirTransitionBanner(
                    triggerKey = "spy_reveal_stamp_${spyState.currentRoundIndex}_${spyState.phase}",
                    drawableRes = R.drawable.ic_spy_classified_badge,
                    titleFa = if (outcome.winnerSide == SpyRoundWinnerSide.CITIZENS) {
                        "پرونده بسته شد • پیروزی شهروندان"
                    } else {
                        "پرونده افشا شد"
                    },
                    accent = if (outcome.winnerSide == SpyRoundWinnerSide.CITIZENS) {
                        SpyNoirPalette.EmeraldBright
                    } else {
                        SpyNoirPalette.CrimsonBright
                    },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = if (isLandscape) 1020.dp else 680.dp)
                    .align(Alignment.TopCenter),
                verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
            ) {
                SpyCompactHudBar(
                    phase = spyState.phase,
                    mood = SpyNoirMood.VICTORY,
                    roundIndex = spyState.currentRoundIndex,
                    totalRounds = spyState.config.totalRounds,
                    titleFa = if (isMatchFinished) "پایان مسابقه جاسوس" else "افشای نتیجه راند",
                    compact = compact,
                    onProposeEarlyTermination = null,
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.50f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (outcome != null) {
                                SpyDebriefOutcomeCard(
                                    spyState = spyState,
                                    outcome = outcome,
                                    compact = true,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                            SpyResultsActionRow(
                                isMatchFinished = isMatchFinished,
                                compact = true,
                                onNextRound = {
                                    haptics.lightTap()
                                    onNextRound()
                                },
                                onPlayAgain = {
                                    haptics.accentPulse()
                                    onReturnToLobby()
                                },
                                onExit = { showLeaveConfirm = true }
                            )
                        }

                        LazyColumn(
                            modifier = Modifier
                                .weight(0.50f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (outcome != null && (outcome.revealPayload.trueRoleByPlayerId.isNotEmpty() || outcome.revealPayload.variantMode != SpyVariantMode.SIMPLE_LOCATION)) {
                                item(key = "roles_breakdown") {
                                    SpyRevealRolesBreakdownCard(
                                        spyState = spyState,
                                        outcome = outcome
                                    )
                                }
                            }
                            item(key = "scoreboard_card") {
                                SpyStandingsCard(
                                    snapshot = snapshot,
                                    spyState = spyState,
                                    outcome = outcome,
                                    compact = true
                                )
                            }
                            if (outcome != null && outcome.finalVotesSnapshot.isNotEmpty()) {
                                item(key = "vote_breakdown") {
                                    SpyVoteBreakdownCard(spyState = spyState, outcome = outcome)
                                }
                            }
                        }
                    }
                } else {
                    // در پرتره و پرتره فشرده، کارت افشا و دکمه‌های دست دوباره/خروج بالای لیست ثابت می‌مانند تا بدون اسکرول در دسترس باشند
                    if (outcome != null) {
                        SpyDebriefOutcomeCard(
                            spyState = spyState,
                            outcome = outcome,
                            compact = compact
                        )
                    }

                    SpyResultsActionRow(
                        isMatchFinished = isMatchFinished,
                        compact = compact,
                        onNextRound = {
                            haptics.lightTap()
                            onNextRound()
                        },
                        onPlayAgain = {
                            haptics.accentPulse()
                            onReturnToLobby()
                        },
                        onExit = { showLeaveConfirm = true }
                    )

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 10.dp)
                    ) {
                        if (isMatchFinished && spyState.terminationReason != null &&
                            spyState.terminationReason != SpyMatchTerminationReason.ALL_ROUNDS_COMPLETED
                        ) {
                            item(key = "termination_note") {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = SpyNoirPalette.ObsidianPlaque,
                                    border = BorderStroke(1.dp, SpyNoirPalette.BrassMid.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = when (spyState.terminationReason) {
                                            SpyMatchTerminationReason.INSUFFICIENT_ACTIVE_PLAYERS ->
                                                "مسابقه به دلیل کاهش بازیکنان فعال به کمتر از ۳ نفر پایان یافت."
                                            SpyMatchTerminationReason.EARLY_TERMINATION ->
                                                "مسابقه با رأی بازیکنان زودتر از موعد پایان یافت."
                                            SpyMatchTerminationReason.ALL_ROUNDS_COMPLETED -> ""
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SpyNoirPalette.TextMutedWarm,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }

                        if (outcome != null && (outcome.revealPayload.trueRoleByPlayerId.isNotEmpty() || outcome.revealPayload.variantMode != SpyVariantMode.SIMPLE_LOCATION)) {
                            item(key = "roles_breakdown") {
                                SpyRevealRolesBreakdownCard(
                                    spyState = spyState,
                                    outcome = outcome
                                )
                            }
                        }

                        item(key = "scoreboard_card") {
                            SpyStandingsCard(
                                snapshot = snapshot,
                                spyState = spyState,
                                outcome = outcome,
                                compact = compact
                            )
                        }

                        if (outcome != null && outcome.finalVotesSnapshot.isNotEmpty()) {
                            item(key = "vote_breakdown") {
                                SpyVoteBreakdownCard(spyState = spyState, outcome = outcome)
                            }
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
private fun SpyDebriefOutcomeCard(
    spyState: SpyMatchState,
    outcome: SpyRoundRevealedOutcome,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val accentColor = when (outcome.winnerSide) {
        SpyRoundWinnerSide.CITIZENS -> SpyNoirPalette.EmeraldBright
        SpyRoundWinnerSide.SPIES -> SpyNoirPalette.CrimsonBright
        SpyRoundWinnerSide.NONE_CANCELLED -> SpyNoirPalette.BrassMid
    }
    val winnerTitleFa = when (outcome.winnerSide) {
        SpyRoundWinnerSide.CITIZENS -> "پیروزی شهروندان!"
        SpyRoundWinnerSide.SPIES -> "پیروزی جاسوس‌ها!"
        SpyRoundWinnerSide.NONE_CANCELLED -> "لغو بدون امتیاز راند"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = SpyNoirPalette.WalnutCard,
        border = BorderStroke(1.6.dp, spyBrassBorderBrush())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 9.dp else 13.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 7.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("spy_reveal_winner_title")
            ) {
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.18f),
                    border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.7f)),
                    modifier = Modifier.size(if (compact) 30.dp else 36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (outcome.winnerSide == SpyRoundWinnerSide.SPIES) {
                                Icons.Filled.Shield
                            } else {
                                Icons.Filled.EmojiEvents
                            },
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(if (compact) 17.dp else 20.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = winnerTitleFa,
                        style = spyTightTextStyle(
                            MaterialTheme.typography.titleMedium,
                            fontSize = if (compact) 14.sp else 17.sp,
                            lineHeight = if (compact) 18.sp else 21.sp
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor
                    )
                    Text(
                        text = resolutionReasonLabelFa(outcome.reason),
                        style = spyTightTextStyle(
                            MaterialTheme.typography.labelSmall,
                            fontSize = if (compact) 10.5.sp else 12.sp,
                            lineHeight = if (compact) 13.5.sp else 16.sp
                        ),
                        color = SpyNoirPalette.TextMutedWarm,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (outcome.winnerSide != SpyRoundWinnerSide.NONE_CANCELLED) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = SpyNoirPalette.ObsidianPlaque,
                    border = BorderStroke(1.dp, SpyNoirPalette.BrassMid.copy(alpha = 0.42f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = if (compact) 6.dp else 8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (outcome.revealPayload.variantMode.usesSimilarWordCatalog) {
                            val citizenWord = outcome.revealPayload.citizenWordFa ?: outcome.revealPayload.locationNameFa
                            val spyWord = outcome.revealPayload.spyWordFa
                            Text(
                                text = if (spyWord != null) {
                                    "کلمه شهروندان: «$citizenWord» • مشابه: «$spyWord»"
                                } else {
                                    "کلمه شهروندان: «$citizenWord»"
                                },
                                style = spyTightTextStyle(
                                    MaterialTheme.typography.titleSmall,
                                    fontSize = if (compact) 12.sp else 13.5.sp,
                                    lineHeight = 16.sp
                                ),
                                fontWeight = FontWeight.Bold,
                                color = SpyNoirPalette.BrassBright,
                                modifier = Modifier.testTag("spy_reveal_true_location")
                            )
                        } else {
                            Text(
                                text = "مکان واقعی: ${outcome.revealPayload.locationNameFa} (${outcome.revealPayload.locationCategoryFa})",
                                style = spyTightTextStyle(
                                    MaterialTheme.typography.titleSmall,
                                    fontSize = if (compact) 12.sp else 13.5.sp,
                                    lineHeight = 16.sp
                                ),
                                fontWeight = FontWeight.Bold,
                                color = SpyNoirPalette.BrassBright,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("spy_reveal_true_location")
                            )
                        }

                        val spyNames = outcome.revealPayload.spyPlayerIds.joinToString("، ") { id ->
                            spyState.participants[id]?.displayName ?: id.value
                        }
                        Text(
                            text = if (outcome.revealPayload.variantMode == SpyVariantMode.MR_WHITE) {
                                "نفوذی / مستر وایت: $spyNames"
                            } else {
                                "جاسوس(ها): $spyNames"
                            },
                            style = spyTightTextStyle(
                                MaterialTheme.typography.labelLarge,
                                fontSize = if (compact) 11.5.sp else 12.5.sp,
                                lineHeight = 15.sp
                            ),
                            color = SpyNoirPalette.IvoryCream,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("spy_reveal_spy_names")
                        )

                        outcome.spyGuess?.let { guess ->
                            val guessedLocName = spyState.enabledLocations
                                .firstOrNull { it.id == guess.guessedLocationId }
                                ?.nameFa ?: guess.guessedLocationId
                            val guesserName = spyState.participants[guess.guesserPlayerId]?.displayName
                                ?: guess.guesserPlayerId.value
                            Text(
                                text = "حدس $guesserName: «$guessedLocName»",
                                style = spyTightTextStyle(
                                    MaterialTheme.typography.labelSmall,
                                    fontSize = 10.5.sp,
                                    lineHeight = 13.5.sp
                                ),
                                color = SpyNoirPalette.TextMutedWarm
                            )
                        }

                        outcome.mrWhiteGuess?.let { mwGuess ->
                            val guesserName = spyState.participants[mwGuess.guesserPlayerId]?.displayName
                                ?: mwGuess.guesserPlayerId.value
                            Text(
                                text = "حدس متنی مستر وایت ($guesserName): «${mwGuess.guessedWordFa}»",
                                style = spyTightTextStyle(
                                    MaterialTheme.typography.labelSmall,
                                    fontSize = 10.5.sp,
                                    lineHeight = 13.5.sp
                                ),
                                color = SpyNoirPalette.TextMutedWarm,
                                modifier = Modifier.testTag("spy_reveal_mr_white_guess")
                            )
                        }

                        outcome.sheriffShot?.let { shot ->
                            val shooterName = spyState.participants[shot.shooterPlayerId]?.displayName ?: shot.shooterPlayerId.value
                            val targetName = spyState.participants[shot.targetPlayerId]?.displayName ?: shot.targetPlayerId.value
                            Text(
                                text = "تیر کلانتر: $shooterName ← $targetName",
                                style = spyTightTextStyle(
                                    MaterialTheme.typography.labelSmall,
                                    fontSize = 10.5.sp,
                                    lineHeight = 13.5.sp
                                ),
                                color = SpyNoirPalette.TextMutedWarm,
                                modifier = Modifier.testTag("spy_reveal_sheriff_shot")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpyResultsActionRow(
    isMatchFinished: Boolean,
    compact: Boolean,
    onNextRound: () -> Unit,
    onPlayAgain: () -> Unit,
    onExit: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isMatchFinished) {
            BeveledGameButton(
                text = "دست دوباره",
                onClick = onPlayAgain,
                icon = Icons.Filled.Replay,
                topColor = SpyNoirPalette.EmeraldAccent,
                bottomLipColor = Color(0xFF074732),
                contentColor = Color.White,
                cornerRadius = 14.dp,
                lipDepth = 4.dp,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("spy_return_to_lobby_button")
            )
        } else {
            BeveledGameButton(
                text = "راند بعدی",
                onClick = onNextRound,
                icon = Icons.Filled.Replay,
                topColor = SpyNoirPalette.EmeraldAccent,
                bottomLipColor = Color(0xFF074732),
                contentColor = Color.White,
                cornerRadius = 14.dp,
                lipDepth = 4.dp,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("spy_next_round_button")
            )
        }

        OutlinedButton(
            onClick = onExit,
            border = BorderStroke(1.2.dp, SpyNoirPalette.CrimsonBright.copy(alpha = 0.72f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = SpyNoirPalette.ObsidianDossier,
                contentColor = SpyNoirPalette.CrimsonBright
            ),
            contentPadding = PaddingValues(horizontal = if (compact) 10.dp else 14.dp, vertical = 6.dp),
            modifier = Modifier
                .weight(0.45f)
                .heightIn(min = 48.dp)
                .testTag("spy_results_exit_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "خروج",
                maxLines = 1,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SpyStandingsCard(
    snapshot: LiveSessionUiSnapshot,
    spyState: SpyMatchState,
    outcome: SpyRoundRevealedOutcome?,
    compact: Boolean
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("spy_scoreboard_card"),
        shape = RoundedCornerShape(16.dp),
        color = SpyNoirPalette.ObsidianDossier,
        border = BorderStroke(1.2.dp, SpyNoirPalette.BrassMid.copy(alpha = 0.52f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.EmojiEvents,
                    contentDescription = null,
                    tint = SpyNoirPalette.BrassBright,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "جدول امتیازات مسابقه",
                    style = spyTightTextStyle(
                        MaterialTheme.typography.titleSmall,
                        fontSize = if (compact) 12.5.sp else 14.sp,
                        lineHeight = 17.sp
                    ),
                    fontWeight = FontWeight.Bold,
                    color = SpyNoirPalette.BrassBright
                )
            }

            spyState.standings.forEach { standing ->
                val roundDelta = outcome?.roundScoreDeltas?.get(standing.playerId) ?: 0
                val isYou = standing.playerId == snapshot.localPlayerId
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("spy_standing_row_${standing.playerId.value}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (isYou) Color(0xFF163D33) else SpyNoirPalette.ObsidianPlaque,
                    border = BorderStroke(
                        width = if (isYou) 1.2.dp else 0.8.dp,
                        color = if (isYou) SpyNoirPalette.EmeraldBright.copy(alpha = 0.65f) else SpyNoirPalette.BrassMid.copy(alpha = 0.28f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = if (compact) 7.dp else 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (standing.rank == 1) SpyNoirPalette.BrassMid else SpyNoirPalette.WalnutCard,
                                border = BorderStroke(1.dp, SpyNoirPalette.BrassBright.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = spyBidiIsolate(PersianDigits.format(standing.rank)),
                                    style = spyTightTextStyle(
                                        MaterialTheme.typography.labelMedium,
                                        fontSize = 11.sp,
                                        lineHeight = 13.sp,
                                        tabularNums = true
                                    ),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (standing.rank == 1) SpyNoirPalette.WalnutDeep else SpyNoirPalette.BrassBright,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            val displayName = spyState.participants[standing.playerId]?.displayName
                                ?: standing.playerId.value
                            Text(
                                text = if (isYou) "$displayName (شما)" else displayName,
                                style = spyTightTextStyle(
                                    MaterialTheme.typography.titleSmall,
                                    fontSize = if (compact) 12.sp else 13.5.sp,
                                    lineHeight = 16.sp
                                ),
                                fontWeight = if (isYou) FontWeight.Bold else FontWeight.Medium,
                                color = SpyNoirPalette.IvoryCream,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (roundDelta > 0) {
                                Text(
                                    text = spyBidiIsolate("+${PersianDigits.format(roundDelta)}"),
                                    style = spyTightTextStyle(
                                        MaterialTheme.typography.labelSmall,
                                        fontSize = 11.sp,
                                        lineHeight = 13.sp,
                                        tabularNums = true
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = SpyNoirPalette.EmeraldBright
                                )
                            }
                            Text(
                                text = "${spyBidiIsolate(PersianDigits.format(standing.totalScore))} امتیاز",
                                style = spyTightTextStyle(
                                    MaterialTheme.typography.labelLarge,
                                    fontSize = if (compact) 11.5.sp else 12.5.sp,
                                    lineHeight = 15.sp,
                                    tabularNums = true
                                ),
                                fontWeight = FontWeight.Bold,
                                color = SpyNoirPalette.BrassBright
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpyVoteBreakdownCard(
    spyState: SpyMatchState,
    outcome: SpyRoundRevealedOutcome
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = SpyNoirPalette.ObsidianDossier,
        border = BorderStroke(1.dp, SpyNoirPalette.BrassMid.copy(alpha = 0.38f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "تفکیک آرای راند",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = SpyNoirPalette.BrassBright
            )
            outcome.finalVotesSnapshot.forEach { (voterId, targetId) ->
                val voterName = spyState.participants[voterId]?.displayName ?: voterId.value
                val targetLabel = if (targetId == null) {
                    "رد اتهام"
                } else {
                    spyState.participants[targetId]?.displayName ?: targetId.value
                }
                Text(
                    text = "• $voterName ← $targetLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = SpyNoirPalette.TextMutedWarm
                )
            }
        }
    }
}

@Composable

private fun resolutionReasonLabelFa(reason: SpyRoundResolutionReason): String = when (reason) {
    SpyRoundResolutionReason.CITIZENS_WIN_CAUGHT_SPY_NO_GUESS ->
        "شهروندان با رأی‌گیری موفق شدند جاسوس را شناسایی کنند."
    SpyRoundResolutionReason.CITIZENS_WIN_SPY_WRONG_GUESS ->
        "جاسوس یا مستر وایت کلمه/مکان را اشتباه حدس زد و شهروندان برنده شدند."
    SpyRoundResolutionReason.CITIZENS_WIN_SPY_GUESS_TIMEOUT ->
        "مهلت حدس به پایان رسید و شهروندان برنده شدند."
    SpyRoundResolutionReason.CITIZENS_WIN_SHERIFF_SHOT_ALL_SPIES ->
        "کلانتر با شلیک دقیق، آخرین جاسوس را از بازی حذف کرد!"
    SpyRoundResolutionReason.CITIZENS_WIN_MR_WHITE_ALL_ELIMINATED ->
        "تمامی نفوذی‌ها و مستر وایت از بازی حذف شدند و شهروندان پیروز شدند."
    SpyRoundResolutionReason.SPIES_WIN_SPY_GUESSED_LOCATION ->
        "جاسوس با هوشمندی مکان مخفی را درست حدس زد!"
    SpyRoundResolutionReason.SPIES_WIN_MR_WHITE_GUESSED_WORD ->
        "مستر وایت پس از حذف شدن، کلمه شهروندان را درست حدس زد و پیروز شد!"
    SpyRoundResolutionReason.SPIES_WIN_WRONG_INDICTMENT ->
        "شهروندان به اشتباه یک بازیکن بی‌گناه را متهم کردند و تیم جاسوس پیروز شد."
    SpyRoundResolutionReason.SPIES_WIN_FINAL_VOTE_TIE ->
        "آرای رأی‌گیری نهایی مساوی شد و تیم جاسوس از شناسایی گریخت."
    SpyRoundResolutionReason.SPIES_WIN_NON_SPY_FALSE_CLAIM ->
        "ادعای نامعتبر ثبت شد و امتیاز راند به تیم جاسوس رسید."
    SpyRoundResolutionReason.SPIES_WIN_JOKER_EXECUTED ->
        "جوکر با رأی‌گیری یا تیر کلانتر حذف شد و تیم جاسوس پیروز گردید!"
    SpyRoundResolutionReason.SPIES_WIN_SHERIFF_SHOT_INNOCENT ->
        "تیر کلانتر به یک بازیکن بی‌گناه اصابت کرد و تیم جاسوس برنده شد!"
    SpyRoundResolutionReason.SPIES_WIN_NON_SHERIFF_FALSE_SHOT ->
        "ادعای شلیک نامعتبر ثبت شد و تیم جاسوس پیروز گردید."
    SpyRoundResolutionReason.SPIES_WIN_PARITY_REACHED ->
        "تعداد نفوذی‌ها با شهروندان برابر شد و تیم جاسوس / مستر وایت برنده شد."
    SpyRoundResolutionReason.ROUND_CANCELLED_DEALER_UNAVAILABLE ->
        "دستگاه پخش‌کننده این راند از اتاق خارج شد؛ راند بدون امتیاز لغو گردید."
}

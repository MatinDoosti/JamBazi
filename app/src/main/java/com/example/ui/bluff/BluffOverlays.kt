package com.example.ui.bluff

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.util.PersianDigits
import com.example.game.bluff.BluffMatchState
import com.example.game.bluff.BluffRevealOutcome
import com.example.game.bluff.BluffRulesEngine
import com.example.game.core.PlayerMatchStanding
import com.example.governance.PlayerId
import com.example.ui.carddeck.StandardPlayingCardBack
import com.example.ui.carddeck.StandardPlayingCardFace
import com.example.ui.components.LocalCardBackStyle
import com.example.ui.components.LocalGameAnimationSpeed
import com.example.ui.components.LocalTabletopAnimationsEnabled
import com.example.ui.feedback.LocalJamBaziFeedback
import com.example.ui.motion.BeveledGameButton
import com.example.ui.motion.Card3DFlip
import com.example.ui.motion.GamePacingConfig
import com.example.ui.motion.GameSfxCue
import com.example.ui.motion.GameSfxSynthesizer
import kotlinx.coroutines.delay

/**
 * نمایش دراماتیک رو شدن آخرین دسته هنگام اعلام «بلوف!» با:
 * - مهر قرمز «دروغ!» با ضربه اسپرینگی (Stamp Slam) و لرزش/فلش
 * - چرخش سه‌بعدی پله‌ای (`Card3DFlip`) کارت‌ها
 * - کاملاً سازگار با کاهش حرکت (`LocalTabletopAnimationsEnabled`) و حالت Landscape
 */
@Composable
fun BluffRevealOverlay(
    outcome: BluffRevealOutcome,
    challengerName: String,
    accusedName: String,
    onContinueClick: () -> Unit,
    compactLandscape: Boolean = false,
    modifier: Modifier = Modifier
) {
    val soundEnabled = LocalJamBaziFeedback.current?.soundEnabled != false
    val animationsEnabled = LocalTabletopAnimationsEnabled.current && !GamePacingConfig.instantForTests
    val speed = LocalGameAnimationSpeed.current
    val backStyle = LocalCardBackStyle.current
    val flippedFlags = remember(outcome, animationsEnabled) {
        mutableStateListOf<Boolean>().apply {
            repeat(outcome.revealedCards.size) { add(!animationsEnabled) }
        }
    }
    val stampScale = remember(outcome, animationsEnabled) { Animatable(if (animationsEnabled) 2.35f else 1f) }
    val stampAlpha = remember(outcome, animationsEnabled) { Animatable(if (animationsEnabled) 0f else 1f) }
    val pulseScaleState = if (animationsEnabled) {
        val pulseTransition = rememberInfiniteTransition(label = "bluffRevealPulse")
        pulseTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.05f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = bluffScaledDuration(480, speed),
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bluffCardPulse"
        )
    } else null

    LaunchedEffect(outcome, animationsEnabled) {
        if (!animationsEnabled) return@LaunchedEffect
        val stepDelay = bluffScaledDuration(210, speed).toLong()
        for (idx in outcome.revealedCards.indices) {
            delay(stepDelay)
            if (idx < flippedFlags.size) {
                flippedFlags[idx] = true
                GameSfxSynthesizer.play(GameSfxCue.CARD_FLIP, enabled = soundEnabled)
            }
        }
        // Slam the red "دروغ!" verdict stamp after the wave reveal finishes
        stampAlpha.animateTo(1f, tween(durationMillis = bluffScaledDuration(90, speed)))
        stampScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessHigh
            )
        )
    }

    val bannerBg = if (outcome.wasBluff) {
        Brush.horizontalGradient(listOf(Color(0xFF7F1D1D), Color(0xFFDC2626), Color(0xFF7F1D1D)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF064E3B), Color(0xFF059669), Color(0xFF064E3B)))
    }
    val bannerTitleFa = if (outcome.wasBluff) "دروغ گفت! بلوفش لو رفت!" else "راست گفت! ادعا درست بود!"
    val stampLabelFa = if (outcome.wasBluff) "بلوف لو رفت!" else "راست گفته بود!"
    val cardCountToken = bluffBidiIsolate("${PersianDigits.format(outcome.pickedUpCount)} کارت")
    val bannerSubFa = if (outcome.wasBluff) {
        "$accusedName کل $cardCountToken را برمی‌دارد!"
    } else {
        "$challengerName کل $cardCountToken را برمی‌دارد!"
    }
    val revealCardW = if (compactLandscape) 54.dp else 64.dp
    val revealCardH = if (compactLandscape) 78.dp else 92.dp
    val flipDuration = bluffScaledDuration(500, speed)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xD1040C09))
            .testTag("bluff_reveal_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onContinueClick)
        )
        Surface(
            shape = RoundedCornerShape(if (compactLandscape) 18.dp else 22.dp),
            color = Color(0xF71E0910),
            border = BorderStroke(
                width = 2.dp,
                color = if (outcome.wasBluff) BluffPalette.BluffCrimson else BluffPalette.TruthEmerald
            ),
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .widthIn(min = 260.dp, max = if (compactLandscape) 540.dp else 390.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = if (compactLandscape) 16.dp else 14.dp,
                        vertical = if (compactLandscape) 10.dp else 12.dp
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (compactLandscape) 8.dp else 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(bannerBg)
                            .border(
                                width = 1.dp,
                                color = if (outcome.wasBluff) Color(0xFFFCA5A5) else Color(0xFF6EE7B7),
                                shape = RoundedCornerShape(13.dp)
                            )
                            .padding(
                                vertical = if (compactLandscape) 6.dp else 8.dp,
                                horizontal = 10.dp
                            )
                            .testTag("bluff_reveal_verdict_banner"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (outcome.wasBluff) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_bluff_caught_stamp),
                                    contentDescription = stampLabelFa,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(if (compactLandscape) 26.dp else 30.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = stampLabelFa,
                                    tint = Color.White,
                                    modifier = Modifier.size(if (compactLandscape) 20.dp else 22.dp)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = bannerTitleFa,
                                    style = bluffTightTextStyle(
                                        MaterialTheme.typography.titleMedium,
                                        fontSize = if (compactLandscape) 14.5.sp else 15.5.sp,
                                        lineHeight = if (compactLandscape) 19.sp else 20.sp
                                    ),
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "ادعا: ${bluffBidiIsolate(BluffRulesEngine.formatClaimFa(outcome.revealedCards.size, outcome.claimedRank))} توسط $accusedName",
                                    style = bluffTightTextStyle(
                                        MaterialTheme.typography.labelMedium,
                                        fontSize = if (compactLandscape) 10.sp else 11.sp,
                                        lineHeight = if (compactLandscape) 13.sp else 15.sp
                                    ),
                                    color = Color(0xFFFFF3CC),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(if (compactLandscape) 10.dp else 8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            outcome.revealedCards.forEachIndexed { idx, card ->
                                val isFaceUp = flippedFlags.getOrElse(idx) { false }
                                val isTruth = outcome.isCardTruthful(card)
                                val highlight = if (isTruth) BluffPalette.TruthEmerald else BluffPalette.BluffCrimson
                                Box(
                                    modifier = Modifier
                                        .testTag("bluff_reveal_card_$idx")
                                        .graphicsLayer {
                                            if (isFaceUp && !isTruth && pulseScaleState != null) {
                                                val s = pulseScaleState.value
                                                scaleX = s
                                                scaleY = s
                                            }
                                        }
                                ) {
                                    Card3DFlip(
                                        isFaceUp = isFaceUp,
                                        flipDurationMs = flipDuration,
                                        backContent = {
                                            StandardPlayingCardBack(
                                                cardWidth = revealCardW,
                                                cardHeight = revealCardH,
                                                backStyle = backStyle
                                            )
                                        },
                                        frontContent = {
                                            StandardPlayingCardFace(
                                                card = card,
                                                cardWidth = revealCardW,
                                                cardHeight = revealCardH,
                                                highlightTint = highlight,
                                                specialTagFa = if (isTruth) "✓ راست" else "دروغ!"
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = bannerSubFa,
                        style = bluffTightTextStyle(
                            MaterialTheme.typography.bodyMedium,
                            fontSize = if (compactLandscape) 11.5.sp else 13.sp,
                            lineHeight = if (compactLandscape) 15.sp else 17.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF3F8F5),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    BeveledGameButton(
                        text = "ادامه بازی",
                        onClick = onContinueClick,
                        topColor = if (outcome.wasBluff) Color(0xFFDC2626) else BluffPalette.TruthEmerald,
                        bottomLipColor = if (outcome.wasBluff) BluffPalette.BluffCrimsonDeep else BluffPalette.TruthEmeraldDeep,
                        contentPadding = PaddingValues(
                            horizontal = 16.dp,
                            vertical = if (compactLandscape) 6.dp else 10.dp
                        ),
                        modifier = Modifier
                            .fillMaxWidth(if (compactLandscape) 0.56f else 1f)
                            .testTag("bluff_reveal_continue_btn")
                    )
                }

                // مهر ضربه‌ای قرمز «دروغ!» روی گوشه کارت‌های رو‌شده هنگام لو رفتن بلوف
                if (outcome.wasBluff) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xEB991B1B),
                        border = BorderStroke(2.dp, Color(0xFFFECACA)),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 10.dp, bottom = if (compactLandscape) 20.dp else 36.dp)
                            .testTag("bluff_liar_stamp_slam")
                            .graphicsLayer {
                                val s = stampScale.value
                                scaleX = s
                                scaleY = s
                                alpha = stampAlpha.value
                                rotationZ = -11f
                            }
                    ) {
                        Text(
                            text = "دروغ!",
                            color = Color(0xFFFFF5F5),
                            fontSize = if (compactLandscape) 14.sp else 16.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * پنجره پایان بازی بلوف — با مدال‌های برداری به‌جای ایموجی خام و چیدمان سازگار با Landscape.
 */
@Composable
fun BluffVictoryDialog(
    state: BluffMatchState,
    viewerPlayerId: PlayerId,
    onRematch: (() -> Unit)?,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isWinner = state.winnerPlayerId == viewerPlayerId
    val winnerName = state.winnerPlayerId?.let { state.displayNameOf(it) } ?: "برنده"
    val borderColor = if (isWinner) BluffPalette.BrassBright else BluffPalette.BrassMid
    val standings: List<PlayerMatchStanding> = remember(state) {
        state.standings.ifEmpty {
            state.seatOrder
                .sortedBy { state.handCountOf(it) }
                .mapIndexed { idx, pid ->
                    PlayerMatchStanding(
                        playerId = pid,
                        totalScore = (52 - state.handCountOf(pid)).coerceAtLeast(0),
                        rank = idx + 1
                    )
                }
        }
    }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xF71E0A11),
                border = BorderStroke(2.dp, borderColor),
                modifier = modifier
                    .fillMaxWidth(0.88f)
                    .widthIn(min = 290.dp, max = 520.dp)
                    .testTag("bluff_results_overlay")
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(borderColor.copy(alpha = 0.22f))
                                .border(1.dp, borderColor.copy(alpha = 0.7f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = null,
                                tint = BluffPalette.BrassBright,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = if (isWinner) "پیروزی درخشان!" else "پایان بازی بلوف",
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Black,
                                color = BluffPalette.BrassBright,
                                maxLines = 1
                            )
                            Text(
                                text = "قهرمان میز: $winnerName",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE7F5EE),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                    ) {
                        BluffSummaryChip(
                            label = state.config.variant.titleFa,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        BluffSummaryChip(
                            label = "دور: ${bluffBidiIsolate(PersianDigits.format(state.roundNumber))}"
                        )
                        if (state.burnedCardCount > 0) {
                            BluffSummaryChip(
                                label = "سوخته: ${bluffBidiIsolate(PersianDigits.format(state.burnedCardCount))}"
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 210.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        standings.forEach { st ->
                            val isWinnerRow = st.playerId == state.winnerPlayerId
                            val isLocal = st.playerId == viewerPlayerId
                            val cardsLeft = state.handCountOf(st.playerId)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    isWinnerRow -> Color(0x38F59E0B)
                                    isLocal -> Color(0x2810B981)
                                    else -> Color(0x18FFFFFF)
                                },
                                border = BorderStroke(
                                    width = if (isWinnerRow || isLocal) 1.2.dp else 0.7.dp,
                                    color = when {
                                        isWinnerRow -> BluffPalette.BrassBright
                                        isLocal -> BluffPalette.TruthEmerald.copy(alpha = 0.8f)
                                        else -> Color(0x2AFFFFFF)
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        BluffRankMedalBadge(rank = st.rank)
                                        Text(
                                            text = state.displayNameOf(st.playerId),
                                            fontSize = 12.sp,
                                            fontWeight = if (isWinnerRow || isLocal) FontWeight.Black else FontWeight.SemiBold,
                                            color = if (isWinnerRow) BluffPalette.BrassBright else Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = if (isWinnerRow) {
                                            "قهرمان بلوف!"
                                        } else {
                                            "${bluffBidiIsolate("${PersianDigits.format(cardsLeft)} کارت")} مانده"
                                        },
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isWinnerRow) BluffPalette.BrassBright else Color(0xFFCDE2D8),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onRematch != null) {
                            BeveledGameButton(
                                text = "دست دوباره",
                                icon = Icons.Filled.Refresh,
                                onClick = onRematch,
                                topColor = BluffPalette.TruthEmerald,
                                bottomLipColor = BluffPalette.TruthEmeraldDeep,
                                cornerRadius = 11.dp,
                                lipDepth = 4.dp,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .testTag("bluff_victory_rematch_btn")
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = BluffPalette.SlateCard,
                            border = BorderStroke(1.2.dp, BluffPalette.SlateBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .clickable(onClick = onExit)
                                .testTag("bluff_victory_exit_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "خروج",
                                    color = Color(0xFFE2E8F0),
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BluffRankMedalBadge(rank: Int) {
    when (rank) {
        1 -> Icon(
            imageVector = Icons.Filled.EmojiEvents,
            contentDescription = "نفر اول",
            tint = Color(0xFFFBBF24),
            modifier = Modifier.size(16.dp)
        )
        2 -> Icon(
            imageVector = Icons.Filled.WorkspacePremium,
            contentDescription = "نفر دوم",
            tint = Color(0xFFCBD5E1),
            modifier = Modifier.size(16.dp)
        )
        3 -> Icon(
            imageVector = Icons.Filled.MilitaryTech,
            contentDescription = "نفر سوم",
            tint = Color(0xFFD97706),
            modifier = Modifier.size(16.dp)
        )
        else -> Text(
            text = bluffBidiIsolate("${PersianDigits.format(rank)}."),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFB8CCC3)
        )
    }
}

@Composable
private fun BluffSummaryChip(
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xAA06140F),
        border = BorderStroke(0.8.dp, BluffPalette.BrassMid.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Text(
            text = label,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFFFECC2),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

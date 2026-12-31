package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.PersianDigits
import com.example.session.AwardIconToken
import com.example.session.MatchAwardBadge
import com.example.session.PodiumPlayerEntry
import com.example.session.UnifiedVictoryPodiumPayload
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.motion.GamePacingConfig
import com.example.ui.motion.GameSfxCue
import com.example.ui.motion.GameSfxSynthesizer
import com.example.ui.theme.SaffronGold
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private object PodiumPalette {
    val WalnutTop = Color(0xFF281D14)
    val WalnutBottom = Color(0xFF140E0A)
    val BrassBright = Color(0xFFF3CF7A)
    val BrassMid = Color(0xFFC8963E)
    val BrassDeep = Color(0xFF7B571E)
    val IvoryText = Color(0xFFFFF8E8)
    val WarmMuted = Color(0xFFDCCBB0)

    val GoldTop = Color(0xFFF9D976)
    val GoldBottom = Color(0xFF9E6E14)
    val GoldRim = Color(0xFFFFEAA0)

    val SilverTop = Color(0xFFDFE5EC)
    val SilverBottom = Color(0xFF6B7888)
    val SilverRim = Color(0xFFF1F5F9)

    val BronzeTop = Color(0xFFE0A370)
    val BronzeBottom = Color(0xFF7B4620)
    val BronzeRim = Color(0xFFF3C8A4)
}

/**
 * کارت سکوی قهرمانی یکپارچه سه‌پله‌ای با استاندارد میز فیزیکی ایرانی،
 * مناسب نمایش درون صفحات نتایج و همچنین پنجره جمع‌بندی پایان مسابقه روی همه ۲۴ بازی.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnifiedVictoryPodiumCard(
    payload: UnifiedVictoryPodiumPayload,
    modifier: Modifier = Modifier,
    titleFa: String? = null,
    returnButtonLabelFa: String = "بازگشت به لابی",
    onRematch: (() -> Unit)? = null,
    onReturnToLobby: (() -> Unit)? = null,
    onOpenNextGameVote: (() -> Unit)? = null,
    compact: Boolean = false,
    rematchTestTag: String = "unified_podium_rematch_button",
    returnTestTag: String = "unified_podium_return_button",
    nextGameVoteTestTag: String = "unified_podium_next_game_vote_button"
) {
    val animationsEnabled = LocalTabletopAnimationsEnabled.current && !GamePacingConfig.instantForTests
    val haptics = rememberTabletopHaptics()
    val payloadKey = remember(payload.gameId, payload.entries) {
        "${payload.gameId}|" + payload.entries.joinToString(",") { "${it.playerId.value}:${it.score}" }
    }
    val reveal3 = remember(payloadKey) { Animatable(if (animationsEnabled) 0f else 1f) }
    val reveal2 = remember(payloadKey) { Animatable(if (animationsEnabled) 0f else 1f) }
    val reveal1 = remember(payloadKey) { Animatable(if (animationsEnabled) 0f else 1f) }
    val crownDrop = remember(payloadKey) { Animatable(if (animationsEnabled) 0f else 1f) }
    val sparkleProgress = remember(payloadKey) { Animatable(if (animationsEnabled) 0f else 1f) }

    LaunchedEffect(animationsEnabled, payloadKey) {
        if (!animationsEnabled) {
            reveal3.snapTo(1f)
            reveal2.snapTo(1f)
            reveal1.snapTo(1f)
            crownDrop.snapTo(1f)
            sparkleProgress.snapTo(1f)
            return@LaunchedEffect
        }
        reveal3.snapTo(0f)
        reveal2.snapTo(0f)
        reveal1.snapTo(0f)
        crownDrop.snapTo(0f)
        sparkleProgress.snapTo(0f)

        // Choreographed 3rd -> 2nd -> 1st spring reveal + crown drop + fanfare/stamp SFX
        GameSfxSynthesizer.play(GameSfxCue.VICTORY_FANFARE)
        haptics.celebrationBurst()

        launch {
            reveal3.animateTo(
                1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
            )
        }
        delay(120L)
        launch {
            reveal2.animateTo(
                1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
            )
        }
        delay(140L)
        launch {
            reveal1.animateTo(
                1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            )
        }
        delay(210L)
        launch {
            GameSfxSynthesizer.play(GameSfxCue.AWARD_STAMP)
            crownDrop.animateTo(
                1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium)
            )
        }
        sparkleProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1_450, easing = FastOutSlowInEasing)
        )
    }

    val brassBrush = remember {
        Brush.linearGradient(
            listOf(PodiumPalette.BrassBright, PodiumPalette.BrassMid, PodiumPalette.BrassDeep, PodiumPalette.BrassBright)
        )
    }
    val cardBgBrush = remember {
        Brush.verticalGradient(listOf(PodiumPalette.WalnutTop, PodiumPalette.WalnutBottom))
    }

    val topThree = remember(payload.entries) {
        payload.entries
            .sortedWith(compareBy<PodiumPlayerEntry>({ it.rank }, { -it.score }))
            .take(3)
    }

    val headerText = titleFa ?: when {
        payload.isSharedFirstPlace -> "قهرمان مشترک!"
        topThree.isNotEmpty() -> "قهرمان: ${topThree.first().displayNameFa}"
        else -> "سکوی قهرمانی"
    }

    Surface(
        shape = RoundedCornerShape(if (compact) 18.dp else 22.dp),
        color = Color.Transparent,
        border = BorderStroke(1.6.dp, brassBrush),
        shadowElevation = 10.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("unified_victory_podium_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBgBrush)
        ) {
            // One-shot sparkle/confetti burst behind header (never loops infinitely)
            if (animationsEnabled && sparkleProgress.value < 0.99f) {
                OneShotPodiumSparkles(
                    progress = sparkleProgress.value,
                    modifier = Modifier.matchParentSize()
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (compact) 10.dp else 14.dp,
                        vertical = if (compact) 10.dp else 14.dp
                    )
            ) {
                val narrowWidth = maxWidth < 360.dp
                val stackButtons = maxWidth < 390.dp
                val effectiveCompact = compact || narrowWidth

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (effectiveCompact) 8.dp else 12.dp)
                ) {
                    // Header row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = PodiumPalette.GoldTop,
                            modifier = Modifier.size(if (effectiveCompact) 20.dp else 24.dp)
                        )
                        Text(
                            text = headerText,
                            style = if (effectiveCompact) {
                                MaterialTheme.typography.titleMedium
                            } else {
                                MaterialTheme.typography.titleLarge
                            },
                            fontWeight = FontWeight.Black,
                            color = PodiumPalette.IvoryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }

                    if (payload.isSharedFirstPlace) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = PodiumPalette.GoldTop.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, PodiumPalette.GoldRim.copy(alpha = 0.72f)),
                            modifier = Modifier.testTag("unified_podium_tie_banner")
                        ) {
                            Text(
                                text = "🤝 مساوی در صدر — قهرمانی مشترک",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = PodiumPalette.GoldRim,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }

                    // 3-step / 2-player duel podium (locked LTR so 2nd=Left, 1st=Center, 3rd=Right)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        PodiumStepsRow(
                            topThree = topThree,
                            revealFirst = reveal1.value,
                            revealSecond = reveal2.value,
                            revealThird = reveal3.value,
                            crownDrop = crownDrop.value,
                            compact = effectiveCompact,
                            sharedFirst = payload.isSharedFirstPlace
                        )
                    }

                    // Contextual deterministic Persian awards
                    if (payload.awards.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("unified_podium_awards_row"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            payload.awards.forEach { award ->
                                PodiumAwardChip(award = award, compact = effectiveCompact)
                            }
                        }
                    }

                    // Unified 3-action Bar (>= 48.dp touch targets, stacked cleanly on narrow screens)
                    if (onRematch != null || onOpenNextGameVote != null || onReturnToLobby != null) {
                        if (stackButtons) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (onRematch != null) {
                                    PodiumRematchButton(
                                        onClick = onRematch,
                                        testTag = rematchTestTag,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (onOpenNextGameVote != null) {
                                    PodiumNextGameVoteButton(
                                        onClick = onOpenNextGameVote,
                                        testTag = nextGameVoteTestTag,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (onReturnToLobby != null) {
                                    PodiumReturnButton(
                                        labelFa = returnButtonLabelFa,
                                        onClick = onReturnToLobby,
                                        testTag = returnTestTag,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (onRematch != null) {
                                        PodiumRematchButton(
                                            onClick = onRematch,
                                            testTag = rematchTestTag,
                                            modifier = Modifier.weight(1.3f)
                                        )
                                    }
                                    if (onReturnToLobby != null) {
                                        PodiumReturnButton(
                                            labelFa = returnButtonLabelFa,
                                            onClick = onReturnToLobby,
                                            testTag = returnTestTag,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                if (onOpenNextGameVote != null) {
                                    PodiumNextGameVoteButton(
                                        onClick = onOpenNextGameVote,
                                        testTag = nextGameVoteTestTag,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PodiumStepsRow(
    topThree: List<PodiumPlayerEntry>,
    revealFirst: Float,
    revealSecond: Float,
    revealThird: Float,
    crownDrop: Float,
    compact: Boolean,
    sharedFirst: Boolean
) {
    if (topThree.isEmpty()) return

    val firstHeight = if (compact) 54.dp else 72.dp
    val secondHeight = if (compact) 38.dp else 52.dp
    val thirdHeight = if (compact) 28.dp else 38.dp

    when (topThree.size) {
        1 -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.Bottom
            ) {
                PodiumPillarColumn(
                    entry = topThree[0],
                    visualSlotRank = 1,
                    pillarHeight = firstHeight,
                    reveal = revealFirst,
                    crownDrop = crownDrop,
                    compact = compact,
                    isGoldHighlight = true,
                    modifier = Modifier.widthIn(min = 120.dp, max = 160.dp)
                )
            }
        }

        2 -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 16.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.Bottom
            ) {
                PodiumPillarColumn(
                    entry = topThree[1],
                    visualSlotRank = if (topThree[1].rank == 1) 1 else 2,
                    pillarHeight = if (sharedFirst) firstHeight else secondHeight,
                    reveal = revealSecond,
                    crownDrop = crownDrop,
                    compact = compact,
                    isGoldHighlight = topThree[1].rank == 1,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 152.dp)
                )
                PodiumPillarColumn(
                    entry = topThree[0],
                    visualSlotRank = 1,
                    pillarHeight = firstHeight,
                    reveal = revealFirst,
                    crownDrop = crownDrop,
                    compact = compact,
                    isGoldHighlight = true,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 152.dp)
                )
            }
        }

        else -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.Bottom
            ) {
                // Left: 2nd place
                PodiumPillarColumn(
                    entry = topThree[1],
                    visualSlotRank = if (topThree[1].rank == 1) 1 else 2,
                    pillarHeight = if (topThree[1].rank == 1) firstHeight else secondHeight,
                    reveal = revealSecond,
                    crownDrop = crownDrop,
                    compact = compact,
                    isGoldHighlight = topThree[1].rank == 1,
                    modifier = Modifier.weight(1f)
                )
                // Center: 1st place (taller gold pillar)
                PodiumPillarColumn(
                    entry = topThree[0],
                    visualSlotRank = 1,
                    pillarHeight = firstHeight,
                    reveal = revealFirst,
                    crownDrop = crownDrop,
                    compact = compact,
                    isGoldHighlight = true,
                    modifier = Modifier.weight(1.12f)
                )
                // Right: 3rd place
                PodiumPillarColumn(
                    entry = topThree[2],
                    visualSlotRank = when (topThree[2].rank) {
                        1 -> 1
                        2 -> 2
                        else -> 3
                    },
                    pillarHeight = when (topThree[2].rank) {
                        1 -> firstHeight
                        2 -> secondHeight
                        else -> thirdHeight
                    },
                    reveal = revealThird,
                    crownDrop = crownDrop,
                    compact = compact,
                    isGoldHighlight = topThree[2].rank == 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PodiumPillarColumn(
    entry: PodiumPlayerEntry,
    visualSlotRank: Int,
    pillarHeight: Dp,
    reveal: Float,
    crownDrop: Float,
    compact: Boolean,
    isGoldHighlight: Boolean,
    modifier: Modifier = Modifier
) {
    val topColor = when (visualSlotRank) {
        1 -> PodiumPalette.GoldTop
        2 -> PodiumPalette.SilverTop
        else -> PodiumPalette.BronzeTop
    }
    val bottomColor = when (visualSlotRank) {
        1 -> PodiumPalette.GoldBottom
        2 -> PodiumPalette.SilverBottom
        else -> PodiumPalette.BronzeBottom
    }
    val rimColor = when (visualSlotRank) {
        1 -> PodiumPalette.GoldRim
        2 -> PodiumPalette.SilverRim
        else -> PodiumPalette.BronzeRim
    }
    val animatedHeight = (pillarHeight * reveal.coerceIn(0.2f, 1f))
    val avatarSize = when {
        compact && isGoldHighlight -> 38.dp
        compact -> 32.dp
        isGoldHighlight -> 48.dp
        else -> 40.dp
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = modifier
                .graphicsLayer { alpha = (0.35f + 0.65f * reveal).coerceIn(0f, 1f) }
                .testTag("podium_slot_${entry.playerId.value}"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp)
        ) {
            // Shimmering crown drop for rank #1
            if (isGoldHighlight) {
                Icon(
                    imageVector = Icons.Filled.WorkspacePremium,
                    contentDescription = "نفر اول",
                    tint = PodiumPalette.GoldTop,
                    modifier = Modifier
                        .size(if (compact) 18.dp else 22.dp)
                        .graphicsLayer {
                            translationY = -(1f - crownDrop) * 20.dp.toPx()
                            scaleX = 0.6f + 0.4f * crownDrop
                            scaleY = 0.6f + 0.4f * crownDrop
                            alpha = crownDrop.coerceIn(0f, 1f)
                        }
                )
            } else {
                Spacer(modifier = Modifier.height(if (compact) 12.dp else 16.dp))
            }

            Box(contentAlignment = Alignment.BottomEnd) {
                PlayerAvatarBadge(
                    avatarToken = entry.avatarToken,
                    displayName = entry.displayNameFa,
                    fallbackSeed = entry.playerId.value,
                    size = avatarSize,
                    isTurn = isGoldHighlight
                )
                if (entry.isBot) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1B2735))
                            .border(1.dp, PodiumPalette.BrassBright, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SmartToy,
                            contentDescription = "ربات",
                            tint = PodiumPalette.BrassBright,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }

            Text(
                text = entry.displayNameFa,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = if (compact) 11.sp else 12.5.sp
                ),
                fontWeight = if (isGoldHighlight) FontWeight.ExtraBold else FontWeight.Bold,
                color = PodiumPalette.IvoryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            Text(
                text = entry.scoreLabelFa,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (compact) 10.sp else 11.sp,
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.SemiBold,
                color = if (isGoldHighlight) PodiumPalette.GoldRim else PodiumPalette.WarmMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            // Metallic podium pillar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(animatedHeight)
                    .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                    .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
                    .border(
                        width = 1.2.dp,
                        color = rimColor.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = PersianDigits.format(entry.rank),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = if (compact) 18.sp else 24.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF1F160C)
                )
            }
        }
    }
}

@Composable
private fun PodiumAwardChip(
    award: MatchAwardBadge,
    compact: Boolean
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(0xFF2B2016),
        border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.65f)),
        modifier = Modifier.testTag("podium_award_${award.id}")
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 3.dp else 5.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val tokenIcon = award.iconToken?.let { token ->
                when (token) {
                    AwardIconToken.TROPHY -> Icons.Filled.EmojiEvents
                    AwardIconToken.CROWN -> Icons.Filled.WorkspacePremium
                    AwardIconToken.BOLT -> Icons.Filled.Bolt
                    AwardIconToken.SHIELD -> Icons.Filled.Shield
                    AwardIconToken.STAR -> Icons.Filled.Star
                    AwardIconToken.HANDSHAKE -> Icons.Filled.Handshake
                    AwardIconToken.TARGET -> Icons.Filled.TrackChanges
                    AwardIconToken.FLAME -> Icons.Filled.LocalFireDepartment
                    AwardIconToken.BRAIN -> Icons.Filled.Psychology
                    AwardIconToken.DICE -> Icons.Filled.Casino
                    AwardIconToken.MEDAL -> Icons.Filled.MilitaryTech
                }
            }
            if (tokenIcon != null) {
                Icon(
                    imageVector = tokenIcon,
                    contentDescription = null,
                    tint = PodiumPalette.GoldTop,
                    modifier = Modifier.size(if (compact) 13.dp else 15.dp)
                )
            } else {
                Text(text = award.iconEmoji, fontSize = if (compact) 12.sp else 14.sp)
            }
            Text(
                text = "${award.titleFa}: ${award.recipientNameFa}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (compact) 10.5.sp else 11.5.sp
                ),
                fontWeight = FontWeight.Bold,
                color = PodiumPalette.GoldRim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PodiumRematchButton(
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = PodiumPalette.BrassMid,
            contentColor = Color(0xFF1A1208)
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.Filled.Replay,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "بازی مجدد با همین تنظیمات",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PodiumReturnButton(
    labelFa: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.2.dp, PodiumPalette.BrassBright.copy(alpha = 0.72f)),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = PodiumPalette.IvoryText
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = labelFa,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PodiumNextGameVoteButton(
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    FilledTonalButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = Color(0xFF342619),
            contentColor = PodiumPalette.GoldRim
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.Filled.HowToVote,
            contentDescription = null,
            tint = PodiumPalette.GoldTop,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "رأی بازی بعدی",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OneShotPodiumSparkles(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val palette = remember {
        listOf(
            Color(0xFFF9D976),
            Color(0xFF34D399),
            Color(0xFF60A5FA),
            Color(0xFFF472B6),
            Color(0xFFFB923C)
        )
    }
    Canvas(modifier = modifier) {
        val alpha = (1f - progress).coerceIn(0f, 1f)
        val cx = size.width / 2f
        val cy = size.height * 0.22f
        val maxR = size.minDimension * 0.62f
        val count = 18
        for (i in 0 until count) {
            val angle = (2.0 * Math.PI * i) / count
            val dist = maxR * (0.14f + 0.86f * progress) * (0.72f + (i % 3) * 0.14f)
            val px = cx + (cos(angle) * dist).toFloat()
            val py = cy + (sin(angle) * dist * 0.65f).toFloat()
            drawCircle(
                color = palette[i % palette.size].copy(alpha = alpha * 0.78f),
                radius = (3.dp.toPx() * (1f - progress * 0.45f)).coerceAtLeast(1.5f),
                center = Offset(px, py)
            )
        }
    }
}

package com.example.ui.session

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.core.util.PersianDigits
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.ui.components.LocalTabletopAnimationsEnabled
import com.example.ui.components.PlayerAvatarBadge
import com.example.ui.components.shellAccentColor
import com.example.ui.components.shellBrassBorderBrush
import com.example.ui.components.shellBrassBorderColor
import com.example.ui.components.shellOverlayColor
import com.example.ui.components.shellPrimaryTextColor
import com.example.ui.components.shellSecondaryTextColor
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.theme.SaffronGold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private object OvalTableColors {
    val WalnutOuter = Color(0xFF3E2618)
    val WalnutRim = Color(0xFF6B442A)
    val FeltCenter = Color(0xFF1E543B)
    val FeltEdge = Color(0xFF0E2B1E)
    val ReadyEmerald = Color(0xFF22C55E)
    val WarnAmber = Color(0xFFF59E0B)
    val ErrorRed = Color(0xFFEF4444)
}

/**
 * جایگاه یک صندلی در حلقه بیضی میز لابی (تا ۱۲ صندلی روی محیط بیضی).
 */
sealed interface OvalSeatItem {
    data class Filled(val seat: LobbySeatSlot.Occupied) : OvalSeatItem
    data class Empty(val seatNumber: Int) : OvalSeatItem
}

/**
 * محاسبه زاویه و مختصات نسبی `(-1..+1, -1..+1)` برای توزیع متقارن تا ۱۲ صندلی دور میز بیضی.
 */
fun computeOvalSeatNormalizedPositions(seatCount: Int): List<Pair<Float, Float>> {
    val clamped = seatCount.coerceIn(1, 12)
    return List(clamped) { index ->
        // Start at bottom-center (90 deg = PI/2) and step clockwise around the table
        val angleRad = (PI / 2.0) + (2.0 * PI * index / clamped)
        val nx = cos(angleRad).toFloat()
        val ny = sin(angleRad).toFloat()
        nx to ny
    }
}

/**
 * میز بیضی زنده و گردویی-نمدی لابی با توزیع شعاعی تا ۱۲ صندلی:
 * - رسم بوم میز با `Modifier.drawWithCache` (صفر تخصیص حافظه در هر فریم)
 * - هاله سبز آماده بودن و نشان تیک با انیمیشن فنری
 * - تاج برنجی میزبان، نشان ربات، و نقطه کیفیت اتصال (سبز/کهربایی/قرمز)
 * - لمس صندلی خالی: منوی سریع «افزودن ربات» و «کد دعوت / QR»
 * - لمس صندلی پر: منوی تعاملی «آماده شو!»، «انتقال میزبانی»، «اخراج» یا «حذف ربات»
 */
@Composable
fun LobbyOvalTableSeatRing(
    occupiedSeats: List<LobbySeatSlot.Occupied>,
    maxPlayers: Int,
    gameTitleFa: String,
    readyCount: Int,
    canAddBot: Boolean,
    onInviteQrClick: () -> Unit,
    onAddBotClick: (() -> Unit)?,
    onRemoveBot: (PlayerId) -> Unit,
    onKickPlayer: (PlayerId) -> Unit,
    onTransferHost: (PlayerId) -> Unit,
    modifier: Modifier = Modifier,
    onNudgePlayer: ((PlayerId) -> Unit)? = null,
    isCompactLandscape: Boolean = false
) {
    val clampedMax = maxPlayers.coerceIn(maxOf(2, occupiedSeats.size), 12)
    val seatItems = remember(occupiedSeats, clampedMax) {
        buildList<OvalSeatItem>(clampedMax) {
            occupiedSeats.take(clampedMax).forEach { add(OvalSeatItem.Filled(it)) }
            val emptyCount = (clampedMax - occupiedSeats.size).coerceAtLeast(0)
            for (i in 1..emptyCount) {
                add(OvalSeatItem.Empty(occupiedSeats.size + i))
            }
        }
    }

    val positions = remember(seatItems.size) {
        computeOvalSeatNormalizedPositions(seatItems.size)
    }

    val allReady = occupiedSeats.isNotEmpty() && readyCount >= occupiedSeats.size && occupiedSeats.size >= 2
    val haptics = rememberTabletopHaptics()
    val density = LocalDensity.current
    val tableHeight: Dp = if (isCompactLandscape) 196.dp else 258.dp
    val medallionSize: Dp = when {
        isCompactLandscape || seatItems.size >= 9 -> 42.dp
        seatItems.size >= 7 -> 46.dp
        else -> 52.dp
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF1A120C),
        border = BorderStroke(1.2.dp, shellBrassBorderBrush(0.75f)),
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("lobby_oval_table_seat_ring")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(tableHeight)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            val wPx = with(density) { maxWidth.toPx() }
            val hPx = with(density) { maxHeight.toPx() }
            val halfMedallionPx = with(density) { (medallionSize / 2).toPx() }

            // Cached walnut rim & emerald felt oval table art
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val padX = size.width * 0.14f
                        val padY = size.height * 0.18f
                        val outerTopLeft = Offset(padX - 10.dp.toPx(), padY - 10.dp.toPx())
                        val outerSize = Size(
                            (size.width - (padX - 10.dp.toPx()) * 2f).coerceAtLeast(1f),
                            (size.height - (padY - 10.dp.toPx()) * 2f).coerceAtLeast(1f)
                        )
                        val innerTopLeft = Offset(padX, padY)
                        val innerSize = Size(
                            (size.width - padX * 2f).coerceAtLeast(1f),
                            (size.height - padY * 2f).coerceAtLeast(1f)
                        )
                        val outerRadius = CornerRadius(outerSize.height / 2f, outerSize.height / 2f)
                        val innerRadius = CornerRadius(innerSize.height / 2f, innerSize.height / 2f)

                        val walnutBrush = Brush.verticalGradient(
                            colors = listOf(OvalTableColors.WalnutRim, OvalTableColors.WalnutOuter),
                            startY = outerTopLeft.y,
                            endY = outerTopLeft.y + outerSize.height
                        )
                        val feltBrush = Brush.radialGradient(
                            colors = listOf(OvalTableColors.FeltCenter, OvalTableColors.FeltEdge),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = (maxOf(innerSize.width, innerSize.height) * 0.62f).coerceAtLeast(1f)
                        )
                        val ringStroke = Stroke(
                            width = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                        val rimStrokeWidth = 2.dp.toPx()

                        onDrawBehind {
                            // Walnut table frame
                            drawRoundRect(
                                brush = walnutBrush,
                                topLeft = outerTopLeft,
                                size = outerSize,
                                cornerRadius = outerRadius
                            )
                            // Brass outer inlay
                            drawRoundRect(
                                color = SaffronGold.copy(alpha = 0.55f),
                                topLeft = outerTopLeft,
                                size = outerSize,
                                cornerRadius = outerRadius,
                                style = Stroke(width = rimStrokeWidth)
                            )
                            // Emerald felt surface
                            drawRoundRect(
                                brush = feltBrush,
                                topLeft = innerTopLeft,
                                size = innerSize,
                                cornerRadius = innerRadius
                            )
                            // Inner decorative brass stitch guide
                            val inset = 8.dp.toPx()
                            drawRoundRect(
                                color = SaffronGold.copy(alpha = if (allReady) 0.72f else 0.28f),
                                topLeft = Offset(innerTopLeft.x + inset, innerTopLeft.y + inset),
                                size = Size(
                                    (innerSize.width - inset * 2f).coerceAtLeast(1f),
                                    (innerSize.height - inset * 2f).coerceAtLeast(1f)
                                ),
                                cornerRadius = CornerRadius(
                                    ((innerSize.height - inset * 2f) / 2f).coerceAtLeast(1f),
                                    ((innerSize.height - inset * 2f) / 2f).coerceAtLeast(1f)
                                ),
                                style = ringStroke
                            )
                        }
                    }
            )

            // Center tabletop title & ready counter
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .padding(horizontal = 48.dp)
                    .zIndex(2f)
            ) {
                Text(
                    text = gameTitleFa,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFFFFF3CC),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (allReady) {
                        OvalTableColors.ReadyEmerald.copy(alpha = 0.24f)
                    } else {
                        Color(0x66000000)
                    },
                    border = BorderStroke(
                        width = 0.9.dp,
                        color = if (allReady) OvalTableColors.ReadyEmerald else SaffronGold.copy(alpha = 0.45f)
                    )
                ) {
                    Text(
                        text = if (allReady) {
                            "همه آماده‌اند!"
                        } else {
                            "${PersianDigits.format(readyCount)}/${PersianDigits.format(occupiedSeats.size)} آماده"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Bold,
                        color = if (allReady) Color(0xFFBBF7D0) else Color(0xFFF6E2A5),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                    )
                }
            }

            // Radial seats around the oval perimeter
            val radiusX = ((wPx / 2f) - halfMedallionPx - with(density) { 4.dp.toPx() }).coerceAtLeast(1f)
            val radiusY = ((hPx / 2f) - halfMedallionPx - with(density) { 10.dp.toPx() }).coerceAtLeast(1f)

            seatItems.forEachIndexed { index, item ->
                val (nx, ny) = positions[index]
                val offsetX = (nx * radiusX).roundToInt()
                val offsetY = (ny * radiusY).roundToInt()
                Box(
                    modifier = Modifier
                        .offset { IntOffset(offsetX, offsetY) }
                        .zIndex(5f)
                ) {
                    when (item) {
                        is OvalSeatItem.Filled -> OvalFilledSeatMedallion(
                            seat = item.seat,
                            medallionSize = medallionSize,
                            onNudge = onNudgePlayer?.let { cb ->
                                {
                                    haptics.lightTap()
                                    cb(item.seat.participant.playerId)
                                }
                            },
                            onTransferHost = {
                                haptics.lightTap()
                                onTransferHost(item.seat.participant.playerId)
                            },
                            onKick = {
                                haptics.wrongThud()
                                onKickPlayer(item.seat.participant.playerId)
                            },
                            onRemoveBot = {
                                haptics.lightTap()
                                onRemoveBot(item.seat.participant.playerId)
                            }
                        )

                        is OvalSeatItem.Empty -> OvalEmptySeatMedallion(
                            seatNumber = item.seatNumber,
                            medallionSize = medallionSize,
                            canAddBot = canAddBot && onAddBotClick != null,
                            onInviteQr = {
                                haptics.lightTap()
                                onInviteQrClick()
                            },
                            onAddBot = {
                                haptics.lightTap()
                                onAddBotClick?.invoke()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OvalFilledSeatMedallion(
    seat: LobbySeatSlot.Occupied,
    medallionSize: Dp,
    onNudge: (() -> Unit)?,
    onTransferHost: () -> Unit,
    onKick: () -> Unit,
    onRemoveBot: () -> Unit
) {
    val participant = seat.participant
    val animationsEnabled = LocalTabletopAnimationsEnabled.current
    var menuExpanded by remember(participant.playerId) { mutableStateOf(false) }

    val readyHaloColor by animateColorAsState(
        targetValue = when {
            participant.isReady -> OvalTableColors.ReadyEmerald
            seat.isHumanHost -> SaffronGold
            seat.isYou -> Color(0xFF60A5FA)
            else -> Color(0x66FFFFFF)
        },
        animationSpec = tween(220),
        label = "seatReadyHalo"
    )
    val popScale by animateFloatAsState(
        targetValue = if (participant.isReady) 1.07f else 1.0f,
        animationSpec = if (animationsEnabled) {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        } else {
            tween(0)
        },
        label = "seatReadyScale"
    )
    val connDotColor = when (participant.status) {
        ParticipantStatus.ACTIVE -> OvalTableColors.ReadyEmerald
        ParticipantStatus.DISCONNECTED -> OvalTableColors.WarnAmber
        ParticipantStatus.LEFT, ParticipantStatus.KICKED -> OvalTableColors.ErrorRed
    }

    val hasMenuActions = seat.canManagePlayer || seat.canRemoveBot || (!seat.isYou && onNudge != null)

    Box(contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clickable(enabled = hasMenuActions) { menuExpanded = true }
                .testTag("oval_seat_filled_${participant.playerId.value}")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(medallionSize)
                    .graphicsLayer {
                        scaleX = popScale
                        scaleY = popScale
                    }
                    .clip(CircleShape)
                    .border(width = if (participant.isReady || seat.isHumanHost) 2.2.dp else 1.2.dp, color = readyHaloColor, shape = CircleShape)
            ) {
                PlayerAvatarBadge(
                    avatarToken = seat.avatarToken,
                    displayName = participant.displayName,
                    fallbackSeed = participant.playerId.value,
                    size = medallionSize - 4.dp,
                    isTurn = participant.isReady || seat.isHumanHost
                )

                // Connection dot (top-start)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(3.dp)
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(connDotColor)
                        .border(1.dp, Color(0xFF14100C), CircleShape)
                )

                // Host crown or Bot badge (top-end)
                if (seat.isHumanHost) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF2B1C0E))
                            .border(1.dp, SaffronGold, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "میزبان",
                            tint = SaffronGold,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                } else if (seat.isBot) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E293B))
                            .border(1.dp, Color(0xFF93C5FD), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SmartToy,
                            contentDescription = "ربات",
                            tint = Color(0xFFBFDBFE),
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }

                // Ready checkmark pop (bottom-end)
                androidx.compose.animation.AnimatedVisibility(
                    visible = participant.isReady,
                    enter = fadeIn(tween(150)) + scaleIn(tween(180), initialScale = 0.5f),
                    exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.6f),
                    modifier = Modifier.align(Alignment.BottomEnd)
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(OvalTableColors.ReadyEmerald)
                            .border(1.dp, Color(0xFF052E16), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "آماده",
                            tint = Color(0xFF052E16),
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xCC120C08),
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Text(
                    text = participant.displayName.replace("(ربات)", "").trim().take(8),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    fontWeight = if (seat.isYou) FontWeight.ExtraBold else FontWeight.SemiBold,
                    color = if (seat.isYou) SaffronGold else Color(0xFFFFF8E8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = shellOverlayColor()
        ) {
            if (!seat.isYou && onNudge != null && !participant.isReady) {
                DropdownMenuItem(
                    text = { Text("ارسال یادآوری «آماده شو!»", color = shellPrimaryTextColor()) },
                    leadingIcon = {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = shellAccentColor())
                    },
                    onClick = {
                        menuExpanded = false
                        onNudge()
                    }
                )
            }
            if (seat.canRemoveBot) {
                DropdownMenuItem(
                    text = { Text("حذف ربات", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = {
                        Icon(Icons.Filled.PersonRemove, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    },
                    onClick = {
                        menuExpanded = false
                        onRemoveBot()
                    }
                )
            }
            if (seat.canManagePlayer) {
                DropdownMenuItem(
                    text = { Text("انتقال میزبانی", color = shellPrimaryTextColor()) },
                    leadingIcon = {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = shellAccentColor())
                    },
                    onClick = {
                        menuExpanded = false
                        onTransferHost()
                    }
                )
                DropdownMenuItem(
                    text = { Text("اخراج از اتاق", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = {
                        Icon(Icons.Filled.PersonRemove, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    },
                    onClick = {
                        menuExpanded = false
                        onKick()
                    }
                )
            }
        }
    }
}

@Composable
private fun OvalEmptySeatMedallion(
    seatNumber: Int,
    medallionSize: Dp,
    canAddBot: Boolean,
    onInviteQr: () -> Unit,
    onAddBot: () -> Unit
) {
    var menuExpanded by remember(seatNumber) { mutableStateOf(false) }

    Box(contentAlignment = Alignment.Center) {
        Surface(
            onClick = {
                if (canAddBot) {
                    menuExpanded = true
                } else {
                    onInviteQr()
                }
            },
            shape = CircleShape,
            color = Color(0x661C140E),
            border = BorderStroke(1.2.dp, shellBrassBorderColor(0.55f)),
            modifier = Modifier
                .size(medallionSize - 6.dp)
                .testTag("oval_seat_empty_$seatNumber")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "صندلی خالی — افزودن بازیکن یا ربات",
                    tint = shellAccentColor().copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = shellOverlayColor()
        ) {
            if (canAddBot) {
                DropdownMenuItem(
                    text = { Text("افزودن ربات", color = shellPrimaryTextColor()) },
                    leadingIcon = {
                        Icon(Icons.Filled.SmartToy, contentDescription = null, tint = shellAccentColor())
                    },
                    onClick = {
                        menuExpanded = false
                        onAddBot()
                    }
                )
            }
            DropdownMenuItem(
                text = { Text("کد دعوت / QR", color = shellPrimaryTextColor()) },
                leadingIcon = {
                    Icon(Icons.Filled.QrCode2, contentDescription = null, tint = shellSecondaryTextColor())
                },
                onClick = {
                    menuExpanded = false
                    onInviteQr()
                }
            )
        }
    }
}

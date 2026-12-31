package com.example.ui.dastehjoor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.core.util.PersianDigits
import com.example.ui.feedback.LocalJamBaziFeedback
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.motion.GameSfxCue
import com.example.ui.motion.GameSfxSynthesizer
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * صفحه اسلپ شعاعی چندلمسی (`MultiTouchRadialSlapPad`) ویژه حالت یک‌گوشی (Pass-and-Play).
 * - با استفاده از `awaitEachGesture` همه انگشتان هم‌زمان (`event.changes` بر اساس `pointerId`) را بدون دزدیدن لمس می‌خواند.
 * - ظاهر شدن این صفحه **کاملاً بی‌صدا و بدون ویبره** است؛ صدا و لرزش فقط لحظه ضربه هر بازیکن روی سهم خودش اجرا می‌شود.
 */
@Composable
fun MultiTouchRadialSlapPad(
    raceEpoch: Int,
    playerNames: List<String>,
    initiatorIndex: Int,
    slappedOrder: List<Int>,
    onPlayerSlap: (playerIndex: Int, uptimeMs: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val sfxEnabled = LocalJamBaziFeedback.current?.soundEnabled ?: true
    val haptics = rememberTabletopHaptics()
    val currentSlapped by rememberUpdatedState(slappedOrder)
    val currentOnSlap by rememberUpdatedState(onPlayerSlap)
    val activeDownPointers = remember(raceEpoch) { mutableStateMapOf<Long, Int>() }
    val count = playerNames.size.coerceIn(3, 8)
    val wedgeColors = remember {
        listOf(
            Color(0xFF0F766E),
            Color(0xFF1D4ED8),
            Color(0xFFB45309),
            Color(0xFF9333EA),
            Color(0xFFBE123C),
            Color(0xFF15803D),
            Color(0xFF0369A1),
            Color(0xFF6D28D9)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("dj_multitouch_slap_pad")
            .pointerInput(raceEpoch, count) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        for (change in event.changes) {
                            if (change.changedToDown()) {
                                val wedgeIdx = hitTestWedgeIndex(
                                    x = change.position.x,
                                    y = change.position.y,
                                    width = size.width.toFloat(),
                                    height = size.height.toFloat(),
                                    playerCount = count
                                )
                                activeDownPointers[change.id.value] = wedgeIdx
                                if (wedgeIdx != initiatorIndex && wedgeIdx !in currentSlapped) {
                                    // صدا و ویبره فقط در پاسخ به ضربه واقعی بازیکن
                                    GameSfxSynthesizer.play(GameSfxCue.SLAP_THUD, enabled = sfxEnabled)
                                    haptics.slapImpact()
                                    currentOnSlap(wedgeIdx, change.uptimeMillis)
                                }
                                change.consume()
                            } else if (change.changedToUpIgnoreConsumed()) {
                                activeDownPointers.remove(change.id.value)
                            }
                        }
                    }
                }
            }
            .drawWithCache {
                val w = size.width
                val h = size.height
                val minSide = minOf(w, h)
                val arcRectSize = Size(minSide * 0.94f, minSide * 0.94f)
                val arcTopLeft = Offset((w - arcRectSize.width) / 2f, (h - arcRectSize.height) / 2f)
                val sweep = 360f / count
                val feltBg = Brush.radialGradient(
                    colors = listOf(Color(0xFF166534), Color(0xFF0B3B2B), Color(0xFF051C14)),
                    center = Offset(w / 2f, h / 2f),
                    radius = minSide * 0.65f
                )
                onDrawBehind {
                    drawRect(feltBg)
                    for (i in 0 until count) {
                        val startAngle = -90f + i * sweep
                        val isInitiator = i == initiatorIndex
                        val rankIdx = slappedOrder.indexOf(i)
                        val isSlapped = isInitiator || rankIdx >= 0
                        val base = wedgeColors[i % wedgeColors.size]
                        drawArc(
                            color = if (isSlapped) base.copy(alpha = 0.95f) else base.copy(alpha = 0.56f),
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = true,
                            topLeft = arcTopLeft,
                            size = arcRectSize
                        )
                        drawArc(
                            color = if (isSlapped) Color(0xFFFDE68A) else Color.White.copy(alpha = 0.65f),
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = true,
                            topLeft = arcTopLeft,
                            size = arcRectSize,
                            style = Stroke(width = if (isSlapped) 4.dp.toPx() else 2.dp.toPx())
                        )
                    }
                }
            }
    ) {
        // برچسب شعاعی هر بازیکن روی سهم خودش
        RadialLabelsLayout(
            count = count,
            modifier = Modifier.fillMaxSize()
        ) {
            for (i in 0 until count) {
                val rank = when {
                    i == initiatorIndex -> 1
                    i in slappedOrder -> slappedOrder.indexOf(i) + 2
                    else -> null
                }
                val label = if (rank != null) {
                    "${playerNames[i]}\n${PersianDigits.format(rank)}"
                } else {
                    "${playerNames[i]}\nبزن!"
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = if (rank != null) Color(0xFFFDE68A) else Color(0xFFFFFBEB),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("dj_wedge_label_$i")
                )
            }
        }

        // مدال مرکزی «بزن رو دست!»
        Surface(
            shape = CircleShape,
            color = Color(0xFFF59E0B),
            shadowElevation = 10.dp,
            modifier = Modifier
                .size(86.dp)
                .align(Alignment.Center)
        ) {
            Box(contentAlignment = Alignment.Center) {
                DastehJoorHandCrest(
                    tint = Color(0xFF78350F),
                    modifier = Modifier.size(44.dp)
                )
            }
        }
    }
}

@Composable
private fun RadialLabelsLayout(
    count: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val cx = w / 2f
        val cy = h / 2f
        val radius = minOf(w, h) * 0.31f
        val childMaxW = (minOf(w, h) * 0.28f).toInt().coerceAtLeast(48)
        val childConstraints = Constraints(maxWidth = childMaxW, maxHeight = childMaxW)
        val placeables = measurables.map { it.measure(childConstraints) }
        val sweepDeg = 360f / count.coerceAtLeast(1)
        layout(w, h) {
            placeables.forEachIndexed { idx, p ->
                val midAngleRad = Math.toRadians((-90f + idx * sweepDeg + sweepDeg / 2f).toDouble())
                val tx = (cx + cos(midAngleRad) * radius - p.width / 2f).toInt()
                val ty = (cy + sin(midAngleRad) * radius - p.height / 2f).toInt()
                p.placeRelative(tx, ty)
            }
        }
    }
}

/**
 * تابع خالص محاسبه شماره سهم (Wedge) لمس‌شده در صفحه شعاعی چندلمسی.
 * برای تست قطعی چندلمسی در محیط JVM/Robolectric هم به کار می‌رود.
 */
fun hitTestWedgeIndex(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    playerCount: Int
): Int {
    val safeCount = playerCount.coerceIn(1, 12)
    val dx = x - width / 2f
    val dy = y - height / 2f
    // زاویه ساعت‌گرد از ساعت ۱۲ (بالای دایره)
    var deg = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI) + 90.0
    if (deg < 0.0) deg += 360.0
    val sweep = 360.0 / safeCount
    return (deg / sweep).toInt().coerceIn(0, safeCount - 1)
}

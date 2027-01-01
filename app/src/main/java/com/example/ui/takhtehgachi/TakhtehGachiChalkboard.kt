package com.example.ui.takhtehgachi

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixOff
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.takhtehgachi.ChalkPoint
import com.example.game.takhtehgachi.ChalkStroke
import com.example.game.takhtehgachi.TakhtehGachiBoardTheme
import com.example.game.takhtehgachi.TakhtehGachiStrokeCodec
import com.example.ui.feedback.LocalJamBaziFeedback
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.motion.GameSfxCue
import com.example.ui.motion.GameSfxSynthesizer
import kotlin.math.abs

/**
 * پالت ۷ رنگ گچ پاستلی کلاسیک (سفید + ۶ رنگ پاستلی) طبق بلوپرینت تخته گچی.
 */
object TakhtehGachiPalette {
    val ChalkColors: List<Color> = listOf(
        Color(0xFFF5F7F2), // White
        Color(0xFFFFE680), // Butter Yellow
        Color(0xFF7DD3FC), // Sky Blue
        Color(0xFFFDA4AF), // Coral Pink
        Color(0xFF86EFAC), // Mint Green
        Color(0xFFFDBA74), // Peach Orange
        Color(0xFFD8B4FE)  // Soft Lavender
    )

    val StrokeWidthsDp: List<Float> = listOf(3f, 7f, 13f)
    val StrokeLabelsFa: List<String> = listOf("نازک", "متوسط", "ضخیم")

    fun slateColor(theme: TakhtehGachiBoardTheme): Color =
        if (theme == TakhtehGachiBoardTheme.GREEN) Color(0xFF1F3D2B) else Color(0xFF1B1E22)

    fun slateOuterColor(theme: TakhtehGachiBoardTheme): Color =
        if (theme == TakhtehGachiBoardTheme.GREEN) Color(0xFF13291C) else Color(0xFF101317)

    fun frameColorStart(theme: TakhtehGachiBoardTheme): Color =
        if (theme == TakhtehGachiBoardTheme.GREEN) Color(0xFF9C6639) else Color(0xFF737D87)

    fun frameColorEnd(theme: TakhtehGachiBoardTheme): Color =
        if (theme == TakhtehGachiBoardTheme.GREEN) Color(0xFF5A3418) else Color(0xFF3E464F)
}

/**
 * بوم تعاملی تخته گچی با بافت گرد گچ کش‌شده (`drawWithCache`)، قاب چوبی/آلومینیومی،
 * سینی گچ‌های رنگی پایین، هموارسازی منحنی Bezier، پاک‌کن، واگردانی و تایید دوضربه‌ای پاک‌کردن.
 */
@Composable
fun TakhtehGachiChalkboard(
    theme: TakhtehGachiBoardTheme,
    committedStrokes: List<ChalkStroke>,
    remoteLiveStroke: ChalkStroke?,
    isDrawingEnabled: Boolean,
    selectedColorIndex: Int,
    selectedWidthIndex: Int,
    isEraserSelected: Boolean,
    onLiveStrokeChunk: (colorIndex: Int, widthIndex: Int, isEraser: Boolean, points: List<ChalkPoint>, isEnd: Boolean) -> Unit,
    onCommitCompletedStroke: (ChalkStroke) -> Unit,
    modifier: Modifier = Modifier
) {
    val sfxEnabled = LocalJamBaziFeedback.current?.soundEnabled ?: true
    val haptics = rememberTabletopHaptics()
    val localActivePoints = remember { mutableStateListOf<ChalkPoint>() }
    var lastLiveBroadcastMs by remember { mutableLongStateOf(0L) }
    var lastDustCenter by remember { mutableStateOf<Offset?>(null) }
    var lastDustStamp by remember { mutableLongStateOf(0L) }
    val slateBase = TakhtehGachiPalette.slateColor(theme)
    val slateOuter = TakhtehGachiPalette.slateOuterColor(theme)
    val frameStart = TakhtehGachiPalette.frameColorStart(theme)
    val frameEnd = TakhtehGachiPalette.frameColorEnd(theme)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(frameStart, frameEnd)))
            .padding(7.dp)
            .testTag("takhteh_gachi_chalkboard")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.5.dp, Color.Black.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .drawWithCache {
                        val radialBg = Brush.radialGradient(
                            colors = listOf(slateBase, slateOuter),
                            center = Offset(size.width * 0.5f, size.height * 0.45f),
                            radius = maxOf(size.width, size.height) * 0.8f
                        )
                        // دانه‌بندی گرد گچ قطعی (یک‌بار در هر resize کش می‌شود)
                        val dustDots = ArrayList<Pair<Offset, Float>>(64)
                        var seed = 0x5A17E3B1L
                        repeat(64) {
                            seed = (seed * 6364136223846793005L + 1442695040888963407L)
                            val rx = ((seed ushr 16) and 0xFFFF).toFloat() / 65535f
                            seed = (seed * 6364136223846793005L + 1442695040888963407L)
                            val ry = ((seed ushr 16) and 0xFFFF).toFloat() / 65535f
                            val radius = 1.2f + ((it % 5) * 0.7f)
                            dustDots += Offset(rx * size.width, ry * size.height) to radius
                        }
                        onDrawBehind {
                            drawRect(brush = radialBg)
                            for ((pt, r) in dustDots) {
                                drawCircle(
                                    color = Color(0x0CF5F7F2),
                                    radius = r,
                                    center = pt
                                )
                            }
                            // لکه محو پاک‌کن برای اصالت تخته گچی
                            drawOval(
                                color = Color(0x09F5F7F2),
                                topLeft = Offset(size.width * 0.12f, size.height * 0.18f),
                                size = Size(size.width * 0.44f, size.height * 0.24f)
                            )
                            drawOval(
                                color = Color(0x07F5F7F2),
                                topLeft = Offset(size.width * 0.48f, size.height * 0.56f),
                                size = Size(size.width * 0.36f, size.height * 0.22f)
                            )

                            // رسم حرکات تعهدشده در Raft
                            for (stroke in committedStrokes) {
                                drawChalkStroke(stroke, slateBase)
                            }
                            // رسم حرکت زنده طرف مقابل روی JBSM
                            if (remoteLiveStroke != null && remoteLiveStroke.points.isNotEmpty()) {
                                drawChalkStroke(remoteLiveStroke, slateBase)
                            }
                            // رسم حرکت زنده انگشت نقاش (۰ms تأخیر)
                            if (localActivePoints.isNotEmpty()) {
                                val preview = ChalkStroke(
                                    strokeSeq = 0,
                                    colorIndex = selectedColorIndex,
                                    widthIndex = selectedWidthIndex,
                                    isEraser = isEraserSelected,
                                    points = localActivePoints.toList()
                                )
                                drawChalkStroke(preview, slateBase)
                            }
                            // گرد گچ محو در لحظه برداشتن انگشت
                            val dust = lastDustCenter
                            if (dust != null && SystemClock.uptimeMillis() - lastDustStamp < 320L) {
                                drawCircle(Color(0x28F5F7F2), radius = 14.dp.toPx(), center = dust)
                                drawCircle(Color(0x18F5F7F2), radius = 24.dp.toPx(), center = dust)
                            }
                        }
                    }
                    .pointerInput(isDrawingEnabled, selectedColorIndex, selectedWidthIndex, isEraserSelected) {
                        if (!isDrawingEnabled) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val w = size.width.coerceAtLeast(1)
                            val h = size.height.coerceAtLeast(1)
                            localActivePoints.clear()
                            val startPt = TakhtehGachiStrokeCodec.clampPoint(
                                down.position.x / w,
                                down.position.y / h
                            )
                            localActivePoints += startPt
                            lastLiveBroadcastMs = SystemClock.uptimeMillis()
                            GameSfxSynthesizer.play(if (isEraserSelected) GameSfxCue.CHALK_ERASE else GameSfxCue.CHALK_SCRATCH, enabled = sfxEnabled)
                            haptics.chalkMicroTick()

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.pressed) {
                                    change.consume()
                                    val pt = TakhtehGachiStrokeCodec.clampPoint(
                                        change.position.x / w,
                                        change.position.y / h
                                    )
                                    val prev = localActivePoints.lastOrNull()
                                    if (prev == null || abs(pt.x - prev.x) + abs(pt.y - prev.y) >= 3) {
                                        localActivePoints += pt
                                        val now = SystemClock.uptimeMillis()
                                        if (now - lastLiveBroadcastMs >= 90L) {
                                            lastLiveBroadcastMs = now
                                            onLiveStrokeChunk(
                                                selectedColorIndex,
                                                selectedWidthIndex,
                                                isEraserSelected,
                                                localActivePoints.takeLast(TakhtehGachiStrokeCodec.MAX_LIVE_DELTA_POINTS),
                                                false
                                            )
                                            GameSfxSynthesizer.play(
                                                if (isEraserSelected) GameSfxCue.CHALK_ERASE else GameSfxCue.CHALK_SCRATCH,
                                                enabled = sfxEnabled
                                            )
                                            haptics.chalkMicroTick()
                                        }
                                    }
                                } else {
                                    change.consume()
                                    lastDustCenter = change.position
                                    lastDustStamp = SystemClock.uptimeMillis()
                                    break
                                }
                            }

                            val simplified = TakhtehGachiStrokeCodec.simplifyRdp(localActivePoints.toList())
                            localActivePoints.clear()
                            onLiveStrokeChunk(selectedColorIndex, selectedWidthIndex, isEraserSelected, emptyList(), true)
                            if (simplified.isNotEmpty()) {
                                onCommitCompletedStroke(
                                    ChalkStroke(
                                        strokeSeq = 0,
                                        colorIndex = selectedColorIndex,
                                        widthIndex = selectedWidthIndex,
                                        isEraser = isEraserSelected,
                                        points = simplified
                                    )
                                )
                            }
                        }
                    }
            )
            // لبه سینی چوبی/آلومینیومی پایین تخته
            Spacer(modifier = Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                frameStart.copy(alpha = 0.95f),
                                frameEnd.copy(alpha = 0.95f)
                            )
                        )
                    )
            )
        }
    }
}

private fun DrawScope.drawChalkStroke(stroke: ChalkStroke, slateColor: Color) {
    val pts = stroke.points
    if (pts.isEmpty()) return
    val baseColor = if (stroke.isEraser) {
        slateColor
    } else {
        TakhtehGachiPalette.ChalkColors.getOrElse(stroke.colorIndex) { TakhtehGachiPalette.ChalkColors.first() }
    }
    val widthDp = TakhtehGachiPalette.StrokeWidthsDp.getOrElse(stroke.widthIndex) { 7f }
    val strokePx = (if (stroke.isEraser) widthDp * 2.4f else widthDp).dp.toPx()

    if (pts.size == 1) {
        val c = Offset(
            pts[0].x / TakhtehGachiStrokeCodec.COORD_MAX.toFloat() * size.width,
            pts[0].y / TakhtehGachiStrokeCodec.COORD_MAX.toFloat() * size.height
        )
        if (!stroke.isEraser) {
            drawCircle(baseColor.copy(alpha = 0.25f), radius = strokePx * 0.72f, center = c)
        }
        drawCircle(baseColor, radius = strokePx * 0.5f, center = c)
        return
    }

    val path = Path()
    val firstX = pts[0].x / TakhtehGachiStrokeCodec.COORD_MAX.toFloat() * size.width
    val firstY = pts[0].y / TakhtehGachiStrokeCodec.COORD_MAX.toFloat() * size.height
    path.moveTo(firstX, firstY)
    for (i in 1 until pts.size) {
        val prevX = pts[i - 1].x / TakhtehGachiStrokeCodec.COORD_MAX.toFloat() * size.width
        val prevY = pts[i - 1].y / TakhtehGachiStrokeCodec.COORD_MAX.toFloat() * size.height
        val curX = pts[i].x / TakhtehGachiStrokeCodec.COORD_MAX.toFloat() * size.width
        val curY = pts[i].y / TakhtehGachiStrokeCodec.COORD_MAX.toFloat() * size.height
        val midX = (prevX + curX) * 0.5f
        val midY = (prevY + curY) * 0.5f
        path.quadraticTo(prevX, prevY, midX, midY)
    }
    val last = pts.last()
    path.lineTo(
        last.x / TakhtehGachiStrokeCodec.COORD_MAX.toFloat() * size.width,
        last.y / TakhtehGachiStrokeCodec.COORD_MAX.toFloat() * size.height
    )

    if (!stroke.isEraser) {
        // لایه‌های گرد گچ و بافت زبر برای حس واقعی تخته گچی (به جای خط پلاستیکی صاف)
        drawPath(
            path = path,
            color = baseColor.copy(alpha = 0.20f),
            style = Stroke(width = strokePx * 1.56f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = path,
            color = baseColor.copy(alpha = 0.34f),
            style = Stroke(
                width = strokePx * 1.18f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                    floatArrayOf(strokePx * 1.4f, strokePx * 0.55f),
                    phase = (stroke.strokeSeq % 7) * 1.5f
                )
            )
        )
        // ذرات گرد گچ روی مسیر خط
        val stride = (pts.size / 18).coerceAtLeast(1)
        var s = stroke.strokeSeq.toLong() * 2654435761L + 17L
        for (i in pts.indices step stride) {
            s = s * 6364136223846793005L + 1442695040888963407L
            val jx = (((s ushr 16) and 0xFF).toFloat() / 255f - 0.5f) * strokePx * 1.35f
            s = s * 6364136223846793005L + 1442695040888963407L
            val jy = (((s ushr 16) and 0xFF).toFloat() / 255f - 0.5f) * strokePx * 1.35f
            val px = pts[i].x / TakhtehGachiStrokeCodec.COORD_MAX.toFloat() * size.width + jx
            val py = pts[i].y / TakhtehGachiStrokeCodec.COORD_MAX.toFloat() * size.height + jy
            drawCircle(
                color = baseColor.copy(alpha = 0.36f),
                radius = (strokePx * 0.16f).coerceAtLeast(1.1f),
                center = Offset(px, py)
            )
        }
    }
    drawPath(
        path = path,
        color = if (stroke.isEraser) baseColor else baseColor.copy(alpha = 0.88f),
        style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    if (!stroke.isEraser) {
        drawPath(
            path = path,
            color = baseColor.copy(alpha = 0.45f),
            style = Stroke(
                width = strokePx * 0.52f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                    floatArrayOf(strokePx * 0.9f, strokePx * 0.7f),
                    phase = 3f
                )
            )
        )
    }
}

/**
 * نوار ابزار گچ و پاک‌کن زیر تخته:
 * ۷ رنگ گچ پاستلی، ۳ ضخامت، پاک‌کن، واگردانی و پاک‌کردن دوضربه‌ای.
 */
@Composable
fun TakhtehGachiToolbar(
    selectedColorIndex: Int,
    selectedWidthIndex: Int,
    isEraserSelected: Boolean,
    canUndo: Boolean,
    onSelectColor: (Int) -> Unit,
    onSelectWidth: (Int) -> Unit,
    onToggleEraser: () -> Unit,
    onUndo: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    var clearConfirmStep by remember { mutableIntStateOf(0) }
    val haptics = rememberTabletopHaptics()
    val sfxEnabled = LocalJamBaziFeedback.current?.soundEnabled ?: true

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xCC1E1A16)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TakhtehGachiPalette.ChalkColors.forEachIndexed { idx, color ->
                        val active = !isEraserSelected && selectedColorIndex == idx
                        Box(
                            modifier = Modifier
                                .size(if (active) 28.dp else 22.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (active) 2.5.dp else 1.dp,
                                    color = if (active) Color(0xFFF59E0B) else Color.Black.copy(alpha = 0.4f),
                                    shape = CircleShape
                                )
                                .clickable {
                                    haptics.lightTap()
                                    clearConfirmStep = 0
                                    onSelectColor(idx)
                                }
                                .testTag("chalk_color_$idx")
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TakhtehGachiPalette.StrokeWidthsDp.forEachIndexed { idx, wDp ->
                        val selected = selectedWidthIndex == idx
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(if (selected) Color(0xFFF59E0B) else Color(0x28FFFFFF))
                                .clickable {
                                    haptics.lightTap()
                                    onSelectWidth(idx)
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("chalk_width_$idx"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size((wDp * 0.9f + 4f).dp.coerceAtMost(13.dp))
                                    .clip(CircleShape)
                                    .background(if (selected) Color(0xFF1E160D) else Color.White)
                            )
                            Text(
                                text = TakhtehGachiPalette.StrokeLabelsFa[idx],
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) Color(0xFF1E160D) else Color.White,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isEraserSelected) Color(0xFFF59E0B) else Color(0x33FFFFFF))
                            .clickable {
                                haptics.lightTap()
                                clearConfirmStep = 0
                                onToggleEraser()
                            }
                            .testTag("chalk_eraser_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixOff,
                            contentDescription = "پاک‌کن",
                            tint = if (isEraserSelected) Color(0xFF1F160D) else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (canUndo) Color(0x33FFFFFF) else Color(0x14FFFFFF))
                            .clickable(enabled = canUndo) {
                                haptics.lightTap()
                                clearConfirmStep = 0
                                onUndo()
                            }
                            .testTag("chalk_undo_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "واگردانی",
                            tint = if (canUndo) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (clearConfirmStep == 1) Color(0xFFD93829) else Color(0x33FFFFFF))
                            .clickable {
                                if (clearConfirmStep == 0) {
                                    clearConfirmStep = 1
                                    haptics.lightTap()
                                } else {
                                    clearConfirmStep = 0
                                    GameSfxSynthesizer.play(GameSfxCue.CHALK_ERASE, enabled = sfxEnabled)
                                    haptics.accentPulse()
                                    onClearAll()
                                }
                            }
                            .padding(horizontal = 8.dp)
                            .testTag("chalk_clear_btn"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "پاک کردن تخته",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        if (clearConfirmStep == 1) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "مطمئنی؟",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

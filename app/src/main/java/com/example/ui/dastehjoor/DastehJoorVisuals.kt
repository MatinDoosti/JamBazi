package com.example.ui.dastehjoor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.PersianDigits
import com.example.domain.model.CardBackStyle
import com.example.domain.model.GlobalCardBackTheme
import com.example.game.dastehjoor.DastehJoorCardInstance
import com.example.ui.carddeck.CardBackPatternCanvas
import com.example.ui.components.LocalJamBaziTableVisualPrefs

/**
 * کارت مربعی-گرد مصور «دسته‌جور».
 * **قانون حیاتی:** حتی وقتی ۴ کارت هم‌دسته ساخته می‌شود، این کامپوننت هیچ
 * درخشش، لبه متفاوت، لرزش یا نشانه‌ای نمایش نمی‌دهد! تنها نشانه مجاز قفل ضدپینگ‌پنگ
 * روی کارتی است که بازیکن همین الان از همسایه دریافت کرده است.
 */
@Composable
fun DastehJoorCardView(
    instance: DastehJoorCardInstance,
    isSelected: Boolean,
    isAntiPingPongLocked: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val largeCardMode = LocalJamBaziTableVisualPrefs.current.largeCardMode
    val accent = Color(instance.card.colorHex or 0xFF000000L)
    val liftY = if (isSelected) -14f else 0f
    val borderColor = when {
        isSelected -> Color(0xFFFDE68A)
        else -> Color(0xFFFFFBEB).copy(alpha = 0.9f)
    }
    val borderWidth = if (isSelected) 3.dp else if (largeCardMode) 2.2.dp else 1.8.dp
    val cardAspect = if (largeCardMode) 0.68f else 0.74f

    Surface(
        modifier = modifier
            .aspectRatio(cardAspect)
            .graphicsLayer {
                translationY = liftY
                shadowElevation = if (isSelected) 22f else 9f
                alpha = if (isAntiPingPongLocked) 0.72f else 1f
            }
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled && !isAntiPingPongLocked, onClick = onClick)
            .testTag("dj_card_${instance.slotRef.slotIndex}"),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFFFFBF2),
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp)
                .clip(RoundedCornerShape(12.dp))
                .drawWithCache {
                    val bg = Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.92f),
                            accent,
                            Color(
                                red = (accent.red * 0.62f).coerceIn(0f, 1f),
                                green = (accent.green * 0.62f).coerceIn(0f, 1f),
                                blue = (accent.blue * 0.62f).coerceIn(0f, 1f),
                                alpha = 1f
                            )
                        )
                    )
                    onDrawBehind {
                        drawRoundRect(
                            brush = bg,
                            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.24f),
                            topLeft = Offset(4.dp.toPx(), 4.dp.toPx()),
                            size = Size(size.width - 8.dp.toPx(), size.height - 8.dp.toPx()),
                            cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx()),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }
                .padding(horizontal = 6.dp, vertical = 7.dp)
        ) {
            // نشانگر ۴‌نقطه‌ای ثابت عضویت در دسته (بدون اشاره به تعداد کارت هم‌دسته در دست!)
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 1.dp)
            ) {
                repeat(4) { pip ->
                    val isThisVariant = pip == instance.card.variantIndex
                    Box(
                        modifier = Modifier
                            .size(if (isThisVariant) 5.5.dp else 4.dp)
                            .clip(CircleShape)
                            .background(
                                if (isThisVariant) Color(0xFFFFFBEB)
                                else Color.White.copy(alpha = 0.34f)
                            )
                    )
                }
            }

            // نشان قفل فقط برای کارت تازه‌دریافت‌شده (قانون ضد پینگ‌پنگ)
            if (isAntiPingPongLocked) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xCC111827),
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Text(
                        text = "جدید",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFDE68A),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DastehJoorCategoryEmblem(
                    iconKey = instance.card.iconKey,
                    tint = Color(0xFFFFFBEB),
                    modifier = Modifier.size(if (largeCardMode) 42.dp else 36.dp)
                )
                Text(
                    text = instance.card.titleFa,
                    style = if (largeCardMode) {
                        MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, lineHeight = 18.sp)
                    } else {
                        MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp, lineHeight = 16.sp)
                    },
                    fontWeight = FontWeight.Black,
                    color = Color(0xFFFFFBEB),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.28f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                Text(
                    text = instance.card.categoryTitleFa,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (largeCardMode) 9.8.sp else 9.sp,
                        lineHeight = if (largeCardMode) 11.5.sp else 10.5.sp
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFFFFBEB).copy(alpha = 0.94f),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp)
                )
            }
        }
    }
}

/**
 * پشت کارت هماهنگ با انتخاب کاربر در تنظیمات سریع میز (`GlobalCardBackTheme`).
 */
@Composable
fun DastehJoorCardBack(
    modifier: Modifier = Modifier,
    sizeWidth: Dp = 44.dp,
    sizeHeight: Dp = 62.dp
) {
    val backTheme = LocalJamBaziTableVisualPrefs.current.cardBackTheme
    val cardBackStyle = when (backTheme) {
        GlobalCardBackTheme.CLASSIC_PERSIAN -> CardBackStyle.CLASSIC_RED
        GlobalCardBackTheme.PERSIAN_ROYAL_EMERALD -> CardBackStyle.PERSIAN_ROYAL_EMERALD
        GlobalCardBackTheme.ROYAL_GOLD -> CardBackStyle.ROYAL_GOLD
        GlobalCardBackTheme.MIDNIGHT_GEOMETRIC -> CardBackStyle.NAVY_SHAMSEH
        GlobalCardBackTheme.CRIMSON_VELVET -> CardBackStyle.PERSIAN_TURQUOISE
    }
    Box(
        modifier = modifier
            .size(width = sizeWidth, height = sizeHeight)
            .clip(RoundedCornerShape(8.dp))
            .border(1.5.dp, Color(0xFFFFFBEB), RoundedCornerShape(8.dp))
    ) {
        CardBackPatternCanvas(
            style = cardBackStyle,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * نشان برداری اختصاصی هر یک از ۱۶ دسته فارسی + دسته‌های سفارشی (بدون ایموجی خام).
 */
@Composable
fun DastehJoorCategoryEmblem(
    iconKey: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val r = minOf(w, h) * 0.38f
            val stroke = Stroke(width = minOf(w, h) * 0.085f, cap = StrokeCap.Round)
            val starPath = Path().apply {
                for (i in 0 until 10) {
                    val rad = if (i % 2 == 0) r else r * 0.45f
                    val ang = Math.toRadians((i * 36.0) - 90.0)
                    val px = cx + (kotlin.math.cos(ang) * rad).toFloat()
                    val py = cy + (kotlin.math.sin(ang) * rad).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            val diamondPath = Path().apply {
                moveTo(cx, cy - r)
                lineTo(cx + r * 0.85f, cy)
                lineTo(cx, cy + r)
                lineTo(cx - r * 0.85f, cy)
                close()
            }
            val mountainPath = Path().apply {
                moveTo(cx - r, cy + r * 0.6f)
                lineTo(cx - r * 0.25f, cy - r * 0.7f)
                lineTo(cx + r * 0.2f, cy + r * 0.05f)
                lineTo(cx + r * 0.55f, cy - r * 0.45f)
                lineTo(cx + r, cy + r * 0.6f)
                close()
            }
            val housePath = Path().apply {
                moveTo(cx, cy - r * 0.85f)
                lineTo(cx + r * 0.9f, cy - r * 0.05f)
                lineTo(cx - r * 0.9f, cy - r * 0.05f)
                close()
            }
            onDrawBehind {
                drawCircle(
                    color = tint.copy(alpha = 0.16f),
                    radius = minOf(w, h) * 0.49f,
                    center = Offset(cx, cy)
                )
                drawCategoryIcon(iconKey, cx, cy, r, tint, stroke, starPath, diamondPath, mountainPath, housePath)
            }
        }
    )
}

private fun DrawScope.drawCategoryIcon(
    iconKey: String,
    cx: Float,
    cy: Float,
    r: Float,
    tint: Color,
    stroke: Stroke,
    starPath: Path,
    diamondPath: Path,
    mountainPath: Path,
    housePath: Path
) {
    when (iconKey) {
        "paw" -> {
            drawCircle(tint, radius = r * 0.42f, center = Offset(cx, cy + r * 0.22f))
            drawCircle(tint, radius = r * 0.18f, center = Offset(cx - r * 0.48f, cy - r * 0.25f))
            drawCircle(tint, radius = r * 0.18f, center = Offset(cx - r * 0.18f, cy - r * 0.55f))
            drawCircle(tint, radius = r * 0.18f, center = Offset(cx + r * 0.18f, cy - r * 0.55f))
            drawCircle(tint, radius = r * 0.18f, center = Offset(cx + r * 0.48f, cy - r * 0.25f))
        }
        "fruit" -> {
            drawCircle(tint, radius = r * 0.65f, center = Offset(cx, cy + r * 0.1f), style = stroke)
            drawLine(tint, Offset(cx, cy - r * 0.55f), Offset(cx + r * 0.2f, cy - r * 0.9f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawCircle(tint, radius = r * 0.16f, center = Offset(cx - r * 0.22f, cy + r * 0.05f))
            drawCircle(tint, radius = r * 0.16f, center = Offset(cx + r * 0.22f, cy + r * 0.15f))
        }
        "briefcase" -> {
            drawRoundRect(
                color = tint,
                topLeft = Offset(cx - r * 0.8f, cy - r * 0.35f),
                size = Size(r * 1.6f, r * 1.1f),
                cornerRadius = CornerRadius(r * 0.18f, r * 0.18f),
                style = stroke
            )
            drawLine(tint, Offset(cx - r * 0.35f, cy - r * 0.35f), Offset(cx - r * 0.35f, cy - r * 0.7f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(tint, Offset(cx + r * 0.35f, cy - r * 0.35f), Offset(cx + r * 0.35f, cy - r * 0.7f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(tint, Offset(cx - r * 0.35f, cy - r * 0.7f), Offset(cx + r * 0.35f, cy - r * 0.7f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        }
        "city", "landmark" -> {
            drawPath(housePath, color = tint)
            drawRect(tint, topLeft = Offset(cx - r * 0.65f, cy), size = Size(r * 1.3f, r * 0.75f), style = stroke)
            drawLine(tint, Offset(cx, cy), Offset(cx, cy + r * 0.75f), strokeWidth = stroke.width * 0.8f)
        }
        "food" -> {
            drawArc(tint, startAngle = 0f, sweepAngle = 180f, useCenter = false, topLeft = Offset(cx - r * 0.75f, cy - r * 0.35f), size = Size(r * 1.5f, r * 1.1f), style = stroke)
            drawLine(tint, Offset(cx - r * 0.85f, cy + r * 0.15f), Offset(cx + r * 0.85f, cy + r * 0.15f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(tint, Offset(cx - r * 0.25f, cy - r * 0.35f), Offset(cx - r * 0.25f, cy - r * 0.7f), strokeWidth = stroke.width * 0.8f, cap = StrokeCap.Round)
            drawLine(tint, Offset(cx + r * 0.25f, cy - r * 0.35f), Offset(cx + r * 0.25f, cy - r * 0.7f), strokeWidth = stroke.width * 0.8f, cap = StrokeCap.Round)
        }
        "music" -> {
            drawCircle(tint, radius = r * 0.26f, center = Offset(cx - r * 0.32f, cy + r * 0.4f))
            drawCircle(tint, radius = r * 0.26f, center = Offset(cx + r * 0.38f, cy + r * 0.28f))
            drawLine(tint, Offset(cx - r * 0.1f, cy + r * 0.4f), Offset(cx - r * 0.1f, cy - r * 0.6f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(tint, Offset(cx + r * 0.6f, cy + r * 0.28f), Offset(cx + r * 0.6f, cy - r * 0.72f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(tint, Offset(cx - r * 0.1f, cy - r * 0.6f), Offset(cx + r * 0.6f, cy - r * 0.72f), strokeWidth = stroke.width * 1.2f, cap = StrokeCap.Round)
        }
        "sport" -> {
            drawCircle(tint, radius = r * 0.72f, center = Offset(cx, cy), style = stroke)
            drawPath(diamondPath, color = tint.copy(alpha = 0.75f))
        }
        "nature", "leaf" -> {
            drawPath(mountainPath, color = tint)
        }
        "vehicle" -> {
            drawRoundRect(tint, topLeft = Offset(cx - r * 0.8f, cy - r * 0.25f), size = Size(r * 1.6f, r * 0.65f), cornerRadius = CornerRadius(r * 0.2f, r * 0.2f), style = stroke)
            drawCircle(tint, radius = r * 0.22f, center = Offset(cx - r * 0.42f, cy + r * 0.52f))
            drawCircle(tint, radius = r * 0.22f, center = Offset(cx + r * 0.42f, cy + r * 0.52f))
        }
        "home" -> {
            drawPath(housePath, color = tint)
            drawRect(tint, topLeft = Offset(cx - r * 0.58f, cy - r * 0.05f), size = Size(r * 1.16f, r * 0.82f), style = stroke)
        }
        "palette" -> {
            drawCircle(tint, radius = r * 0.72f, center = Offset(cx, cy), style = stroke)
            drawCircle(tint, radius = r * 0.16f, center = Offset(cx - r * 0.28f, cy - r * 0.18f))
            drawCircle(tint, radius = r * 0.16f, center = Offset(cx + r * 0.28f, cy - r * 0.18f))
            drawCircle(tint, radius = r * 0.16f, center = Offset(cx, cy + r * 0.3f))
        }
        "shirt", "cpu", "tool" -> {
            drawPath(diamondPath, color = tint, style = stroke)
            drawCircle(tint, radius = r * 0.22f, center = Offset(cx, cy))
        }
        else -> {
            drawPath(starPath, color = tint)
        }
    }
}

/**
 * مهر دست طلایی برای لحظه اسلپ و آیکن مرکزی دکمه «بزن رو دست!».
 */
@Composable
fun DastehJoorHandCrest(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val hand = Path().apply {
                moveTo(w * 0.30f, h * 0.72f)
                lineTo(w * 0.20f, h * 0.46f)
                quadraticTo(w * 0.18f, h * 0.36f, w * 0.28f, h * 0.35f)
                lineTo(w * 0.35f, h * 0.50f)
                lineTo(w * 0.36f, h * 0.22f)
                quadraticTo(w * 0.38f, h * 0.12f, w * 0.46f, h * 0.14f)
                lineTo(w * 0.47f, h * 0.44f)
                lineTo(w * 0.52f, h * 0.14f)
                quadraticTo(w * 0.58f, h * 0.08f, w * 0.63f, h * 0.18f)
                lineTo(w * 0.61f, h * 0.46f)
                lineTo(w * 0.69f, h * 0.24f)
                quadraticTo(w * 0.76f, h * 0.19f, w * 0.78f, h * 0.30f)
                lineTo(w * 0.72f, h * 0.66f)
                quadraticTo(w * 0.68f, h * 0.88f, w * 0.48f, h * 0.88f)
                quadraticTo(w * 0.34f, h * 0.88f, w * 0.30f, h * 0.72f)
                close()
            }
            onDrawBehind {
                drawPath(hand, color = tint)
            }
        }
    )
}

/**
 * تراشه کوتاه امتیاز بازیکن بالای میز.
 */
@Composable
fun DastehJoorScoreChip(
    nameFa: String,
    score: Int,
    isActive: Boolean,
    isReady: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (isActive) Color(0xFF14532D) else Color(0xFF06251A).copy(alpha = 0.78f),
        border = BorderStroke(
            width = if (isActive) 1.8.dp else 1.dp,
            color = if (isActive) Color(0xFFFDE68A) else Color.White.copy(alpha = 0.22f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (isReady) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF4ADE80))
                )
            }
            Text(
                text = nameFa,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFFFBEB),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = PersianDigits.format(score),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = Color(0xFFFDE68A)
            )
        }
    }
}

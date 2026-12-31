package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.domain.model.CardBackStyle
import com.example.domain.model.ChaharBargTableStyle
import com.example.domain.model.GameAnimationSpeed
import com.example.ui.motion.GamePacingConfig
import com.example.ui.motion.GameSfxCue
import com.example.ui.motion.GameSfxSynthesizer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val LocalTabletopAnimationsEnabled = staticCompositionLocalOf { true }
val LocalGameAnimationSpeed = staticCompositionLocalOf { GameAnimationSpeed.SLOW }
val LocalGameSpeedPercent = staticCompositionLocalOf { GamePacingConfig.DEFAULT_SPEED_PERCENT }
val LocalGameSpeedScale = staticCompositionLocalOf { GamePacingConfig.DEFAULT_SPEED_PERCENT / 100f }
val LocalOnGameSpeedPercentChange = staticCompositionLocalOf<((Int) -> Unit)?> { null }
val LocalCardBackStyle = staticCompositionLocalOf { CardBackStyle.CLASSIC_RED }
val LocalChaharBargTableStyle = staticCompositionLocalOf { ChaharBargTableStyle.CRIMSON_CARPET }

/**
 * درخشش ملایم و کم‌مصرف برای نشان‌گر نوبت فعال بازیکن بدون جابه‌جایی چیدمان.
 * وقتی `isTurn == false` باشد هیچ Transition فعالی نگه داشته نمی‌شود.
 */
fun Modifier.activeTurnGlow(
    isTurn: Boolean,
    glowColor: Color,
    cornerRadius: Dp = 14.dp
): Modifier {
    if (!isTurn) return this
    return composed {
        val glowAlpha by animateFloatAsState(
            targetValue = if (isTurn) 0.65f else 0f,
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
            label = "turn_glow_alpha"
        )
        drawBehind {
            val radiusPx = cornerRadius.toPx()
            drawRoundRect(
                color = glowColor.copy(alpha = glowAlpha * 0.35f),
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(width = 6.dp.toPx())
            )
        }
    }
}

/**
 * انتقال نرم برای تغییر کارت روی میز بازی.
 */
@Composable
fun <T> AnimatedTabletopCard(
    targetState: T,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit
) {
    AnimatedContent(
        targetState = targetState,
        transitionSpec = {
            (fadeIn(animationSpec = tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(180)))
                .togetherWith(fadeOut(animationSpec = tween(140)))
        },
        modifier = modifier,
        label = "tabletop_card_transition"
    ) { state ->
        content(state)
    }
}

private data class ConfettiParticle(
    val startXFraction: Float,
    val angleRad: Float,
    val speed: Float,
    val radiusDp: Float,
    val color: Color
)

/**
 * جشن بصری کوتاه (۲٫۵ ثانیه) در پایان مسابقه با مصرف باتری نزدیک به صفر؛
 * کاملاً غیرمسدودکننده است تا کلیک روی دکمه‌های صفحه نتایج بدون اختلال انجام شود.
 */
@Composable
fun VictoryCelebrationOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    if (!visible || !LocalTabletopAnimationsEnabled.current || GamePacingConfig.instantForTests) return

    val progress = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2_400, easing = FastOutSlowInEasing)
        )
    }

    val particles = remember {
        val palette = listOf(
            Color(0xFFD99B26),
            Color(0xFF0F8B8D),
            Color(0xFF1F9D55),
            Color(0xFFD94F3D),
            Color(0xFF5E35B1)
        )
        List(28) { idx ->
            val fraction = (idx + 1) / 29f
            val angle = (-1.15f + (idx % 9) * 0.28f)
            ConfettiParticle(
                startXFraction = fraction,
                angleRad = angle,
                speed = 0.55f + (idx % 5) * 0.14f,
                radiusDp = 3.5f + (idx % 3) * 1.5f,
                color = palette[idx % palette.size]
            )
        }
    }

    val t = progress.value
    if (t >= 1f) return
    val fadeAlpha = if (t > 0.72f) ((1f - t) / 0.28f).coerceIn(0f, 1f) else 1f

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("victory_celebration_overlay")
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        particles.forEach { p ->
            val originX = w * p.startXFraction
            val dx = sin(p.angleRad) * w * 0.18f * t * p.speed
            val dy = (cos(p.angleRad) * 0.15f * h * t) + (h * 0.55f * t * p.speed)
            val x = originX + dx
            val y = (h * 0.08f) + dy
            if (y in 0f..h) {
                drawCircle(
                    color = p.color.copy(alpha = fadeAlpha * 0.85f),
                    radius = p.radiusDp.dp.toPx(),
                    center = Offset(x, y)
                )
            }
        }
    }
}

/**
 * لرزش ضربه‌ای کوتاه و میرا روی تغییر [triggerKey] بدون هیچ Transition بی‌نهایت.
 */
@Composable
fun rememberTabletopImpactShakePx(
    triggerKey: Any?,
    amplitudePx: Float = 14f,
    enabled: Boolean = LocalTabletopAnimationsEnabled.current
): Float {
    val offset = remember { Animatable(0f) }
    var seenFirst by remember { mutableStateOf(false) }
    LaunchedEffect(triggerKey, enabled) {
        if (!seenFirst) {
            seenFirst = true
            return@LaunchedEffect
        }
        if (!enabled || triggerKey == null) {
            offset.snapTo(0f)
            return@LaunchedEffect
        }
        val peaks = listOf(1f, -0.85f, 0.65f, -0.45f, 0.25f, 0f)
        for (p in peaks) {
            offset.animateTo(
                targetValue = amplitudePx * p,
                animationSpec = tween(durationMillis = 48, easing = FastOutSlowInEasing)
            )
        }
    }
    return offset.value
}

/**
 * افکت برگرداندن سه‌بعدی کارت روی محور Y هنگام تغییر [flipKey].
 */
@Composable
fun FlipRevealCardBox(
    flipKey: Any?,
    modifier: Modifier = Modifier,
    enabled: Boolean = LocalTabletopAnimationsEnabled.current,
    backContent: (@Composable () -> Unit)? = null,
    frontContent: @Composable () -> Unit
) {
    val rotation = remember { Animatable(if (enabled && flipKey != null) 180f else 0f) }
    LaunchedEffect(flipKey, enabled) {
        if (!enabled || flipKey == null) {
            rotation.snapTo(0f)
            return@LaunchedEffect
        }
        rotation.snapTo(180f)
        rotation.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
        )
    }
    val deg = rotation.value
    Box(
        modifier = modifier.graphicsLayer {
            rotationY = deg
            cameraDistance = 14f * density
        }
    ) {
        if (deg > 90f && backContent != null) {
            Box(
                modifier = Modifier.graphicsLayer { rotationY = 180f }
            ) {
                backContent()
            }
        } else {
            frontContent()
        }
    }
}

/**
 * انفجار ذرات شعاعی رویدادمحور (برای سور چهاربرگ، Wild/+4 اونو، یا تکمیل خانه).
 */
@Composable
fun RadialBurstEffectOverlay(
    triggerKey: Any?,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    enabled: Boolean = LocalTabletopAnimationsEnabled.current
) {
    val progress = remember { Animatable(1f) }
    var seenInitial by remember { mutableStateOf(false) }
    LaunchedEffect(triggerKey, enabled) {
        if (!seenInitial) {
            seenInitial = true
            return@LaunchedEffect
        }
        if (!enabled || triggerKey == null) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 640, easing = FastOutSlowInEasing)
        )
    }

    val t = progress.value
    if (t >= 1f || colors.isEmpty()) return
    val fadeAlpha = (1f - t).coerceIn(0f, 1f)

    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.44f
        val maxR = minOf(size.width, size.height) * 0.46f
        val count = 18
        for (i in 0 until count) {
            val angle = (2.0 * PI * i) / count
            val radius = maxR * (0.2f + 0.8f * t) * (0.75f + (i % 3) * 0.12f)
            val px = cx + (cos(angle) * radius).toFloat()
            val py = cy + (sin(angle) * radius).toFloat()
            val dotRadius = (5.5f - 2.5f * t).dp.toPx()
            drawCircle(
                color = colors[i % colors.size].copy(alpha = fadeAlpha * 0.9f),
                radius = dotRadius,
                center = Offset(px, py)
            )
        }
    }
}

/**
 * Pure quadratic Bezier evaluation (`0f..1f`) shared across card deals, card passes,
 * trick sweeps, chip drafts, and piece captures.
 */
fun evaluateQuadraticBezier(
    start: Offset,
    control: Offset,
    end: Offset,
    t: Float
): Offset {
    val u = (1f - t).coerceIn(0f, 1f)
    val clampedT = t.coerceIn(0f, 1f)
    val x = u * u * start.x + 2f * u * clampedT * control.x + clampedT * clampedT * end.x
    val y = u * u * start.y + 2f * u * clampedT * control.y + clampedT * clampedT * end.y
    return Offset(x, y)
}

/**
 * Shared ballistic arc overlay that flies any card/token/badge along a quadratic Bezier path
 * between normalized fractions (`0f..1f`) of the container. Reads animation progress strictly
 * inside [graphicsLayer] so parent screens do not recompose per frame.
 */
@Composable
fun BezierArcFlightOverlay(
    flightKey: Any?,
    startFraction: Offset,
    endFraction: Offset,
    modifier: Modifier = Modifier,
    controlFraction: Offset? = null,
    durationMs: Int = 420,
    arcRotationDeg: Float = 14f,
    startScale: Float = 0.86f,
    peakScale: Float = 1.12f,
    endScale: Float = 0.90f,
    enabled: Boolean = LocalTabletopAnimationsEnabled.current,
    onComplete: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val progress = remember { Animatable(1f) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var isFlying by remember { mutableStateOf(false) }

    LaunchedEffect(flightKey, enabled) {
        if (flightKey == null || !enabled || GamePacingConfig.instantForTests) {
            progress.snapTo(1f)
            isFlying = false
            return@LaunchedEffect
        }
        isFlying = true
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
        )
        isFlying = false
        onComplete?.invoke()
    }

    val resolvedControl = controlFraction ?: Offset(
        x = (startFraction.x + endFraction.x) * 0.5f,
        y = (minOf(startFraction.y, endFraction.y) - 0.16f).coerceAtLeast(0f)
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .testTag("bezier_arc_flight_overlay")
    ) {
        if (isFlying) {
            Box(
                modifier = Modifier.graphicsLayer {
                    val t = progress.value
                    val w = containerSize.width.toFloat()
                    val h = containerSize.height.toFloat()
                    val pos = evaluateQuadraticBezier(
                        start = Offset(startFraction.x * w, startFraction.y * h),
                        control = Offset(resolvedControl.x * w, resolvedControl.y * h),
                        end = Offset(endFraction.x * w, endFraction.y * h),
                        t = t
                    )
                    translationX = pos.x - size.width * 0.5f
                    translationY = pos.y - size.height * 0.5f
                    val scale = if (t < 0.5f) {
                        val lt = t / 0.5f
                        startScale + (peakScale - startScale) * lt
                    } else {
                        val lt = (t - 0.5f) / 0.5f
                        peakScale + (endScale - peakScale) * lt
                    }
                    scaleX = scale
                    scaleY = scale
                    rotationZ = sin(t * PI).toFloat() * arcRotationDeg
                    alpha = when {
                        t < 0.10f -> t / 0.10f
                        t > 0.85f -> ((1f - t) / 0.15f).coerceIn(0f, 1f)
                        else -> 1f
                    }
                }
            ) {
                content()
            }
        }
    }
}

/**
 * Tunable screen micro-recoil + subtle radial vignette flash for high-impact tabletop moments
 * (hand slap, bluff stamp slam, goal, explosion, chess check). Strictly finite and reduced-motion safe.
 */
fun Modifier.screenRecoil(
    triggerKey: Any?,
    amplitudePx: Float = 12f,
    vignetteColor: Color = Color(0xFFEF4444),
    vignetteMaxAlpha: Float = 0.24f,
    durationMs: Int = 320,
    enabled: Boolean = true
): Modifier = composed {
    val animationsAllowed = enabled && LocalTabletopAnimationsEnabled.current && !GamePacingConfig.instantForTests
    val progress = remember { Animatable(1f) }
    var seenInitial by remember { mutableStateOf(false) }

    LaunchedEffect(triggerKey, animationsAllowed) {
        if (!seenInitial) {
            seenInitial = true
            return@LaunchedEffect
        }
        if (triggerKey == null || !animationsAllowed) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
        )
    }

    this
        .graphicsLayer {
            val t = progress.value
            if (t < 1f) {
                val decay = 1f - t
                translationX = sin(t * PI * 6.0).toFloat() * amplitudePx * decay
                translationY = cos(t * PI * 5.0).toFloat() * amplitudePx * 0.45f * decay
                val punch = 1f + 0.012f * sin(t * PI).toFloat() * decay
                scaleX = punch
                scaleY = punch
            }
        }
        .drawWithCache {
            val flashBrush = Brush.radialGradient(
                colors = listOf(Color.Transparent, vignetteColor),
                center = Offset(size.width * 0.5f, size.height * 0.5f),
                radius = maxOf(size.width, size.height, 1f) * 0.72f
            )
            onDrawWithContent {
                drawContent()
                val t = progress.value
                if (t < 1f && vignetteMaxAlpha > 0f) {
                    val alpha = (1f - t) * (1f - t) * vignetteMaxAlpha
                    drawRect(brush = flashBrush, alpha = alpha)
                }
            }
        }
}

/**
 * Radial expanding concentric shockwave rings for hand slaps, Sur slams, box claims, and ball bounces.
 * Reads animation progress inside the draw phase only and honors [LocalTabletopAnimationsEnabled].
 */
@Composable
fun ShockwaveRippleOverlay(
    triggerKey: Any?,
    modifier: Modifier = Modifier,
    centerFraction: Offset = Offset(0.5f, 0.5f),
    ringColor: Color = Color(0xFFFDE68A),
    ringCount: Int = 2,
    maxStrokeDp: Dp = 6.dp,
    durationMs: Int = 560,
    enabled: Boolean = LocalTabletopAnimationsEnabled.current
) {
    val progress = remember { Animatable(1f) }
    var seenInitial by remember { mutableStateOf(false) }

    LaunchedEffect(triggerKey, enabled) {
        if (!seenInitial) {
            seenInitial = true
            return@LaunchedEffect
        }
        if (triggerKey == null || !enabled || GamePacingConfig.instantForTests) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("shockwave_ripple_overlay")
            .drawWithCache {
                val strokeBasePx = maxStrokeDp.toPx()
                val center = Offset(size.width * centerFraction.x, size.height * centerFraction.y)
                val maxR = minOf(size.width, size.height) * 0.48f
                val safeRings = ringCount.coerceIn(1, 4)

                onDrawBehind {
                    val t = progress.value
                    if (t >= 0.999f || maxR <= 0f) return@onDrawBehind
                    for (i in 0 until safeRings) {
                        val delay = i * 0.16f
                        val lt = ((t - delay) / (1f - delay)).coerceIn(0f, 1f)
                        if (lt > 0f && lt < 1f) {
                            val alpha = (1f - lt) * (1f - lt) * 0.85f
                            val radius = maxR * (0.12f + 0.88f * lt)
                            val strokeW = (strokeBasePx * (1f - lt * 0.72f)).coerceAtLeast(1f)
                            drawCircle(
                                color = ringColor.copy(alpha = alpha),
                                radius = radius,
                                center = center,
                                style = Stroke(width = strokeW)
                            )
                        }
                    }
                }
            }
    )
}

/**
 * Snapshot state returned by [rememberTimerUrgencyPulse] for the last-10s urgency phase.
 * [pulseScale] is exposed as a deferred [State] so callers read it inside [graphicsLayer].
 */
@Immutable
data class TimerUrgencyState(
    val remainingMs: Long?,
    val remainingSeconds: Int,
    val isUrgent: Boolean,
    val fraction: Float,
    val tintColor: Color,
    val pulseScale: State<Float>
)

/**
 * Unified last-10s urgency color, scale, and optional tick SFX controller driven strictly by
 * [rememberSyncedCountdownRemainingMs] (eliminating `System.currentTimeMillis()` drift).
 */
@Composable
fun rememberTimerUrgencyPulse(
    phaseInstanceKey: Any?,
    baseRemainingMs: Long?,
    totalDurationMs: Long,
    isActive: Boolean,
    urgentThresholdSec: Int = 10,
    criticalThresholdSec: Int = 5,
    soundEffectsEnabled: Boolean = false,
    onUrgentTick: ((remainingSec: Int) -> Unit)? = null
): TimerUrgencyState {
    val remainingMs = rememberSyncedCountdownRemainingMs(
        phaseInstanceKey = phaseInstanceKey,
        baseRemainingMs = baseRemainingMs,
        isActive = isActive
    )
    val safeTotalMs = totalDurationMs.coerceAtLeast(1L)
    val remainingSec = remainingMs?.let { ((it + 999L) / 1_000L).toInt().coerceAtLeast(0) } ?: 0
    val fraction = remainingMs?.let { (it.toFloat() / safeTotalMs.toFloat()).coerceIn(0f, 1f) } ?: 1f
    val isUrgent = remainingMs != null && isActive && remainingSec in 1..urgentThresholdSec
    val isCritical = isUrgent && remainingSec <= criticalThresholdSec

    val targetColor = when {
        isCritical -> Color(0xFFEF4444)
        isUrgent -> Color(0xFFF59E0B)
        else -> Color(0xFF10B981)
    }
    val tintColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 260),
        label = "timer_urgency_tint"
    )

    var lastTickedSec by remember(phaseInstanceKey) { mutableIntStateOf(Int.MAX_VALUE) }
    LaunchedEffect(phaseInstanceKey, remainingSec, isUrgent, soundEffectsEnabled) {
        if (!isUrgent || remainingSec <= 0) return@LaunchedEffect
        if (remainingSec < lastTickedSec) {
            lastTickedSec = remainingSec
            onUrgentTick?.invoke(remainingSec)
            if (soundEffectsEnabled) {
                val cue = if (remainingSec <= criticalThresholdSec) {
                    GameSfxCue.TIMER_TICK_URGENT
                } else {
                    GameSfxCue.TIMER_TICK_SOFT
                }
                GameSfxSynthesizer.play(cue, enabled = true)
            }
        }
    }

    val shouldPulse = isUrgent && LocalTabletopAnimationsEnabled.current && !GamePacingConfig.instantForTests
    val pulseScaleState: State<Float> = if (shouldPulse) {
        val transition = rememberInfiniteTransition(label = "timer_urgency_pulse")
        transition.animateFloat(
            initialValue = 1f,
            targetValue = if (isCritical) 1.07f else 1.035f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (isCritical) 320 else 520,
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "timer_urgency_scale"
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    return TimerUrgencyState(
        remainingMs = remainingMs,
        remainingSeconds = remainingSec,
        isUrgent = isUrgent,
        fraction = fraction,
        tintColor = tintColor,
        pulseScale = pulseScaleState
    )
}

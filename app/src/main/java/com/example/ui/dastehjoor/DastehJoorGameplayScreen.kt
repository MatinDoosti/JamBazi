package com.example.ui.dastehjoor

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.PersianDigits
import com.example.game.carddeck.DeckSlotRef
import com.example.game.dastehjoor.DastehJoorCardInstance
import com.example.game.dastehjoor.DastehJoorMode
import com.example.game.dastehjoor.DastehJoorPhase
import com.example.game.dastehjoor.DastehJoorState
import com.example.governance.PlayerId
import com.example.ui.components.BezierArcFlightOverlay
import com.example.ui.components.LocalTabletopEmotes
import com.example.ui.components.ShockwaveRippleOverlay
import com.example.ui.components.TabletopEmoteOverlayLayer
import com.example.ui.components.TabletopEmoteTriggerButton
import com.example.ui.components.rememberTimerUrgencyPulse
import com.example.ui.components.screenRecoil
import com.example.ui.feedback.LocalJamBaziFeedback
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.motion.GameSfxCue
import com.example.ui.motion.GameSfxSynthesizer
import com.example.ui.theme.GameSurfaceTheme
import com.example.ui.theme.GameTableBackground
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight

/**
 * صفحه اصلی بازی «دسته‌جور» روی میز `SLAP_FELT_EMERALD`:
 * - **صفر راهنمای خودکار:** وقتی ۴ کارت هم‌دسته می‌شود، هیچ درخشش، ویبره یا صدایی داده نمی‌شود!
 * - **دکمه اسلپ بی‌صدا و بدون ویبره:** هنگام ظاهر شدن `HAND_SLAP_RACE` روی گوشی دیگران،
 *   هیچ صدا یا لرزشی تولید نمی‌شود؛ `SLAP_THUD` و `slapImpact()` صرفاً پس از لمس واقعی کاربر اجرا می‌شوند.
 */
@Composable
fun DastehJoorGameplayScreen(
    state: DastehJoorState,
    localPlayerId: PlayerId,
    localHand: List<DastehJoorCardInstance>,
    playerDisplayNames: Map<PlayerId, String>,
    turnRemainingMs: Long?,
    onPassCard: (DeckSlotRef) -> Unit,
    onClaimHand: (isBluff: Boolean) -> Unit,
    onSlapHand: (raceEpoch: Int, localReactionMs: Long, clientClaimedAtMs: Long) -> Unit,
    onAdvanceNextRound: (() -> Unit)? = null,
    onResumeAfterBluff: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val sfxEnabled = LocalJamBaziFeedback.current?.soundEnabled ?: true
    val haptics = rememberTabletopHaptics()
    val emotesState = LocalTabletopEmotes.current

    var selectedSlotRef by remember(state.matchId, state.roundIndex) { mutableStateOf<DeckSlotRef?>(null) }
    var lastObservedPassSeq by remember(state.matchId) { mutableIntStateOf(0) }
    var lastBluffRevealEpoch by remember(state.matchId) { mutableIntStateOf(0) }
    var userSlapTrigger by remember(state.matchId) { mutableIntStateOf(0) }
    var popupShownMonotonicMs by remember(state.matchId, state.raceEpoch) { mutableLongStateOf(0L) }
    var emoteStripOpen by remember(state.matchId) { mutableStateOf(false) }

    // ثبت دقیق زمان نمایش دکمه اسلپ (کاملاً بی‌صدا و بدون ویبره!)
    LaunchedEffect(state.phase, state.raceEpoch) {
        if (state.phase == DastehJoorPhase.HAND_SLAP_RACE && popupShownMonotonicMs == 0L) {
            popupShownMonotonicMs = runCatching { SystemClock.elapsedRealtime() }.getOrDefault(0L)
        }
        if (state.phase == DastehJoorPhase.BLUFF_RESOLVE && lastBluffRevealEpoch != state.raceEpoch) {
            lastBluffRevealEpoch = state.raceEpoch
            GameSfxSynthesizer.play(GameSfxCue.BLUFF_EXPOSE_STING, enabled = sfxEnabled)
        }
    }

    // افکت صوتی پاس کارت
    LaunchedEffect(state.passSeq) {
        if (state.passSeq > lastObservedPassSeq && state.passSeq > 0) {
            lastObservedPassSeq = state.passSeq
            GameSfxSynthesizer.play(GameSfxCue.CARD_PASS_WHOOSH, enabled = sfxEnabled)
            selectedSlotRef = null
        }
    }

    val isMyTurn = when (state.phase) {
        DastehJoorPhase.PASSING_TURN -> state.activePlayerId == localPlayerId
        DastehJoorPhase.PASSING_SIMULTANEOUS -> localPlayerId !in state.simultaneousReadyPlayers
        else -> false
    }
    val urgency = rememberTimerUrgencyPulse(
        phaseInstanceKey = "${state.matchId}:r${state.roundIndex}:s${state.passSeq}",
        baseRemainingMs = if (isMyTurn) turnRemainingMs else null,
        totalDurationMs = state.config.turnTimerMs,
        isActive = isMyTurn && turnRemainingMs != null,
        soundEffectsEnabled = sfxEnabled
    )
    val forbiddenSlot = state.lastReceivedSlotByPlayer[localPlayerId]
    val alreadySlapped = localPlayerId in state.raceSlapsByPlayer
    val showSilentSlapPopup = state.phase == DastehJoorPhase.HAND_SLAP_RACE &&
        state.raceInitiatorPlayerId != localPlayerId &&
        !alreadySlapped

    GameTableBackground(
        theme = GameSurfaceTheme.SLAP_FELT_EMERALD,
        respectTableThemeOverride = true,
        modifier = modifier
            .fillMaxSize()
            .screenRecoil(
                triggerKey = userSlapTrigger.takeIf { it > 0 },
                amplitudePx = 14f,
                vignetteColor = Color(0xFFF59E0B),
                vignetteMaxAlpha = 0.22f
            )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // نوار بالایی: دور + امتیازها + تایمر نوبت خودی
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF06251A).copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = "دور ${PersianDigits.format(state.roundIndex)} از ${PersianDigits.format(state.config.totalRounds)} • ${state.config.mode.titleFa}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = SaffronGoldLight,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }

                        if (isMyTurn && urgency.remainingMs != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = urgency.tintColor.copy(alpha = 0.25f),
                                border = BorderStroke(1.5.dp, urgency.tintColor),
                                modifier = Modifier.graphicsLayer {
                                    val s = urgency.pulseScale.value
                                    scaleX = s
                                    scaleY = s
                                }
                            ) {
                                Text(
                                    text = "${PersianDigits.format(urgency.remainingSeconds)}ث",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFFFFBEB),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        } else if (emotesState != null && state.phase != DastehJoorPhase.HAND_SLAP_RACE) {
                            TabletopEmoteTriggerButton(
                                isOpen = emoteStripOpen,
                                onToggle = { emoteStripOpen = !emoteStripOpen },
                                compact = true
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.seatOrder.forEach { pid ->
                            DastehJoorScoreChip(
                                nameFa = playerDisplayNames[pid] ?: pid.value,
                                score = state.scoresByPlayer[pid] ?: 0,
                                isActive = state.activePlayerId == pid && state.phase == DastehJoorPhase.PASSING_TURN,
                                isReady = state.phase == DastehJoorPhase.PASSING_SIMULTANEOUS && pid in state.simultaneousReadyPlayers
                            )
                        }
                    }
                }

                // مرکز میز: پیام وضعیت، پشت کارت‌های حریفان یا نتیجه دور/بلوف
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    when (state.phase) {
                        DastehJoorPhase.DEALING_PENDING -> {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xCC06251A),
                                border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = "در حال بُر زدن و پخش کارت‌ها...",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = SaffronGoldLight,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                                )
                            }
                        }

                        DastehJoorPhase.PASSING_TURN, DastehJoorPhase.PASSING_SIMULTANEOUS -> {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = Color(0x4D06251A),
                                border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.34f)),
                                modifier = Modifier.padding(horizontal = 18.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    if (state.redealAttempt > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color(0xFFB45309).copy(alpha = 0.9f)
                                        ) {
                                            Text(
                                                text = "بُر دوباره! یکی از اول جفت بود!",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Black,
                                                color = Color(0xFFFFFBEB),
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        repeat(3) { DastehJoorCardBack(sizeWidth = 48.dp, sizeHeight = 68.dp) }
                                    }
                                    Text(
                                        text = when {
                                            state.phase == DastehJoorPhase.PASSING_SIMULTANEOUS && !isMyTurn ->
                                                "کارتت قفل شد — منتظر بقیه!"
                                            isMyTurn ->
                                                "یک کارت انتخاب کن و پاس بده!"
                                            else -> {
                                                val activeName = state.activePlayerId?.let { playerDisplayNames[it] ?: it.value } ?: "حریف"
                                                "نوبت $activeName..."
                                            }
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFFFBEB),
                                        textAlign = TextAlign.Center
                                    )
                                    // دکمه دستی «دست!» — هیچ درخشش/تغییر رنگی هنگام ۴تایی شدن ندارد!
                                    Button(
                                        onClick = {
                                            GameSfxSynthesizer.play(GameSfxCue.SLAP_THUD, enabled = sfxEnabled)
                                            haptics.slapImpact()
                                            userSlapTrigger++
                                            onClaimHand(false)
                                        },
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFFD97706),
                                            contentColor = Color(0xFFFFFBEB)
                                        ),
                                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp),
                                        modifier = Modifier
                                            .size(width = 168.dp, height = 56.dp)
                                            .testTag("dj_manual_claim_button")
                                    ) {
                                        DastehJoorHandCrest(tint = Color(0xFFFFFBEB), modifier = Modifier.size(22.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("دست!", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                        }

                        DastehJoorPhase.HAND_SLAP_RACE -> {
                            if (state.raceInitiatorPlayerId == localPlayerId || alreadySlapped) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color(0xCC06251A),
                                    border = BorderStroke(1.5.dp, SaffronGold)
                                ) {
                                    Text(
                                        text = if (state.raceInitiatorPlayerId == localPlayerId) {
                                            "«دست!» زده شد — منتظر واکنش بقیه..."
                                        } else {
                                            "ضربه ثبت شد! منتظر بقیه..."
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = SaffronGoldLight,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                                    )
                                }
                            }
                        }

                        DastehJoorPhase.BLUFF_RESOLVE -> {
                            val res = state.lastRoundResult
                            val initiatorName = res?.initiatorPlayerId?.let { playerDisplayNames[it] ?: it.value } ?: "بازیکن"
                            val fooledCount = res?.fooledPlayerIds?.size ?: 0
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color(0xFF450A0A).copy(alpha = 0.94f),
                                border = BorderStroke(2.dp, Color(0xFFFCA5A5)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "دست بلوف بود!",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFFFECACA)
                                    )
                                    Text(
                                        text = if (fooledCount == 0) {
                                            "هیچ‌کس فریب نخورد! $initiatorName خودش ۱- امتیاز گرفت."
                                        } else {
                                            "$initiatorName توانست ${PersianDigits.format(fooledCount)} نفر را فریب دهد! (۱- برای فریب‌خوردگان)"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFFFFFBEB),
                                        textAlign = TextAlign.Center
                                    )
                                    if (onResumeAfterBluff != null) {
                                        Button(
                                            onClick = onResumeAfterBluff,
                                            colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = Color(0xFF1F1606))
                                        ) {
                                            Text("ادامه دور", fontWeight = FontWeight.Black)
                                        }
                                    }
                                }
                            }
                        }

                        DastehJoorPhase.ROUND_RESULTS -> {
                            val res = state.lastRoundResult
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color(0xEE06251A),
                                border = BorderStroke(2.dp, SaffronGold),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = res?.matchedCategoryTitleFa?.let { "پایان دور — دسته $it" } ?: "نتیجه دور",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Black,
                                        color = SaffronGoldLight
                                    )
                                    res?.finishOrder?.forEachIndexed { idx, pid ->
                                        val delta = res.pointDeltasByPlayer[pid] ?: 0
                                        val reaction = res.reactionMsByPlayer[pid]
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    if (idx == 0) Color(0x33F59E0B) else Color.White.copy(alpha = 0.06f),
                                                    RoundedCornerShape(10.dp)
                                                )
                                                .padding(horizontal = 12.dp, vertical = 7.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${PersianDigits.format(idx + 1)}. ${playerDisplayNames[pid] ?: pid.value}",
                                                color = Color(0xFFFFFBEB),
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                if (idx > 0 && reaction != null && reaction < 10_000L) {
                                                    Text(
                                                        text = "${PersianDigits.format(reaction.toInt())}ms",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color(0xFFA7F3D0)
                                                    )
                                                }
                                                Text(
                                                    text = "+${PersianDigits.format(delta)}",
                                                    color = SaffronGoldLight,
                                                    fontWeight = FontWeight.Black
                                                )
                                            }
                                        }
                                    }
                                    if (onAdvanceNextRound != null) {
                                        Button(
                                            onClick = onAdvanceNextRound,
                                            colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = Color(0xFF1F1606))
                                        ) {
                                            Text(
                                                if (state.roundIndex >= state.config.totalRounds) "نتیجه نهایی" else "دور بعدی",
                                                fontWeight = FontWeight.Black
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        DastehJoorPhase.MATCH_FINISHED -> {
                            Text(
                                text = "پایان مسابقه!",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black,
                                color = SaffronGoldLight
                            )
                        }
                    }
                }

                // دست ۴ کارتی بازیکن + دکمه پاس
                if (state.phase == DastehJoorPhase.PASSING_TURN || state.phase == DastehJoorPhase.PASSING_SIMULTANEOUS) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            repeat(4) { slotPosition ->
                                val cardInst = localHand.getOrNull(slotPosition)
                                if (cardInst != null) {
                                    val isLocked = forbiddenSlot != null && cardInst.slotRef == forbiddenSlot
                                    val isSel = selectedSlotRef == cardInst.slotRef
                                    DastehJoorCardView(
                                        instance = cardInst,
                                        isSelected = isSel,
                                        isAntiPingPongLocked = isLocked,
                                        enabled = isMyTurn,
                                        onClick = {
                                            if (isSel) {
                                                onPassCard(cardInst.slotRef)
                                            } else {
                                                selectedSlotRef = cardInst.slotRef
                                                haptics.lightTap()
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    // جای خالی ثابت هنگام پرواز کارت تا عرض ۳ کارت باقی نکشیده شود
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("dj_empty_slot_$slotPosition")
                                            .height(116.dp),
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color.White.copy(alpha = 0.06f),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                                    ) {}
                                }
                            }
                        }
                        if (selectedSlotRef != null && isMyTurn) {
                            Button(
                                onClick = { selectedSlotRef?.let(onPassCard) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669), contentColor = Color.White),
                                modifier = Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(44.dp)
                                    .testTag("dj_pass_selected_button")
                            ) {
                                Text("پاس دادن کارت انتخابی", fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }

            // پرواز کارت روی منحنی بزیه هنگام پاس
            BezierArcFlightOverlay(
                flightKey = state.lastPassEvent?.passSeq?.takeIf { it > 0 },
                startFraction = Offset(0.5f, 0.80f),
                endFraction = Offset(0.95f, 0.35f),
                durationMs = 360
            ) {
                DastehJoorCardBack(sizeWidth = 38.dp, sizeHeight = 52.dp)
            }

            // موج ضربه فقط وقتی خود بازیکن روی دکمه می‌زند
            ShockwaveRippleOverlay(
                triggerKey = userSlapTrigger.takeIf { it > 0 },
                ringColor = Color(0xFFFDE68A),
                ringCount = 3
            )

            // ایموت‌های شناور (در لحظه حساس اسلپ خاموش تا تمرکز به‌هم نخورد)
            if (emotesState != null && state.phase != DastehJoorPhase.HAND_SLAP_RACE) {
                TabletopEmoteOverlayLayer(
                    localPlayerId = localPlayerId,
                    seatOrder = state.seatOrder,
                    isStripOpen = emoteStripOpen,
                    onDismissStrip = { emoteStripOpen = false },
                    playSoundEffects = sfxEnabled
                )
            }

            // دکمه اسلپ کاملاً بی‌صدا و بدون ویبره روی گوشی بقیه بازیکنان!
            if (showSilentSlapPopup) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.42f))
                        .testTag("dj_silent_slap_overlay"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        shadowElevation = 18.dp,
                        border = BorderStroke(5.dp, Color(0xFFFFFBEB)),
                        color = Color.Transparent,
                        modifier = Modifier
                            .size(216.dp)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color(0xFFEF4444), Color(0xFFB91C1C), Color(0xFF7F1D1D))
                                ),
                                CircleShape
                            )
                            .clickable {
                                val nowMono = runCatching { SystemClock.elapsedRealtime() }.getOrDefault(0L)
                                val reactionMs = if (popupShownMonotonicMs > 0L && nowMono >= popupShownMonotonicMs) {
                                    nowMono - popupShownMonotonicMs
                                } else {
                                    320L
                                }
                                // صدا و ویبره فقط پس از لمس واقعی خود بازیکن!
                                GameSfxSynthesizer.play(GameSfxCue.SLAP_THUD, enabled = sfxEnabled)
                                haptics.slapImpact()
                                userSlapTrigger++
                                onSlapHand(state.raceEpoch, reactionMs, nowMono)
                            }
                            .testTag("dj_silent_slap_button")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            DastehJoorHandCrest(tint = Color(0xFFFFFBEB), modifier = Modifier.size(64.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "بزن رو دست!",
                                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                                fontWeight = FontWeight.Black,
                                color = Color(0xFFFFFBEB)
                            )
                        }
                    }
                }
            }
        }
    }
}

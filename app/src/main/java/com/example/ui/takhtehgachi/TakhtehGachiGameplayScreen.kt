package com.example.ui.takhtehgachi

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Report
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.util.PersianDigits
import com.example.game.takhtehgachi.ChalkPoint
import com.example.game.takhtehgachi.ChalkStroke
import com.example.game.takhtehgachi.TakhtehGachiBoardTheme
import com.example.game.takhtehgachi.TakhtehGachiDifficulty
import com.example.game.takhtehgachi.TakhtehGachiFeedEvent
import com.example.game.takhtehgachi.TakhtehGachiPhase
import com.example.game.takhtehgachi.TakhtehGachiState
import com.example.game.takhtehgachi.TakhtehGachiTeam
import com.example.game.takhtehgachi.TakhtehGachiWord
import com.example.governance.PlayerId
import com.example.ui.components.TabletopEmoteOverlayLayer
import com.example.ui.components.TabletopEmoteTriggerButton
import com.example.ui.feedback.LocalJamBaziFeedback
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.motion.GameSfxCue
import com.example.ui.motion.GameSfxSynthesizer
import com.example.ui.theme.GameSurfaceTheme
import com.example.ui.theme.GameTableBackground
import kotlinx.coroutines.delay

/**
 * اکشن‌های شبکه محلی / آنلاین بازی «تخته گچی».
 */
class TakhtehGachiLanActions(
    val onSelectWord: (Int) -> Unit,
    val onSwapWord: () -> Unit,
    val onLiveStrokeChunk: (Int, Int, Boolean, List<ChalkPoint>, Boolean) -> Unit,
    val onCommitStroke: (ChalkStroke) -> Unit,
    val onUndo: () -> Unit,
    val onClear: () -> Unit,
    val onSubmitGuess: (String) -> Unit,
    val onCheatVote: () -> Unit,
    val onMarkTeamResult: (isCorrect: Boolean, isCheatAnnul: Boolean) -> Unit,
    val onStealGuess: (isCorrect: Boolean) -> Unit
)

/**
 * صفحه اصلی گیم‌پلی «تخته گچی» با چیدمان بدون اسکرول در عمودی و استودیوی ۲ ستونه در افقی،
 * تم تخته سبز/مشکی قابل تعویض، موتور حدس ضدنشت، و لایه ایموت دورهمی.
 */
@Composable
fun TakhtehGachiGameplayScreen(
    state: TakhtehGachiState,
    localPlayerId: PlayerId,
    localChoices: List<TakhtehGachiWord>,
    localActiveWord: TakhtehGachiWord?,
    remoteLiveStroke: ChalkStroke?,
    closeHintSeq: Int,
    remainingMs: Long,
    actions: TakhtehGachiLanActions,
    modifier: Modifier = Modifier
) {
    val sfxEnabled = LocalJamBaziFeedback.current?.soundEnabled ?: true
    val haptics = rememberTabletopHaptics()
    var isEmoteStripOpen by remember { mutableStateOf(false) }
    var boardTheme by remember(state.matchId) { mutableStateOf(state.config.boardTheme) }
    var selectedColorIndex by remember(state.matchId, state.turnNumber) { mutableIntStateOf(0) }
    var selectedWidthIndex by remember(state.matchId, state.turnNumber) { mutableIntStateOf(1) }
    var isEraserSelected by remember(state.matchId, state.turnNumber) { mutableStateOf(false) }
    var guessInput by remember(state.matchId, state.turnNumber) { mutableStateOf("") }
    var showPrivateCloseToast by remember(state.matchId) { mutableStateOf(false) }
    var lastCorrectCount by remember(state.matchId, state.turnNumber) { mutableIntStateOf(0) }
    var lastUrgentSec by remember(state.matchId, state.turnNumber) { mutableIntStateOf(-1) }

    val isDrawer = state.drawerPlayerId == localPlayerId
    val alreadyGuessed = localPlayerId in state.correctGuessersInOrder
    val remainingSec = ((remainingMs + 999L) / 1_000L).toInt().coerceAtLeast(0)
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    // پخش افکت خصوصی «نزدیک شدی!» صرفاً روی گوشی همان بازیکن
    LaunchedEffect(closeHintSeq) {
        if (closeHintSeq > 0) {
            showPrivateCloseToast = true
            GameSfxSynthesizer.play(GameSfxCue.CLOSE_GUESS_PING, enabled = sfxEnabled)
            haptics.accentPulse()
            delay(2_200L)
            showPrivateCloseToast = false
        }
    }

    // زنگ شادی روی حدس درست جدید
    LaunchedEffect(state.correctGuessersInOrder.size) {
        if (state.correctGuessersInOrder.size > lastCorrectCount) {
            lastCorrectCount = state.correctGuessersInOrder.size
            GameSfxSynthesizer.play(GameSfxCue.GUESS_CORRECT_DING, enabled = sfxEnabled)
            haptics.celebrationBurst()
        }
    }

    // تیک هشدار ۱۰ ثانیه پایانی
    LaunchedEffect(remainingSec, state.phase) {
        if ((state.phase == TakhtehGachiPhase.DRAWING || state.phase == TakhtehGachiPhase.STEAL_WINDOW) &&
            remainingSec in 1..10 && remainingSec != lastUrgentSec
        ) {
            lastUrgentSec = remainingSec
            GameSfxSynthesizer.play(GameSfxCue.TIMER_TICK_URGENT, enabled = sfxEnabled)
        }
    }

    val isTeamPassAndPlay = state.config.mode == com.example.game.takhtehgachi.TakhtehGachiMode.TEAM_PASS_AND_PLAY
    val urgencyPulse = com.example.ui.components.rememberTimerUrgencyPulse(
        phaseInstanceKey = "${state.matchId}:t${state.turnNumber}:${state.phase}",
        baseRemainingMs = if (state.phase == TakhtehGachiPhase.DRAWING || state.phase == TakhtehGachiPhase.STEAL_WINDOW) {
            remainingMs
        } else {
            null
        },
        totalDurationMs = if (state.phase == TakhtehGachiPhase.STEAL_WINDOW) 10_000L else state.drawDurationEffectiveMs,
        isActive = state.phase == TakhtehGachiPhase.DRAWING || state.phase == TakhtehGachiPhase.STEAL_WINDOW,
        soundEffectsEnabled = false
    )

    val surfaceTheme = if (boardTheme == TakhtehGachiBoardTheme.GREEN) {
        GameSurfaceTheme.CHALKBOARD_GREEN
    } else {
        GameSurfaceTheme.CHALKBOARD_BLACK
    }

    GameTableBackground(theme = surfaceTheme, modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // نوار بالا: امتیاز تیمی/نوبت، تایمر، تعویض تم تخته
            TakhtehGachiTopBar(
                state = state,
                remainingSec = remainingSec,
                urgencyScale = urgencyPulse.pulseScale.value,
                boardTheme = boardTheme,
                isEmoteStripOpen = isEmoteStripOpen,
                onToggleEmoteStrip = { isEmoteStripOpen = !isEmoteStripOpen },
                onToggleTheme = {
                    boardTheme = if (boardTheme == TakhtehGachiBoardTheme.GREEN) {
                        TakhtehGachiBoardTheme.BLACK
                    } else {
                        TakhtehGachiBoardTheme.GREEN
                    }
                    haptics.lightTap()
                }
            )

            // بنر قطع اتصال نقاش (مهلت ۱۰ ثانیه)
            if (state.drawerDisconnectedAtLogicalMs != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xCC9A3412),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "اتصال نقاش قطع شد — منتظر بازگشت... (تایمر متوقف)",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 12.dp)
                    )
                }
            }

            when (state.phase) {
                TakhtehGachiPhase.WORD_CHOICES_PENDING, TakhtehGachiPhase.WORD_SELECTION -> {
                    WordSelectionPhaseView(
                        state = state,
                        isDrawer = isDrawer,
                        choices = localChoices,
                        onSelectWord = actions.onSelectWord,
                        modifier = Modifier.weight(1f)
                    )
                }

                TakhtehGachiPhase.DRAWING, TakhtehGachiPhase.STEAL_WINDOW -> {
                    val wordDisplay = when {
                        isDrawer && localActiveWord != null -> localActiveWord.textFa
                        isDrawer && state.activeWordPlaintextLocalOnly.isNotBlank() -> state.activeWordPlaintextLocalOnly
                        else -> state.maskedWordPattern()
                    }
                    val wordBanner = @Composable {
                        MaskedWordHeaderBanner(
                            isDrawer = isDrawer,
                            wordDisplay = wordDisplay,
                            wordCount = state.activeWordWordCount,
                            difficulty = state.activeDifficulty,
                            canSwap = isDrawer && state.canSwapWord(),
                            isStealWindow = state.phase == TakhtehGachiPhase.STEAL_WINDOW,
                            stealTeamTitle = state.stealTeamIndex?.let { TakhtehGachiTeam.fromIndex(it).titleFa },
                            hintLetterBanner = if (state.phase == TakhtehGachiPhase.DRAWING && remainingSec <= 30) {
                                val firstLetter = (localActiveWord?.textFa ?: state.activeWordPlaintextLocalOnly)
                                    .trim()
                                    .firstOrNull()
                                if (!isDrawer && firstLetter != null) {
                                    "راهنمای ۳۰ث: شروع با «$firstLetter»"
                                } else {
                                    "۳۰ ثانیه پایانی — راهنمای حرف اول فعال است"
                                }
                            } else null,
                            onSwap = actions.onSwapWord
                        )
                    }
                    val boardContent = @Composable { mod: Modifier ->
                        TakhtehGachiChalkboard(
                            theme = boardTheme,
                            committedStrokes = state.strokes,
                            remoteLiveStroke = if (isDrawer) null else remoteLiveStroke,
                            isDrawingEnabled = isDrawer && state.phase == TakhtehGachiPhase.DRAWING,
                            selectedColorIndex = selectedColorIndex,
                            selectedWidthIndex = selectedWidthIndex,
                            isEraserSelected = isEraserSelected,
                            onLiveStrokeChunk = actions.onLiveStrokeChunk,
                            onCommitCompletedStroke = actions.onCommitStroke,
                            modifier = mod
                        )
                    }
                    val controlsContent = @Composable {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isDrawer && state.phase == TakhtehGachiPhase.DRAWING) {
                                TakhtehGachiToolbar(
                                    selectedColorIndex = selectedColorIndex,
                                    selectedWidthIndex = selectedWidthIndex,
                                    isEraserSelected = isEraserSelected,
                                    canUndo = state.strokes.isNotEmpty(),
                                    onSelectColor = { selectedColorIndex = it; isEraserSelected = false },
                                    onSelectWidth = { selectedWidthIndex = it },
                                    onToggleEraser = { isEraserSelected = !isEraserSelected },
                                    onUndo = actions.onUndo,
                                    onClearAll = actions.onClear
                                )
                            }
                            if (state.phase == TakhtehGachiPhase.STEAL_WINDOW) {
                                StealWindowControls(
                                    stealTeamTitle = state.stealTeamIndex?.let { TakhtehGachiTeam.fromIndex(it).titleFa } ?: "تیم حریف",
                                    onStealCorrect = { actions.onStealGuess(true) },
                                    onStealWrong = { actions.onStealGuess(false) }
                                )
                            } else if (state.config.mode.isTeamMode) {
                                TeamModeActionControls(
                                    isDrawer = isDrawer,
                                    isTeamPassAndPlay = isTeamPassAndPlay,
                                    cheatVotes = state.cheatVotesByPlayer.size,
                                    cheatThreshold = state.cheatVoteThreshold(),
                                    onTeamGuessed = { actions.onMarkTeamResult(true, false) },
                                    onPassToSteal = { actions.onMarkTeamResult(false, false) },
                                    onCheatVote = actions.onCheatVote
                                )
                            } else {
                                // حالت انفرادی تایپی
                                IndividualGuessFeedAndInput(
                                    feed = state.feedEvents,
                                    isDrawer = isDrawer,
                                    alreadyGuessed = alreadyGuessed,
                                    guessInput = guessInput,
                                    cheatVotes = state.cheatVotesByPlayer.size,
                                    cheatThreshold = state.cheatVoteThreshold(),
                                    onInputChange = { guessInput = it },
                                    onSendGuess = {
                                        if (guessInput.isNotBlank()) {
                                            actions.onSubmitGuess(guessInput)
                                            guessInput = ""
                                        }
                                    },
                                    onCheatVote = actions.onCheatVote
                                )
                            }
                        }
                    }

                    if (isLandscape) {
                        Row(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(0.62f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                wordBanner()
                                boardContent(Modifier.weight(1f).fillMaxWidth())
                            }
                            Column(modifier = Modifier.weight(0.38f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                                controlsContent()
                            }
                        }
                    } else {
                        wordBanner()
                        if (state.config.mode.isTeamMode) {
                            boardContent(Modifier.weight(1f).fillMaxWidth())
                            controlsContent()
                        } else {
                            boardContent(Modifier.weight(0.60f).fillMaxWidth())
                            Box(modifier = Modifier.weight(0.40f).fillMaxWidth()) {
                                controlsContent()
                            }
                        }
                    }
                }

                TakhtehGachiPhase.TURN_RESULTS -> {
                    TurnResultsOverlayCard(
                        state = state,
                        modifier = Modifier.weight(1f)
                    )
                }

                TakhtehGachiPhase.MATCH_FINISHED -> {
                    MatchSummaryBanner(
                        state = state,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // اعلان خصوصی «نزدیک شدی!» — هرگز در فید عمومی یا روی گوشی دیگران نمایش داده نمی‌شود
        AnimatedVisibility(
            visible = showPrivateCloseToast,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 68.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = Color(0xFFF59E0B),
                shadowElevation = 6.dp,
                modifier = Modifier.testTag("takhteh_gachi_close_hint_toast")
            ) {
                Text(
                    text = "نزدیک شدی! خیلی کم فاصله داری",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1F160D),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
        }

        TabletopEmoteOverlayLayer(
            localPlayerId = localPlayerId,
            seatOrder = state.seatOrder,
            isStripOpen = isEmoteStripOpen,
            onDismissStrip = { isEmoteStripOpen = false },
            topClearance = 68.dp,
            bottomStripClearance = 196.dp,
            bottomBubbleClearance = 202.dp
        )
        }
    }
}

@Composable
private fun TakhtehGachiTopBar(
    state: TakhtehGachiState,
    remainingSec: Int,
    urgencyScale: Float,
    boardTheme: TakhtehGachiBoardTheme,
    isEmoteStripOpen: Boolean,
    onToggleEmoteStrip: () -> Unit,
    onToggleTheme: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xE01A1511),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x33FDE68A)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "نوبت ${PersianDigits.format(state.turnNumber)} از ${PersianDigits.format(state.totalTurnsPlanned)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFFDE68A)
                )
                if (state.config.mode.isTeamMode) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = Color(0xFF1E3A8A)
                        ) {
                            Text(
                                text = "آبی ${PersianDigits.format(state.teamScores[0] ?: 0)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFDBEAFE),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = Color(0xFF78350F)
                        ) {
                            Text(
                                text = "طلایی ${PersianDigits.format(state.teamScores[1] ?: 0)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFEF3C7),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                } else {
                    Text(
                        text = "نقاش: ${state.displayNames[state.drawerPlayerId] ?: "—"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFF3E8D2)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (remainingSec <= 10 && state.phase != TakhtehGachiPhase.TURN_RESULTS) {
                        Color(0xFFB91C1C)
                    } else if (remainingSec <= 30 && state.phase == TakhtehGachiPhase.DRAWING) {
                        Color(0xFFB45309)
                    } else {
                        Color(0xFF1D6B3F)
                    },
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = urgencyScale
                            scaleY = urgencyScale
                        }
                        .testTag("takhteh_gachi_timer_pill")
                ) {
                    Text(
                        text = "${PersianDigits.format(remainingSec)}ث",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                TabletopEmoteTriggerButton(
                    isOpen = isEmoteStripOpen,
                    onToggle = onToggleEmoteStrip,
                    compact = true
                )
                IconButton(onClick = onToggleTheme, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = "تغییر رنگ تخته",
                        tint = if (boardTheme == TakhtehGachiBoardTheme.GREEN) Color(0xFF86EFAC) else Color(0xFFCBD5E1)
                    )
                }
            }
        }
    }
}

@Composable
private fun WordSelectionPhaseView(
    state: TakhtehGachiState,
    isDrawer: Boolean,
    choices: List<TakhtehGachiWord>,
    onSelectWord: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.Brush,
            contentDescription = null,
            tint = Color(0xFFFDE68A),
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        val drawerName = state.displayNames[state.drawerPlayerId] ?: "نقاش"
        if (!isDrawer) {
            Text(
                text = "$drawerName در حال انتخاب واژه است...",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF7EFE1),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "گوش به‌زنگ باشید! واژه‌ها کاملاً محرمانه و رمزنگاری‌شده هستند.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD6C7B2),
                textAlign = TextAlign.Center
            )
        } else {
            Text(
                text = "یک واژه را برای نقاشی انتخاب کن",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFDE68A)
            )
            Spacer(modifier = Modifier.height(14.dp))
            choices.forEachIndexed { idx, word ->
                val accent = when (word.difficulty) {
                    TakhtehGachiDifficulty.EASY -> Color(0xFF86EFAC)
                    TakhtehGachiDifficulty.MEDIUM -> Color(0xFFFDE68A)
                    TakhtehGachiDifficulty.HARD -> Color(0xFFFDA4AF)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xDD233A2C))
                        .border(1.5.dp, accent, RoundedCornerShape(16.dp))
                        .clickable { onSelectWord(idx) }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("takhteh_gachi_word_choice_$idx"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = word.textFa,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = word.category.titleFa,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFD6C7B2)
                        )
                    }
                    Surface(shape = RoundedCornerShape(99.dp), color = accent) {
                        Text(
                            text = "${word.difficulty.titleFa} · ${PersianDigits.format(word.difficulty.teamPoints)} امتیاز",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1A140D),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MaskedWordHeaderBanner(
    isDrawer: Boolean,
    wordDisplay: String,
    wordCount: Int,
    difficulty: TakhtehGachiDifficulty?,
    canSwap: Boolean,
    isStealWindow: Boolean,
    stealTeamTitle: String?,
    hintLetterBanner: String? = null,
    onSwap: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isStealWindow) Color(0xFF7C2D12) else Color(0xCC1E1914),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        isStealWindow -> "فرصت سرقت ۱۰ ثانیه‌ای ${stealTeamTitle ?: "حریف"}!"
                        isDrawer -> "واژه محرمانه شما (${difficulty?.titleFa ?: ""}):"
                        else -> "${PersianDigits.format(wordCount)} کلمه · ${difficulty?.titleFa ?: ""}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFDE68A)
                )
                Text(
                    text = wordDisplay,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.testTag("takhteh_gachi_word_banner")
                )
                if (!hintLetterBanner.isNullOrBlank() && !isStealWindow) {
                    Text(
                        text = hintLetterBanner,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFDBA74),
                        modifier = Modifier.testTag("takhteh_gachi_30s_hint")
                    )
                }
            }
            if (canSwap && !isStealWindow) {
                OutlinedButton(
                    onClick = onSwap,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("takhteh_gachi_swap_btn")
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("تعویض (-۱۰ث)", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun StealWindowControls(
    stealTeamTitle: String,
    onStealCorrect: () -> Unit,
    onStealWrong: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xDD431407),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "تنها ۱ حدس سرقت برای $stealTeamTitle",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFED7AA)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onStealCorrect,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("سرقت موفق!", color = Color.White, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onStealWrong,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("غلط بود", color = Color(0xFFFECACA))
                }
            }
        }
    }
}

@Composable
private fun TeamModeActionControls(
    isDrawer: Boolean,
    isTeamPassAndPlay: Boolean = false,
    cheatVotes: Int,
    cheatThreshold: Int,
    onTeamGuessed: () -> Unit,
    onPassToSteal: () -> Unit,
    onCheatVote: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onTeamGuessed,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("حدس زدند!", fontWeight = FontWeight.Bold, color = Color.White)
            }
            if (!isDrawer) {
                OutlinedButton(
                    onClick = onCheatVote,
                    modifier = Modifier.height(46.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Report, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color(0xFFFCA5A5))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "تقلب (${PersianDigits.format(cheatVotes)}/${PersianDigits.format(cheatThreshold)})",
                        color = Color(0xFFFCA5A5),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onPassToSteal,
                    modifier = Modifier.height(46.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("رد به سرقت", color = Color(0xFFFDE68A), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        if (isTeamPassAndPlay) {
            OutlinedButton(
                onClick = onCheatVote,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .testTag("takhteh_gachi_pnp_cheat_btn"),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x88FCA5A5))
            ) {
                Icon(Icons.Rounded.Report, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFFFCA5A5))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "تقلب / ابطال نوبت",
                    color = Color(0xFFFCA5A5),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun IndividualGuessFeedAndInput(
    feed: List<TakhtehGachiFeedEvent>,
    isDrawer: Boolean,
    alreadyGuessed: Boolean,
    guessInput: String,
    cheatVotes: Int,
    cheatThreshold: Int,
    onInputChange: (String) -> Unit,
    onSendGuess: () -> Unit,
    onCheatVote: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xB3191512),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp),
                reverseLayout = true,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(feed.reversed(), key = { it.eventSeq }) { ev ->
                    val color = when (ev.kind) {
                        TakhtehGachiFeedEvent.Kind.CORRECT_ANNOUNCEMENT -> Color(0xFF86EFAC)
                        TakhtehGachiFeedEvent.Kind.HINT_REVEALED -> Color(0xFFFDE68A)
                        TakhtehGachiFeedEvent.Kind.CHEAT_VOTE -> Color(0xFFFCA5A5)
                        TakhtehGachiFeedEvent.Kind.SWAP_PENALTY -> Color(0xFFFDBA74)
                        else -> Color(0xFFE5DED2)
                    }
                    Text(
                        text = ev.textFa,
                        style = MaterialTheme.typography.bodySmall,
                        color = color,
                        fontWeight = if (ev.kind == TakhtehGachiFeedEvent.Kind.CORRECT_ANNOUNCEMENT) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }

        if (!isDrawer) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (alreadyGuessed) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF14532D),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "آفرین! درست حدس زدی — منتظر بقیه باش",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFBBF7D0),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = guessInput,
                        onValueChange = onInputChange,
                        placeholder = { Text("حدس خود را تایپ کن...") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { onSendGuess() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFFDE68A),
                            unfocusedBorderColor = Color(0x66FFFFFF),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.weight(1f).testTag("takhteh_gachi_guess_input")
                    )
                    IconButton(
                        onClick = onSendGuess,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF59E0B))
                            .testTag("takhteh_gachi_send_guess_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "ارسال حدس", tint = Color(0xFF1F160D))
                    }
                }
                IconButton(
                    onClick = onCheatVote,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x44DC2626))
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.Report, contentDescription = "تقلب", tint = Color(0xFFFCA5A5), modifier = Modifier.size(16.dp))
                        Text(
                            text = "${PersianDigits.format(cheatVotes)}/${PersianDigits.format(cheatThreshold)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFCA5A5)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TurnResultsOverlayCard(
    state: TakhtehGachiState,
    modifier: Modifier = Modifier
) {
    val result = state.lastTurnResult
    Column(
        modifier = modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xEE1E1A16),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFFF59E0B)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = result?.endReason?.titleFa ?: "پایان نوبت",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFDE68A),
                    textAlign = TextAlign.Center
                )
                if (!result?.revealedWordFa.isNullOrBlank()) {
                    Text(
                        text = "واژه: «${result.revealedWordFa}»",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF86EFAC)
                    )
                }
                Text(
                    text = "نوبت بعدی تا چند لحظه دیگر شروع می‌شود...",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD6C7B2)
                )
            }
        }
    }
}

@Composable
private fun MatchSummaryBanner(
    state: TakhtehGachiState,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xEE1C2E24),
            border = androidx.compose.foundation.BorderStroke(2.dp, Color(0xFFF59E0B)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "پایان مسابقه تخته گچی!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFDE68A)
                )
                if (state.config.mode.isTeamMode) {
                    val winTitle = state.winningTeamIndex?.let { TakhtehGachiTeam.fromIndex(it).titleFa } ?: "مساوی!"
                    Text(
                        text = "برنده: $winTitle",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(0xFF86EFAC),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

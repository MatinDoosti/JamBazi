package com.example.ui.khafashi

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.util.PersianDigits
import com.example.game.khafashi.KhafashiDifficulty
import com.example.game.khafashi.KhafashiMission
import com.example.game.khafashi.KhafashiMissionCatalog
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.motion.GameSfxCue
import com.example.ui.motion.GameSfxSynthesizer
import com.example.ui.theme.KhafashiAmberAccent
import com.example.ui.theme.KhafashiCrimsonMistake
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight
import kotlin.random.Random

private data class SoloKhafashiPracticeState(
    val difficulty: KhafashiDifficulty = KhafashiDifficulty.BACHE_SHODI,
    val level: Int = 1,
    val lives: Int = 3,
    val currentStep: Int = 1,
    val swapA: Int = 4,
    val swapB: Int = 11,
    val activeRules: Map<Int, KhafashiMission> = emptyMap(),
    val showingRuleCard: Boolean = true,
    val newestRule: Pair<Int, KhafashiMission>? = null,
    val statusFa: String = "قانون‌ها را به حافظه بسپار!",
    val finishedWon: Boolean? = null
)

private fun buildPracticeRound(
    difficulty: KhafashiDifficulty,
    level: Int,
    seed: Int
): SoloKhafashiPracticeState {
    val rng = Random(seed + level * 97)
    val numbers = (1..20).shuffled(rng)
    val swapA = numbers[0]
    val swapB = numbers[1]
    val missions = KhafashiMissionCatalog.CATALOG_MISSIONS.shuffled(rng)
    val activeRules = LinkedHashMap<Int, KhafashiMission>()
    val ruleCount = level.coerceAtMost(difficulty.missionCount).coerceAtMost(18)
    for (i in 0 until ruleCount) {
        activeRules[numbers[2 + i]] = missions[i % missions.size]
    }
    val newestKey = activeRules.keys.lastOrNull()
    val newest = newestKey?.let { it to activeRules.getValue(it) }
    return SoloKhafashiPracticeState(
        difficulty = difficulty,
        level = level,
        lives = 3,
        currentStep = 1,
        swapA = swapA,
        swapB = swapB,
        activeRules = activeRules,
        showingRuleCard = true,
        newestRule = newest,
        statusFa = "جابه‌جایی دائمی: ${PersianDigits.format(swapA)} ⇄ ${PersianDigits.format(swapB)}",
        finishedWon = null
    )
}

/**
 * حالت تمرین حافظه تک‌نفره برای بازی «خفاشی» (بدون نیاز به شبکه یا بازیکنان دیگر).
 */
@Composable
fun SoloKhafashiPracticeDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberTabletopHaptics()
    var seed by remember { mutableIntStateOf(101) }
    var difficulty by remember { mutableStateOf(KhafashiDifficulty.BACHE_SHODI) }
    var state by remember(difficulty, seed) { mutableStateOf(buildPracticeRound(difficulty, 1, seed)) }

    val tensionColor = when {
        state.level >= 18 -> KhafashiCrimsonMistake
        state.level >= 14 -> Color(0xFFF97316)
        state.level >= 10 -> KhafashiAmberAccent
        else -> SaffronGold
    }

    fun expectedAction(step: Int): String = when {
        step == state.swapA -> "عدد ${PersianDigits.format(state.swapB)}"
        step == state.swapB -> "عدد ${PersianDigits.format(state.swapA)}"
        state.activeRules.containsKey(step) -> state.activeRules.getValue(step).titleFa
        else -> "عدد ${PersianDigits.format(step)}"
    }

    val options = remember(state.currentStep, state.level, state.swapA, state.swapB, state.showingRuleCard) {
        val correct = expectedAction(state.currentStep)
        val pool = LinkedHashSet<String>()
        pool.add(correct)
        if (state.currentStep != state.swapA && state.currentStep != state.swapB) {
            pool.add("عدد ${PersianDigits.format(state.currentStep)}")
        }
        if (state.activeRules.isNotEmpty()) {
            state.activeRules.values.shuffled(Random(state.currentStep * 31 + state.level)).forEach { m ->
                if (pool.size < 3) pool.add(m.titleFa)
            }
        }
        var fallback = (state.currentStep % 20) + 1
        while (pool.size < 3) {
            pool.add("عدد ${PersianDigits.format(fallback)}")
            fallback = (fallback % 20) + 1
        }
        pool.take(3).shuffled(Random(seed + state.currentStep * 13 + state.level))
    }

    fun onAnswer(choice: String) {
        val correct = expectedAction(state.currentStep)
        if (choice == correct) {
            haptics.lightTap()
            GameSfxSynthesizer.play(GameSfxCue.UI_SOFT_TAP)
            if (state.currentStep >= 20) {
                if (state.level >= difficulty.missionCount) {
                    haptics.celebrationBurst()
                    GameSfxSynthesizer.play(GameSfxCue.VICTORY_FANFARE)
                    state = state.copy(finishedWon = true, statusFa = "آفرین! تمام ${PersianDigits.format(difficulty.missionCount)} سطح را با حافظه‌ات فتح کردی!")
                } else {
                    haptics.accentPulse()
                    GameSfxSynthesizer.play(GameSfxCue.STREAK_UP)
                    val nextRules = buildPracticeRound(difficulty, state.level + 1, seed)
                    state = nextRules.copy(lives = state.lives)
                }
            } else {
                state = state.copy(
                    currentStep = state.currentStep + 1,
                    statusFa = "درست بود! ادامه بده..."
                )
            }
        } else {
            haptics.wrongThud()
            GameSfxSynthesizer.play(GameSfxCue.WRONG_BUZZ)
            val newLives = state.lives - 1
            if (newLives <= 0) {
                state = state.copy(
                    lives = 0,
                    finishedWon = false,
                    statusFa = "پاسخ درست در عدد ${PersianDigits.format(state.currentStep)}: «$correct»"
                )
            } else {
                state = state.copy(
                    lives = newLives,
                    statusFa = "اشتباه! در عدد ${PersianDigits.format(state.currentStep)} باید می‌گفتی: «$correct»"
                )
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF141826),
            border = BorderStroke(1.8.dp, tensionColor),
            modifier = modifier
                .fillMaxWidth(0.92f)
                .widthIn(min = 290.dp, max = 440.dp)
                .testTag("solo_khafashi_practice_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_khafashi_bat_crest),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = "تمرین حافظه خفاشی",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = SaffronGoldLight
                            )
                            Text(
                                text = "سطح ${PersianDigits.format(state.level)} از ${PersianDigits.format(difficulty.missionCount)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "بستن", tint = Color(0xFFCBD5E1))
                    }
                }

                // Difficulty chips
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        KhafashiDifficulty.BACHE_SHODI to "آسان (۶)",
                        KhafashiDifficulty.NAGHI_MAMOOLI to "متوسط (۱۰)",
                        KhafashiDifficulty.MARD_AFKAN to "حرفه‌ای (۱۸)"
                    ).forEach { (diff, label) ->
                        FilterChip(
                            selected = difficulty == diff,
                            onClick = {
                                haptics.lightTap()
                                difficulty = diff
                                seed += 7
                            },
                            label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("kh_solo_diff_${diff.name}")
                        )
                    }
                }

                // Lives row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    repeat(3) { idx ->
                        Icon(
                            imageVector = if (idx < state.lives) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = null,
                            tint = if (idx < state.lives) KhafashiCrimsonMistake else Color(0x5594A3B8),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                val won = state.finishedWon
                val showingRule = state.showingRuleCard
                val step = state.currentStep
                run {
                    when {
                        won != null -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (won) "پیروزی حافظه‌ای!" else "تمرین تمام شد",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (won) Color(0xFF34D399) else KhafashiCrimsonMistake
                                )
                                Text(
                                    text = state.statusFa,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFE2E8F0),
                                    textAlign = TextAlign.Center
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            haptics.accentPulse()
                                            seed += 19
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = Color(0xFF1A1107)),
                                        modifier = Modifier.testTag("kh_solo_retry_btn")
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.size(4.dp))
                                        Text("دوباره", fontWeight = FontWeight.Black)
                                    }
                                    OutlinedButton(onClick = onDismiss) {
                                        Text("بستن")
                                    }
                                }
                            }
                        }

                        showingRule -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFF1E2538),
                                border = BorderStroke(1.2.dp, tensionColor.copy(alpha = 0.7f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Filled.Psychology, contentDescription = null, tint = SaffronGoldLight, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "قانون جدید برای به خاطر سپردن",
                                            fontWeight = FontWeight.Bold,
                                            color = SaffronGoldLight,
                                            fontSize = 13.sp
                                        )
                                    }
                                    Text(
                                        text = "جابه‌جایی دائمی: ${PersianDigits.format(state.swapA)} ⇄ ${PersianDigits.format(state.swapB)}",
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF7DD3FC),
                                        fontSize = 13.sp
                                    )
                                    state.newestRule?.let { (num, mission) ->
                                        Text(
                                            text = "روی عدد ${PersianDigits.format(num)}: «${mission.titleFa}»",
                                            fontWeight = FontWeight.Black,
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Button(
                                        onClick = {
                                            haptics.accentPulse()
                                            GameSfxSynthesizer.play(GameSfxCue.CARD_FLIP)
                                            state = state.copy(showingRuleCard = false)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = Color(0xFF1A1107)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("kh_solo_start_counting_btn")
                                    ) {
                                        Text("به خاطر سپردم — شروع شمارش!", fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                        }

                        else -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "نوبت عدد ${PersianDigits.format(step)}",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Black,
                                    color = SaffronGoldLight
                                )
                                Text(
                                    text = state.statusFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1),
                                    textAlign = TextAlign.Center
                                )
                                options.forEachIndexed { idx, opt ->
                                    Button(
                                        onClick = { onAnswer(opt) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF26314A),
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("kh_solo_option_$idx")
                                    ) {
                                        Text(opt, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

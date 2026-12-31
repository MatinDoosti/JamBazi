package com.example.ui.takhtehgachi

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.util.PersianDigits
import com.example.game.takhtehgachi.TakhtehGachiBoardTheme
import com.example.game.takhtehgachi.TakhtehGachiCategory
import com.example.game.takhtehgachi.TakhtehGachiConfig
import com.example.game.takhtehgachi.TakhtehGachiMode

/**
 * شیت تنظیمات «تخته گچی» با چیپ‌های آماده سریع / کلاسیک / حرفه‌ای،
 * انتخاب حالت تیمی/انفرادی، تم تخته سبز/مشکی، فیلتر دسته‌ها و واژگان دلخواه.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TakhtehGachiSettingsSheet(
    initialConfig: TakhtehGachiConfig,
    onDismiss: () -> Unit,
    onSave: (TakhtehGachiConfig) -> Unit
) {
    var mode by remember { mutableStateOf(initialConfig.mode) }
    var durationSec by remember { mutableIntStateOf(initialConfig.drawDurationSec) }
    var turnsPerPlayer by remember { mutableIntStateOf(initialConfig.turnsPerPlayer) }
    var boardTheme by remember { mutableStateOf(initialConfig.boardTheme) }
    var earlyHint60s by remember { mutableStateOf(initialConfig.earlyHint60s) }
    var cheatPenalty by remember { mutableStateOf(initialConfig.cheatPenaltyMinusOne) }
    var enabledCategories by remember { mutableStateOf(initialConfig.enabledCategories) }
    var customWordsText by remember { mutableStateOf(initialConfig.customWords.joinToString("\n")) }

    val presetHint = when {
        durationSec == 60 && turnsPerPlayer == 1 -> "سریع: ۶۰ ثانیه، ۱ نوبت هر نفر و راهنمای ۶۰ ثانیه"
        durationSec == 120 && turnsPerPlayer == 3 -> "حرفه‌ای: ۱۲۰ ثانیه، ۳ نوبت، تخته مشکی و جریمه ۱- تقلب"
        else -> "کلاسیک: ۹۰ ثانیه، ۲ نوبت هر نفر و تخته سبز با سرقت ۱۰ ثانیه"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF211B16),
        contentColor = Color(0xFFF7EFE1)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "تنظیمات تخته گچی",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFDE68A)
            )

            // Built-in Quick / Classic / Pro chips
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PresetChip(
                    label = "سریع",
                    selected = durationSec == 60 && turnsPerPlayer == 1,
                    modifier = Modifier.weight(1f)
                ) {
                    durationSec = 60; turnsPerPlayer = 1; earlyHint60s = true; cheatPenalty = false
                }
                PresetChip(
                    label = "کلاسیک",
                    selected = durationSec == 90 && turnsPerPlayer == 2,
                    modifier = Modifier.weight(1f)
                ) {
                    durationSec = 90; turnsPerPlayer = 2; boardTheme = TakhtehGachiBoardTheme.GREEN
                    earlyHint60s = false; cheatPenalty = false
                }
                PresetChip(
                    label = "حرفه‌ای",
                    selected = durationSec == 120 && turnsPerPlayer == 3,
                    modifier = Modifier.weight(1f)
                ) {
                    durationSec = 120; turnsPerPlayer = 3; boardTheme = TakhtehGachiBoardTheme.BLACK
                    earlyHint60s = false; cheatPenalty = true
                }
            }
            Text(
                text = presetHint,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD6C7B2)
            )

            SectionLabel("حالت بازی")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TakhtehGachiMode.entries.forEach { option ->
                    val active = mode == option
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) Color(0xFF234B34) else Color(0xFF2C251F))
                            .border(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) Color(0xFF86EFAC) else Color(0x33FFFFFF),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { mode = option }
                            .padding(12.dp)
                    ) {
                        Text(
                            text = option.titleFa,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (active) Color(0xFFBBF7D0) else Color(0xFFF7EFE1)
                        )
                        Text(
                            text = option.subtitleFa,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD6C7B2)
                        )
                    }
                }
            }

            SectionLabel("پوسته تخته")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TakhtehGachiBoardTheme.entries.forEach { theme ->
                    PresetChip(
                        label = theme.titleFa,
                        selected = boardTheme == theme,
                        modifier = Modifier.weight(1f)
                    ) { boardTheme = theme }
                }
            }

            SectionLabel("زمان نقاشی و تعداد نوبت")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(60, 90, 120).forEach { sec ->
                    PresetChip(
                        label = "${PersianDigits.format(sec)} ثانیه",
                        selected = durationSec == sec,
                        modifier = Modifier.weight(1f)
                    ) { durationSec = sec }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 2, 3).forEach { turns ->
                    PresetChip(
                        label = "${PersianDigits.format(turns)} نوبت / نفر",
                        selected = turnsPerPlayer == turns,
                        modifier = Modifier.weight(1f)
                    ) { turnsPerPlayer = turns }
                }
            }

            ToggleRow("راهنمای زودهنگام در ثانیه ۶۰", earlyHint60s) { earlyHint60s = it }
            ToggleRow("جریمه ۱- برای نقاش در ابطال تقلب", cheatPenalty) { cheatPenalty = it }

            SectionLabel("دسته‌بندی‌های فعال")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TakhtehGachiCategory.BUILT_IN.forEach { cat ->
                    val on = cat in enabledCategories
                    Text(
                        text = cat.titleFa,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (on) Color(0xFF1A140D) else Color(0xFFD6C7B2),
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (on) Color(0xFFFDE68A) else Color(0x28FFFFFF))
                            .clickable {
                                enabledCategories = if (on && enabledCategories.size > 1) {
                                    enabledCategories - cat
                                } else {
                                    enabledCategories + cat
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            SectionLabel("واژگان دلخواه (هر خط یک واژه، حداکثر ۱۰۰)")
            OutlinedTextField(
                value = customWordsText,
                onValueChange = { customWordsText = it },
                placeholder = { Text("مثلاً: قهوه جوش، کشتی نوح، ...") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4
            )

            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    val parsedCustom = TakhtehGachiConfig.parseCustomWords(customWordsText)
                    onSave(
                        TakhtehGachiConfig(
                            mode = mode,
                            drawDurationSec = durationSec,
                            turnsPerPlayer = turnsPerPlayer,
                            boardTheme = boardTheme,
                            earlyHint60s = earlyHint60s,
                            cheatPenaltyMinusOne = cheatPenalty,
                            enabledCategories = enabledCategories.ifEmpty { TakhtehGachiCategory.BUILT_IN.toSet() },
                            customWords = parsedCustom
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D4F)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "ذخیره و اعمال تنظیمات",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = Color(0xFFF59E0B)
    )
}

@Composable
private fun PresetChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = if (selected) Color(0xFF1E160D) else Color(0xFFF7EFE1),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color(0xFFF59E0B) else Color(0xFF2E2620))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        maxLines = 1
    )
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF2C251F))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFF7EFE1))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

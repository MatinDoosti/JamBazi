package com.example.ui.dastehjoor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.gameapi.BuiltInPresetResolver
import com.example.core.gameapi.GamePresetTier
import com.example.core.util.PersianDigits
import com.example.game.dastehjoor.DastehJoorCategory
import com.example.game.dastehjoor.DastehJoorCategoryCatalog
import com.example.game.dastehjoor.DastehJoorConfig
import com.example.game.dastehjoor.DastehJoorConstants
import com.example.game.dastehjoor.DastehJoorGamePlugin
import com.example.game.dastehjoor.DastehJoorMode
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight

/**
 * شیت تنظیمات اختصاصی «دسته‌جور» با سبک چوب گردو / برنج / زمرد:
 * - پیش‌تنظیم‌های آماده «سریع / کلاسیک / حرفه‌ای» با راهنمای تک‌خطی
 * - انتخاب حالت نوبتی / هم‌زمان، بلوف، جایزه فریب بلوف، تایمر و تعداد دور
 * - انتخاب دسته‌های داخلی و سازنده دسته سفارشی (تا ۸ دسته × ۴ کارت فارسی)
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DastehJoorSettingsSheet(
    initialConfig: DastehJoorConfig,
    playerCount: Int = DastehJoorConstants.DEFAULT_TOTAL_PLAYERS,
    onApply: (DastehJoorConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var config by remember(initialConfig) { mutableStateOf(initialConfig) }
    val presets = remember { BuiltInPresetResolver.resolveFor(DastehJoorGamePlugin()) }
    val activeTier = remember(config) {
        BuiltInPresetResolver.detectActiveTier(config.toRawConfigMap(), presets)
    }

    var showCreator by remember { mutableStateOf(false) }
    var customTitle by remember { mutableStateOf("") }
    var item0 by remember { mutableStateOf("") }
    var item1 by remember { mutableStateOf("") }
    var item2 by remember { mutableStateOf("") }
    var item3 by remember { mutableStateOf("") }
    var creatorError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0A2920),
        contentColor = Color(0xFFFFFBEB),
        modifier = Modifier.testTag("dasteh_joor_settings_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "تنظیمات بازی «دسته‌جور»",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = SaffronGoldLight
            )

            // پیش‌تنظیم‌های آماده سریع / کلاسیک / حرفه‌ای
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { preset ->
                    val selected = activeTier == preset.tier
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                val merged = config.toRawConfigMap() + preset.configOverrides
                                DastehJoorConfig.fromRawConfigMap(merged).onSuccess { config = it }
                            }
                            .testTag("dj_preset_${preset.tier.name}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) SaffronGold else Color(0xFF134033),
                        border = BorderStroke(1.dp, if (selected) Color(0xFFFFFBEB) else Color.White.copy(alpha = 0.18f))
                    ) {
                        Text(
                            text = preset.labelFa,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black,
                            color = if (selected) Color(0xFF1F1606) else Color(0xFFFFFBEB),
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
                        )
                    }
                }
            }
            val activeHint = presets.firstOrNull { it.tier == (activeTier ?: GamePresetTier.CLASSIC) }?.hintFa
            if (activeHint != null) {
                Text(
                    text = activeHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD1FAE5)
                )
            }

            // حالت پاس
            Text("حالت پاس کارت:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DastehJoorMode.entries.forEach { mode ->
                    val selected = config.mode == mode
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { config = config.copy(mode = mode) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) Color(0xFF14532D) else Color(0xFF0D3328),
                        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) SaffronGold else Color.White.copy(alpha = 0.15f))
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(mode.titleFa, fontWeight = FontWeight.Bold, color = Color(0xFFFFFBEB))
                            Text(mode.subtitleFa, style = MaterialTheme.typography.labelSmall, color = Color(0xFFA7F3D0))
                        }
                    }
                }
            }

            // بلوف
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("حالت بلوف («دست!» دروغی)", fontWeight = FontWeight.Bold)
                    Text(
                        "هر کس فریب بخورد ۱-؛ اگر کسی نزند بلوف‌زن ۱-",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFA7F3D0)
                    )
                }
                Switch(
                    checked = config.bluffEnabled,
                    onCheckedChange = { config = config.copy(bluffEnabled = it) }
                )
            }

            if (config.bluffEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("پاداش +۱ برای فریب دادن دیگران", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = config.bluffBonusForFooling,
                        onCheckedChange = { config = config.copy(bluffBonusForFooling = it) }
                    )
                }
            }

            // تایمر و تعداد دور
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("تایمر پاس:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(8, 10, 15).forEach { sec ->
                            val sel = config.turnTimerSec == sec
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { config = config.copy(turnTimerSec = sec) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) SaffronGold else Color(0xFF134033)
                            ) {
                                Text(
                                    text = "${PersianDigits.format(sec)}ث",
                                    fontWeight = FontWeight.Black,
                                    color = if (sel) Color(0xFF1F1606) else Color(0xFFFFFBEB),
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                                )
                            }
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("تعداد دور:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(3, 5, 7).forEach { r ->
                            val sel = config.totalRounds == r
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { config = config.copy(totalRounds = r) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) SaffronGold else Color(0xFF134033)
                            ) {
                                Text(
                                    text = PersianDigits.format(r),
                                    fontWeight = FontWeight.Black,
                                    color = if (sel) Color(0xFF1F1606) else Color(0xFFFFFBEB),
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // سازنده دسته‌های سفارشی
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "دسته‌های بازی (${PersianDigits.format(DastehJoorCategoryCatalog.allAvailableCategories(config).size)} دسته)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = { showCreator = !showCreator }) {
                    Text(
                        text = if (showCreator) "بستن سازنده" else "+ دسته سفارشی",
                        color = SaffronGoldLight,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (showCreator) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF123B30),
                    border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customTitle,
                            onValueChange = { customTitle = it; creatorError = null },
                            label = { Text("نام دسته (مثلاً: خوانندگان)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(item0, { item0 = it; creatorError = null }, label = { Text("کارت ۱") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(item1, { item1 = it; creatorError = null }, label = { Text("کارت ۲") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(item2, { item2 = it; creatorError = null }, label = { Text("کارت ۳") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(item3, { item3 = it; creatorError = null }, label = { Text("کارت ۴") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        if (creatorError != null) {
                            Text(creatorError!!, color = Color(0xFFFCA5A5), style = MaterialTheme.typography.bodySmall)
                        }
                        Button(
                            onClick = {
                                val res = DastehJoorCategoryCatalog.validateCustomCategory(
                                    titleFa = customTitle,
                                    itemsFa = listOf(item0, item1, item2, item3),
                                    existingCategories = DastehJoorCategoryCatalog.allAvailableCategories(config)
                                )
                                res.onSuccess { cat ->
                                    config = config.copy(customCategories = config.customCategories + cat)
                                    customTitle = ""; item0 = ""; item1 = ""; item2 = ""; item3 = ""
                                    showCreator = false
                                }.onFailure { err ->
                                    creatorError = err.message
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = Color(0xFF1F1606))
                        ) {
                            Text("ذخیره دسته", fontWeight = FontWeight.Black)
                        }
                    }
                }
            }

            // نمایش دسته‌های سفارشی افزوده‌شده
            if (config.customCategories.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    config.customCategories.forEach { cat ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(cat.colorHex or 0xFF000000L).copy(alpha = 0.85f),
                            modifier = Modifier.clickable {
                                config = config.copy(
                                    customCategories = config.customCategories.filterNot { it.id == cat.id },
                                    enabledCategoryIds = config.enabledCategoryIds.filterNot { it == cat.id }
                                )
                            }
                        ) {
                            Text(
                                text = "${cat.titleFa} ×",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // دکمه تأیید
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "حداقل ${PersianDigits.format(playerCount)} دسته برای شروع انتخاب می‌شود.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFA7F3D0)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("انصراف", color = Color(0xFFD1FAE5))
                }
                Button(
                    onClick = { onApply(config) },
                    modifier = Modifier.weight(2f),
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = Color(0xFF1F1606))
                ) {
                    Text("اعمال تنظیمات", fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

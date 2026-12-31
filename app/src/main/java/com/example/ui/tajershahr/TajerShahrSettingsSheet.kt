package com.example.ui.tajershahr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.gameapi.BuiltInGamePreset
import com.example.core.gameapi.GamePresetTier
import com.example.core.util.PersianDigits
import com.example.domain.model.SavedGameConfigPreset
import com.example.game.tajershahr.TajerRulesConfig
import com.example.game.tajershahr.TajerShahrConstants
import com.example.ui.components.GameConfigPresetsCard
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight

internal val TAJER_SHAHR_BUILT_IN_PRESETS: List<BuiltInGamePreset> = listOf(
    BuiltInGamePreset(
        tier = GamePresetTier.QUICK,
        labelFa = "سریع",
        hintFa = "۱۲ دور برق‌آسا با سرمایه اولیه ۱۵۰۰ و پاداش عبور ۲۵۰",
        configOverrides = mapOf(
            TajerShahrConstants.KEY_STARTING_CASH to "1500",
            TajerShahrConstants.KEY_MAX_ROUNDS to "12",
            TajerShahrConstants.KEY_GO_SALARY to "250"
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.CLASSIC,
        labelFa = "کلاسیک",
        hintFa = "۲۰ دور متعادل با سرمایه ۱۵۰۰ و پاداش عبور ۲۰۰",
        configOverrides = mapOf(
            TajerShahrConstants.KEY_STARTING_CASH to "1500",
            TajerShahrConstants.KEY_MAX_ROUNDS to "20",
            TajerShahrConstants.KEY_GO_SALARY to "200"
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.PRO,
        labelFa = "حرفه‌ای",
        hintFa = "تا آخرین تاجر بدون سقف دور، سرمایه ۲۰۰۰ و پاداش عبور ۳۰۰",
        configOverrides = mapOf(
            TajerShahrConstants.KEY_STARTING_CASH to "2000",
            TajerShahrConstants.KEY_MAX_ROUNDS to "0",
            TajerShahrConstants.KEY_GO_SALARY to "300"
        )
    )
)

internal fun TajerRulesConfig.matchingBuiltInTier(): GamePresetTier? = when {
    maxRounds == 12 && startingCash == 1500 && goSalary == 250 -> GamePresetTier.QUICK
    maxRounds == 20 && startingCash == 1500 && goSalary == 200 -> GamePresetTier.CLASSIC
    maxRounds == 0 && startingCash == 2000 && goSalary == 300 -> GamePresetTier.PRO
    else -> null
}

/**
 * شیت تنظیمات اختصاصی بازی «تاجرشهر / مونوپولی» با چیپ‌های آماده سریع / کلاسیک / حرفه‌ای
 * و کنترل دقیق سرمایه اولیه، سقف دورها و حقوق عبور از خانه شروع.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TajerShahrSettingsSheet(
    currentConfig: TajerRulesConfig,
    savedPresets: List<SavedGameConfigPreset> = emptyList(),
    onSavePreset: ((String, TajerRulesConfig) -> Unit)? = null,
    onDeletePreset: ((Long) -> Unit)? = null,
    onApply: (TajerRulesConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberTabletopHaptics()
    var startingCash by remember(currentConfig) { mutableIntStateOf(currentConfig.startingCash) }
    var maxRounds by remember(currentConfig) { mutableIntStateOf(currentConfig.maxRounds) }
    var goSalary by remember(currentConfig) { mutableIntStateOf(currentConfig.goSalary) }

    val draftConfig = remember(startingCash, maxRounds, goSalary) {
        TajerRulesConfig(
            startingCash = startingCash,
            maxRounds = maxRounds,
            goSalary = goSalary
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF1F160E),
        contentColor = Color(0xFFFFF8E8),
        modifier = Modifier.testTag("tajer_shahr_settings_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalance,
                        contentDescription = null,
                        tint = SaffronGoldLight,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "تنظیمات مونوپولی (تاجرشهر)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = SaffronGoldLight
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("tajer_shahr_settings_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "بستن",
                        tint = Color(0xFFFFF4D6)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GameConfigPresetsCard(
                    presets = savedPresets,
                    builtInPresets = TAJER_SHAHR_BUILT_IN_PRESETS,
                    selectedBuiltInTier = draftConfig.matchingBuiltInTier(),
                    onApplyBuiltInPreset = { preset ->
                        haptics.lightTap()
                        TajerRulesConfig.fromRawConfigMap(preset.configOverrides)
                            .getOrNull()
                            ?.let {
                                startingCash = it.startingCash
                                maxRounds = it.maxRounds
                                goSalary = it.goSalary
                            }
                    },
                    onApplyPreset = { preset ->
                        haptics.lightTap()
                        TajerRulesConfig.fromRawConfigMap(preset.entries)
                            .getOrNull()
                            ?.let {
                                startingCash = it.startingCash
                                maxRounds = it.maxRounds
                                goSalary = it.goSalary
                            }
                    },
                    onSavePreset = { name -> onSavePreset?.invoke(name, draftConfig) },
                    onDeletePreset = { id -> onDeletePreset?.invoke(id) }
                )

                TajerChipSelectorGroup(
                    titleFa = "سرمایه اولیه هر تاجر",
                    options = listOf(1000, 1500, 2000, 2500, 3000),
                    selected = startingCash,
                    labelFor = { "${PersianDigits.toPersianDigits(it.toString())} سکه" },
                    tagPrefix = "tajer_cash_",
                    onSelect = {
                        haptics.lightTap()
                        startingCash = it
                    }
                )

                TajerChipSelectorGroup(
                    titleFa = "سقف دورهای بازی",
                    options = listOf(12, 16, 20, 30, 0),
                    selected = maxRounds,
                    labelFor = { if (it == 0) "نامحدود" else "${PersianDigits.toPersianDigits(it.toString())} دور" },
                    tagPrefix = "tajer_rounds_",
                    onSelect = {
                        haptics.lightTap()
                        maxRounds = it
                    }
                )

                TajerChipSelectorGroup(
                    titleFa = "پاداش عبور از خانه شروع",
                    options = listOf(150, 200, 250, 300, 400),
                    selected = goSalary,
                    labelFor = { "${PersianDigits.toPersianDigits(it.toString())} سکه" },
                    tagPrefix = "tajer_go_",
                    onSelect = {
                        haptics.lightTap()
                        goSalary = it
                    }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    haptics.accentPulse()
                    onApply(draftConfig)
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("tajer_shahr_settings_apply_button")
            ) {
                Text(
                    text = "ذخیره و اعمال تنظیمات",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
private fun TajerChipSelectorGroup(
    titleFa: String,
    options: List<Int>,
    selected: Int,
    labelFor: (Int) -> String,
    tagPrefix: String,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = titleFa,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = SaffronGoldLight
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { value ->
                val isSelected = selected == value
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) Color(0xFF3A2814) else Color(0xFF281E15),
                    border = BorderStroke(
                        width = if (isSelected) 1.4.dp else 0.8.dp,
                        color = if (isSelected) SaffronGold else Color(0x33FDE68A)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelect(value) }
                        .testTag("$tagPrefix$value")
                ) {
                    Text(
                        text = labelFor(value),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Black else FontWeight.Medium,
                        color = if (isSelected) SaffronGoldLight else Color(0xFFE5D7C1),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }
}

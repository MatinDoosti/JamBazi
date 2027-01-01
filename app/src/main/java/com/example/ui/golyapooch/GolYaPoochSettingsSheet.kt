package com.example.ui.golyapooch

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableStateOf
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
import com.example.domain.model.SavedGameConfigPreset
import com.example.game.golyapooch.GolYaPoochConstants
import com.example.game.golyapooch.GolYaPoochRulesConfig
import com.example.game.golyapooch.GolYaPoochVariant
import com.example.ui.components.GameConfigPresetsCard
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight

internal val GOL_YA_POOCH_BUILT_IN_PRESETS: List<BuiltInGamePreset> = listOf(
    BuiltInGamePreset(
        tier = GamePresetTier.QUICK,
        labelFa = "سریع",
        hintFa = "دوئل کلاسیک ۲ نفره تا ۴ امتیاز — هیجانی و جمع‌وجور",
        configOverrides = mapOf(
            GolYaPoochConstants.KEY_VARIANT to GolYaPoochVariant.CLASSIC_DUEL_4.wireCode,
            GolYaPoochConstants.KEY_TEAM_SIZE to "2"
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.CLASSIC,
        labelFa = "کلاسیک",
        hintFa = "تیمی اصیل ایرانی ۲×۲ با پوچ‌کنی و قانون شاه‌گُل تا ۷ امتیاز",
        configOverrides = mapOf(
            GolYaPoochConstants.KEY_VARIANT to GolYaPoochVariant.IRANIAN_TEAM_PARTY.wireCode,
            GolYaPoochConstants.KEY_TEAM_SIZE to "2"
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.PRO,
        labelFa = "حرفه‌ای",
        hintFa = "تیمی ۳×۳ (۶ بازیکن) با پوچ‌کنی کامل و شاه‌گُل تا ۷ امتیاز",
        configOverrides = mapOf(
            GolYaPoochConstants.KEY_VARIANT to GolYaPoochVariant.IRANIAN_TEAM_PARTY.wireCode,
            GolYaPoochConstants.KEY_TEAM_SIZE to "3"
        )
    )
)

internal fun GolYaPoochRulesConfig.matchingBuiltInTier(): GamePresetTier? = when {
    variant == GolYaPoochVariant.CLASSIC_DUEL_4 -> GamePresetTier.QUICK
    variant == GolYaPoochVariant.IRANIAN_TEAM_PARTY && sanitizedTeamSize == 2 -> GamePresetTier.CLASSIC
    variant == GolYaPoochVariant.IRANIAN_TEAM_PARTY && sanitizedTeamSize == 3 -> GamePresetTier.PRO
    else -> null
}

/**
 * شیت تنظیمات اختصاصی بازی «گل یا پوچ» با پیش‌تنظیم‌های سریع / کلاسیک / حرفه‌ای،
 * انتخاب گونه دوئل یا تیمی اصیل ایرانی و تعداد نفرات هر تیم (۲×۲ یا ۳×۳).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GolYaPoochSettingsSheet(
    currentConfig: GolYaPoochRulesConfig,
    savedPresets: List<SavedGameConfigPreset> = emptyList(),
    onSavePreset: ((String, GolYaPoochRulesConfig) -> Unit)? = null,
    onDeletePreset: ((Long) -> Unit)? = null,
    onApply: (GolYaPoochRulesConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberTabletopHaptics()
    var variant by remember(currentConfig) { mutableStateOf(currentConfig.variant) }
    var teamSize by remember(currentConfig) { mutableIntStateOf(currentConfig.sanitizedTeamSize) }

    val draftConfig = remember(variant, teamSize) {
        GolYaPoochRulesConfig(variant = variant, teamSize = teamSize)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF1F120D),
        contentColor = Color(0xFFF6EFE5),
        modifier = Modifier.testTag("golyapooch_settings_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .navigationBarsPadding()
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
                        imageVector = Icons.Filled.Flare,
                        contentDescription = null,
                        tint = SaffronGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "تنظیمات گل یا پوچ",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = SaffronGoldLight
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "بستن",
                        tint = Color(0xFFD6C7BC)
                    )
                }
            }

            GameConfigPresetsCard(
                presets = savedPresets,
                builtInPresets = GOL_YA_POOCH_BUILT_IN_PRESETS,
                selectedBuiltInTier = draftConfig.matchingBuiltInTier(),
                onApplyBuiltInPreset = { preset ->
                    haptics.lightTap()
                    val parsed = GolYaPoochRulesConfig.fromRawConfigMap(preset.configOverrides).getOrNull()
                    if (parsed != null) {
                        variant = parsed.variant
                        teamSize = parsed.sanitizedTeamSize
                    }
                },
                onApplyPreset = { preset ->
                    haptics.lightTap()
                    val parsed = GolYaPoochRulesConfig.fromRawConfigMap(preset.entries).getOrNull()
                    if (parsed != null) {
                        variant = parsed.variant
                        teamSize = parsed.sanitizedTeamSize
                    }
                },
                onSavePreset = { name -> onSavePreset?.invoke(name, draftConfig) },
                onDeletePreset = { id -> onDeletePreset?.invoke(id) }
            )

            Text(
                text = "گونه بازی",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = SaffronGoldLight
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GolYaPoochVariant.entries.forEach { option ->
                    val selected = variant == option
                    Surface(
                        onClick = {
                            haptics.lightTap()
                            variant = option
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) Color(0xFF3E2417) else Color(0xFF160D09),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) SaffronGold else Color(0x44C8A27A)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("golyapooch_variant_${option.name}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = option.titleFa,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (selected) SaffronGoldLight else Color(0xFFF3EAE4)
                                )
                                Text(
                                    text = option.subtitleFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBB8AA)
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = SaffronGold,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (variant.isTeamMode) {
                Text(
                    text = "تعداد بازیکنان هر تیم",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = SaffronGoldLight
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(2 to "۲×۲ (۴ نفر)", 3 to "۳×۳ (۶ نفر)").forEach { (sizeVal, label) ->
                        val isSelected = teamSize == sizeVal
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                haptics.lightTap()
                                teamSize = sizeVal
                            },
                            label = {
                                Text(
                                    text = label,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SaffronGold,
                                selectedLabelColor = Color(0xFF1E130B)
                            ),
                            modifier = Modifier.testTag("golyapooch_team_size_$sizeVal")
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = {
                    haptics.accentPulse()
                    onApply(draftConfig)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF0F766E),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("golyapooch_settings_apply")
            ) {
                Text(
                    text = "ذخیره و اعمال در اتاق",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

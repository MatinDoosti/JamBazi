package com.example.ui.kahroba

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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Diamond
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
import com.example.game.kahroba.KahrobaConstants
import com.example.game.kahroba.KahrobaRulesConfig
import com.example.game.kahroba.KahrobaVariant
import com.example.ui.components.GameConfigPresetsCard
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight

internal val KAHROBA_BUILT_IN_PRESETS: List<BuiltInGamePreset> = listOf(
    BuiltInGamePreset(
        tier = GamePresetTier.QUICK,
        labelFa = "سریع",
        hintFa = "هدف ۱۲ امتیاز برای دورهمی‌های کوتاه و پرسرعت",
        configOverrides = mapOf(KahrobaConstants.KEY_VARIANT to KahrobaVariant.QUICK_12.wireCode)
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.CLASSIC,
        labelFa = "کلاسیک",
        hintFa = "قوانین استاندارد ۱۵ امتیازی با حضور اشراف‌زادگان",
        configOverrides = mapOf(KahrobaConstants.KEY_VARIANT to KahrobaVariant.CLASSIC_15.wireCode)
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.PRO,
        labelFa = "حرفه‌ای",
        hintFa = "استراتژی عمیق ۱۸ امتیازی و رقابت سنگین موتورسازی",
        configOverrides = mapOf(KahrobaConstants.KEY_VARIANT to KahrobaVariant.GRAND_18.wireCode)
    )
)

internal fun KahrobaRulesConfig.matchingBuiltInTier(): GamePresetTier? = when (variant) {
    KahrobaVariant.QUICK_12 -> GamePresetTier.QUICK
    KahrobaVariant.CLASSIC_15 -> GamePresetTier.CLASSIC
    KahrobaVariant.GRAND_18 -> GamePresetTier.PRO
    else -> null
}

/**
 * شیت تنظیمات اختصاصی بازی «کهربا» (Kahroba) با پیش‌تنظیم‌های آماده سریع / کلاسیک / حرفه‌ای
 * و انتخاب تمامی ۵ گونه شامل «شهرهای کهربا» و «تخلیه کامل میز».
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KahrobaSettingsSheet(
    currentConfig: KahrobaRulesConfig,
    savedPresets: List<SavedGameConfigPreset> = emptyList(),
    onSavePreset: ((String, KahrobaRulesConfig) -> Unit)? = null,
    onDeletePreset: ((Long) -> Unit)? = null,
    onApply: (KahrobaRulesConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberTabletopHaptics()
    var selectedVariant by remember(currentConfig) { mutableStateOf(currentConfig.variant) }
    val draftConfig = remember(selectedVariant) { KahrobaRulesConfig(variant = selectedVariant) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF1A1410),
        contentColor = Color(0xFFFFF8E8),
        modifier = Modifier.testTag("kahroba_settings_sheet")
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
                        imageVector = Icons.Filled.Diamond,
                        contentDescription = null,
                        tint = SaffronGoldLight,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "تنظیمات بازی کهربا",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = SaffronGoldLight
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("kahroba_settings_close")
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GameConfigPresetsCard(
                    presets = savedPresets,
                    builtInPresets = KAHROBA_BUILT_IN_PRESETS,
                    selectedBuiltInTier = draftConfig.matchingBuiltInTier(),
                    onApplyBuiltInPreset = { preset ->
                        haptics.lightTap()
                        KahrobaRulesConfig.fromRawConfigMap(preset.configOverrides)
                            .getOrNull()
                            ?.let { selectedVariant = it.variant }
                    },
                    onApplyPreset = { preset ->
                        haptics.lightTap()
                        KahrobaRulesConfig.fromRawConfigMap(preset.entries)
                            .getOrNull()
                            ?.let { selectedVariant = it.variant }
                    },
                    onSavePreset = { name ->
                        onSavePreset?.invoke(name, draftConfig)
                    },
                    onDeletePreset = { id ->
                        onDeletePreset?.invoke(id)
                    }
                )

                Text(
                    text = "انتخاب گونه بازی",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = SaffronGoldLight,
                    modifier = Modifier.padding(top = 4.dp)
                )

                KahrobaVariant.DISPLAY_ORDER.forEach { variant ->
                    val isSelected = selectedVariant == variant
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) Color(0xFF2D2315) else Color(0xFF221A14),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 0.8.dp,
                            color = if (isSelected) SaffronGold else Color(0x33FDE68A)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptics.lightTap()
                                selectedVariant = variant
                            }
                            .testTag("kahroba_variant_${variant.wireCode}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = variant.titleFa,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) SaffronGoldLight else Color(0xFFFFF8E8)
                                )
                                Text(
                                    text = variant.subtitleFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD6C7AE)
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "انتخاب‌شده",
                                    tint = SaffronGold,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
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
                    .testTag("kahroba_settings_apply_button")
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

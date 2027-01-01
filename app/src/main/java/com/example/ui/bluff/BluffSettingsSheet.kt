package com.example.ui.bluff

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
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.game.bluff.BluffConstants
import com.example.game.bluff.BluffRulesConfig
import com.example.game.bluff.BluffVariant
import com.example.ui.components.GameConfigPresetsCard
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight

internal val BLUFF_BUILT_IN_PRESETS: List<BuiltInGamePreset> = listOf(
    BuiltInGamePreset(
        tier = GamePresetTier.QUICK,
        labelFa = "سریع",
        hintFa = "دسته ۳۲ کارتی (۷ تا آس) برای بازی پرتنش و کوتاه‌تر",
        configOverrides = mapOf(
            BluffConstants.KEY_VARIANT to BluffVariant.FAST_32_DECK.wireCode
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.CLASSIC,
        labelFa = "کلاسیک",
        hintFa = "بلوف اصیل ایرانی ۵۲ کارتی با شروع آزاد و امکان پاس",
        configOverrides = mapOf(
            BluffConstants.KEY_VARIANT to BluffVariant.CLASSIC_IRANIAN.wireCode
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.PRO,
        labelFa = "حرفه‌ای",
        hintFa = "صعودی پشت‌سرهم (آس تا شاه) بدون پاس — هر نوبت باید کارت بازی کنی!",
        configOverrides = mapOf(
            BluffConstants.KEY_VARIANT to BluffVariant.ASCENDING_SEQUENCE.wireCode
        )
    )
)

internal fun BluffRulesConfig.matchingBuiltInTier(): GamePresetTier? = when (variant) {
    BluffVariant.FAST_32_DECK -> GamePresetTier.QUICK
    BluffVariant.CLASSIC_IRANIAN -> GamePresetTier.CLASSIC
    BluffVariant.ASCENDING_SEQUENCE -> GamePresetTier.PRO
}

/**
 * شیت تنظیمات اختصاصی بازی «بلوف» با پیش‌تنظیم‌های سریع / کلاسیک / حرفه‌ای
 * و انتخاب گونه بازی (سریع ۳۲ کارتی، کلاسیک ایرانی، صعودی پشت‌سرهم).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BluffSettingsSheet(
    currentConfig: BluffRulesConfig,
    savedPresets: List<SavedGameConfigPreset> = emptyList(),
    onSavePreset: ((String, BluffRulesConfig) -> Unit)? = null,
    onDeletePreset: ((Long) -> Unit)? = null,
    onApply: (BluffRulesConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberTabletopHaptics()
    var variant by remember(currentConfig) { mutableStateOf(currentConfig.variant) }

    val draftConfig = remember(variant) { BluffRulesConfig(variant = variant) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF230E15),
        contentColor = Color(0xFFF6EFE7),
        modifier = Modifier.testTag("bluff_settings_sheet")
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
                        imageVector = Icons.Filled.Layers,
                        contentDescription = null,
                        tint = SaffronGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "تنظیمات بازی بلوف",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = SaffronGoldLight
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "بستن",
                        tint = Color(0xFFD6C7C2)
                    )
                }
            }

            GameConfigPresetsCard(
                presets = savedPresets,
                builtInPresets = BLUFF_BUILT_IN_PRESETS,
                selectedBuiltInTier = draftConfig.matchingBuiltInTier(),
                onApplyBuiltInPreset = { preset ->
                    haptics.lightTap()
                    val parsed = BluffRulesConfig.fromRawConfigMap(preset.configOverrides).getOrNull()
                    if (parsed != null) variant = parsed.variant
                },
                onApplyPreset = { preset ->
                    haptics.lightTap()
                    val parsed = BluffRulesConfig.fromRawConfigMap(preset.entries).getOrNull()
                    if (parsed != null) variant = parsed.variant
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
                BluffVariant.entries.forEach { option ->
                    val selected = variant == option
                    Surface(
                        onClick = {
                            haptics.lightTap()
                            variant = option
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) Color(0xFF4A1826) else Color(0xFF1A0B10),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) SaffronGold else Color(0x44C8A27A)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bluff_variant_${option.name}")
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
                                    color = Color(0xFFCBB6B0)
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

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = {
                    haptics.accentPulse()
                    onApply(draftConfig)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF059669),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("bluff_settings_apply")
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

package com.example.ui.battleship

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
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.example.game.battleship.BattleshipConstants
import com.example.game.battleship.BattleshipRulesConfig
import com.example.game.battleship.BattleshipVariant
import com.example.ui.components.GameConfigPresetsCard
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight

internal val BATTLESHIP_BUILT_IN_PRESETS: List<BuiltInGamePreset> = listOf(
    BuiltInGamePreset(
        tier = GamePresetTier.QUICK,
        labelFa = "سریع",
        hintFa = "صفحه ۸×۸ با ۴ کشتی و قانون بدون چسبیدن برای نبرد کوتاه",
        configOverrides = mapOf(
            BattleshipConstants.KEY_VARIANT to BattleshipVariant.QUICK_8X8.wireCode,
            BattleshipConstants.KEY_NO_ADJACENT to "true"
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.CLASSIC,
        labelFa = "کلاسیک",
        hintFa = "صفحه ۱۰×۱۰ با ۵ کشتی استاندارد و شلیک جایزه پس از اصابت",
        configOverrides = mapOf(
            BattleshipConstants.KEY_VARIANT to BattleshipVariant.CLASSIC_10X10.wireCode,
            BattleshipConstants.KEY_NO_ADJACENT to "true"
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.PRO,
        labelFa = "حرفه‌ای",
        hintFa = "حالت رگباری Salvo بدون محدودیت چسبیدن کشتی‌ها",
        configOverrides = mapOf(
            BattleshipConstants.KEY_VARIANT to BattleshipVariant.SALVO_VOLLEY.wireCode,
            BattleshipConstants.KEY_NO_ADJACENT to "false"
        )
    )
)

internal fun BattleshipRulesConfig.matchingBuiltInTier(): GamePresetTier? = when {
    variant == BattleshipVariant.QUICK_8X8 && noAdjacentShips -> GamePresetTier.QUICK
    variant == BattleshipVariant.CLASSIC_10X10 && noAdjacentShips -> GamePresetTier.CLASSIC
    variant == BattleshipVariant.SALVO_VOLLEY && !noAdjacentShips -> GamePresetTier.PRO
    else -> null
}

/**
 * شیت تنظیمات اختصاصی بازی «نبرد دریایی» (Battleship) با پیش‌تنظیم‌های آماده سریع / کلاسیک / حرفه‌ای،
 * انتخاب تمام ۴ گونه (کلاسیک، سریع ۸×۸، رگباری Salvo و رادار سونار) و قانون عدم چسبیدن کشتی‌ها.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BattleshipSettingsSheet(
    currentConfig: BattleshipRulesConfig,
    savedPresets: List<SavedGameConfigPreset> = emptyList(),
    onSavePreset: ((String, BattleshipRulesConfig) -> Unit)? = null,
    onDeletePreset: ((Long) -> Unit)? = null,
    onApply: (BattleshipRulesConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberTabletopHaptics()
    var selectedVariant by remember(currentConfig) { mutableStateOf(currentConfig.variant) }
    var noAdjacent by remember(currentConfig) { mutableStateOf(currentConfig.noAdjacentShips) }

    val draftConfig = remember(selectedVariant, noAdjacent) {
        BattleshipRulesConfig(variant = selectedVariant, noAdjacentShips = noAdjacent)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF071A2B),
        contentColor = Color(0xFFE6F4FF),
        modifier = Modifier.testTag("battleship_settings_sheet")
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
                        imageVector = Icons.Filled.Radar,
                        contentDescription = null,
                        tint = BattleshipPalette.TextCyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "تنظیمات نبرد دریایی",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = SaffronGoldLight
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("battleship_settings_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "بستن",
                        tint = BattleshipPalette.TextIce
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
                    builtInPresets = BATTLESHIP_BUILT_IN_PRESETS,
                    selectedBuiltInTier = draftConfig.matchingBuiltInTier(),
                    onApplyBuiltInPreset = { preset ->
                        haptics.lightTap()
                        BattleshipRulesConfig.fromRawConfigMap(preset.configOverrides)
                            .getOrNull()
                            ?.let { parsed ->
                                selectedVariant = parsed.variant
                                noAdjacent = parsed.noAdjacentShips
                            }
                    },
                    onApplyPreset = { preset ->
                        haptics.lightTap()
                        BattleshipRulesConfig.fromRawConfigMap(preset.entries)
                            .getOrNull()
                            ?.let { parsed ->
                                selectedVariant = parsed.variant
                                noAdjacent = parsed.noAdjacentShips
                            }
                    },
                    onSavePreset = { name -> onSavePreset?.invoke(name, draftConfig) },
                    onDeletePreset = { id -> onDeletePreset?.invoke(id) }
                )

                Text(
                    text = "انتخاب گونه نبرد",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = BattleshipPalette.TextCyan
                )

                BattleshipVariant.entries.forEach { variant ->
                    val isSelected = selectedVariant == variant
                    Surface(
                        onClick = {
                            haptics.lightTap()
                            selectedVariant = variant
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) Color(0xFF0E3354) else Color(0xFF0A2237),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) SaffronGold else Color(0x337DD3FC)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("battleship_variant_${variant.wireCode}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (variant == BattleshipVariant.RADAR_SONAR) {
                                    Icons.Filled.Radar
                                } else {
                                    Icons.Filled.Anchor
                                },
                                contentDescription = null,
                                tint = if (isSelected) SaffronGoldLight else BattleshipPalette.TextCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = variant.titleFa,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFF0F9FF)
                                )
                                Text(
                                    text = variant.subtitleFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BattleshipPalette.TextMist
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "انتخاب‌شده",
                                    tint = SaffronGoldLight,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0A2237),
                    border = BorderStroke(1.dp, Color(0x337DD3FC)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ممنوعیت چسبیدن کشتی‌ها",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF0F9FF)
                            )
                            Text(
                                text = "با غرق شدن کشتی، آب‌های اطرافش خودکار علامت‌گذاری می‌شوند.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BattleshipPalette.TextMist
                            )
                        }
                        Switch(
                            checked = noAdjacent,
                            onCheckedChange = {
                                haptics.lightTap()
                                noAdjacent = it
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF071A2B),
                                checkedTrackColor = SaffronGold
                            ),
                            modifier = Modifier.testTag("battleship_no_adjacent_switch")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = {
                    haptics.accentPulse()
                    onApply(draftConfig)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = SaffronGold,
                    contentColor = Color(0xFF1A1205)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("battleship_settings_apply")
            ) {
                Text(
                    text = "اعمال تنظیمات ناوگان",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

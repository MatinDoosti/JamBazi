package com.example.ui.football

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SportsSoccer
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.gameapi.BuiltInGamePreset
import com.example.core.gameapi.GamePresetTier
import com.example.domain.model.SavedGameConfigPreset
import com.example.game.football.FootballConstants
import com.example.game.football.FootballFormation
import com.example.game.football.FootballRulesConfig
import com.example.game.football.FootballTeamColor
import com.example.game.football.FootballVariant
import com.example.ui.components.GameConfigPresetsCard
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight

internal val FOOTBALL_BUILT_IN_PRESETS: List<BuiltInGamePreset> = listOf(
    BuiltInGamePreset(
        tier = GamePresetTier.QUICK,
        labelFa = "سریع",
        hintFa = "۴ مهره • اولین تیمی که به ۲ گل برسد برنده است",
        configOverrides = mapOf(
            FootballConstants.KEY_VARIANT to FootballVariant.CLASSIC_2_GOALS.wireCode
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.CLASSIC,
        labelFa = "کلاسیک",
        hintFa = "مسابقه ۲ دقیقه‌ای هیجانی با قانون گل طلایی در تساوی",
        configOverrides = mapOf(
            FootballConstants.KEY_VARIANT to FootballVariant.TIMED_2_MIN.wireCode
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.PRO,
        labelFa = "حرفه‌ای",
        hintFa = "۵ مهره در زمین • رقابت تا ۳ گل با آرایش تاکتیکی کامل",
        configOverrides = mapOf(
            FootballConstants.KEY_VARIANT to FootballVariant.PRO_3_GOALS.wireCode
        )
    )
)

internal fun FootballRulesConfig.matchingBuiltInTier(): GamePresetTier? = when (variant) {
    FootballVariant.CLASSIC_2_GOALS -> GamePresetTier.QUICK
    FootballVariant.TIMED_2_MIN -> GamePresetTier.CLASSIC
    FootballVariant.PRO_3_GOALS -> GamePresetTier.PRO
    else -> null
}

/**
 * شیت تنظیمات اختصاصی بازی «فوتبال انگشتی» با پیش‌تنظیم‌های آماده سریع / کلاسیک / حرفه‌ای،
 * انتخاب تمام ۴ گونه (کلاسیک، حرفه‌ای، ۲ دقیقه‌ای و زمین یخی)، آرایش تاکتیکی و رنگ پیراهن تیم‌ها.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FootballSettingsSheet(
    currentConfig: FootballRulesConfig,
    savedPresets: List<SavedGameConfigPreset> = emptyList(),
    onSavePreset: ((String, FootballRulesConfig) -> Unit)? = null,
    onDeletePreset: ((Long) -> Unit)? = null,
    onApply: (FootballRulesConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberTabletopHaptics()
    var selectedVariant by remember(currentConfig) { mutableStateOf(currentConfig.variant) }
    var formationP1 by remember(currentConfig) { mutableStateOf(currentConfig.playerOneFormation) }
    var formationP2 by remember(currentConfig) { mutableStateOf(currentConfig.playerTwoFormation) }
    var colorP1 by remember(currentConfig) { mutableStateOf(currentConfig.playerOneColor) }
    var colorP2 by remember(currentConfig) { mutableStateOf(currentConfig.playerTwoColor) }

    val draftConfig = remember(selectedVariant, formationP1, formationP2, colorP1, colorP2) {
        FootballRulesConfig(
            variant = selectedVariant,
            playerOneFormation = formationP1,
            playerTwoFormation = formationP2,
            playerOneColor = colorP1,
            playerTwoColor = colorP2
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0E2318),
        contentColor = Color(0xFFF3FBF5),
        modifier = Modifier.testTag("football_settings_sheet")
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
                        imageVector = Icons.Filled.SportsSoccer,
                        contentDescription = null,
                        tint = SaffronGoldLight,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "تنظیمات فوتبال انگشتی",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = SaffronGoldLight
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("football_settings_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "بستن",
                        tint = Color(0xFFEAF7EE)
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
                    builtInPresets = FOOTBALL_BUILT_IN_PRESETS,
                    selectedBuiltInTier = draftConfig.matchingBuiltInTier(),
                    onApplyBuiltInPreset = { preset ->
                        haptics.lightTap()
                        FootballVariant.fromWireCode(preset.configOverrides[FootballConstants.KEY_VARIANT])
                            .let { selectedVariant = it }
                    },
                    onApplyPreset = { preset ->
                        haptics.lightTap()
                        FootballRulesConfig.fromRawConfigMap(preset.entries)
                            .getOrNull()
                            ?.let { parsed ->
                                selectedVariant = parsed.variant
                                formationP1 = parsed.playerOneFormation
                                formationP2 = parsed.playerTwoFormation
                                colorP1 = parsed.playerOneColor
                                colorP2 = parsed.playerTwoColor
                            }
                    },
                    onSavePreset = { name -> onSavePreset?.invoke(name, draftConfig) },
                    onDeletePreset = { id -> onDeletePreset?.invoke(id) }
                )

                Text(
                    text = "گونه مسابقه",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = SaffronGoldLight
                )

                FootballVariant.entries.forEach { variant ->
                    val isSelected = selectedVariant == variant
                    Surface(
                        onClick = {
                            haptics.lightTap()
                            selectedVariant = variant
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) Color(0xFF1A3D29) else Color(0xFF132D1F),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) SaffronGold else Color(0x33A7F3D0)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("football_variant_${variant.wireCode}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = variant.titleFa,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFF3FBF5)
                                )
                                Text(
                                    text = variant.subtitleFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFC2E3CC)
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

                Text(
                    text = "آرایش تاکتیکی تیم اول",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = SaffronGoldLight
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FootballFormation.entries.forEach { formation ->
                        val isSelected = formationP1 == formation
                        Surface(
                            onClick = {
                                haptics.lightTap()
                                formationP1 = formation
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) Color(0xFF1A3D29) else Color(0xFF132D1F),
                            border = BorderStroke(
                                if (isSelected) 1.5.dp else 1.dp,
                                if (isSelected) SaffronGold else Color(0x33A7F3D0)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = formation.titleFa,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF3FBF5),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "رنگ پیراهن تیم اول",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = SaffronGoldLight
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FootballTeamColor.entries.forEach { tc ->
                        val isSelected = colorP1 == tc
                        Surface(
                            onClick = {
                                haptics.lightTap()
                                colorP1 = tc
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) Color(0xFF1A3D29) else Color(0xFF132D1F),
                            border = BorderStroke(
                                if (isSelected) 1.5.dp else 1.dp,
                                if (isSelected) SaffronGold else Color(0x33A7F3D0)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .background(Color(tc.primaryArgb), CircleShape)
                                )
                                Text(
                                    text = tc.titleFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFF3FBF5)
                                )
                            }
                        }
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
                    .testTag("football_settings_apply")
            ) {
                Text(
                    text = "اعمال تنظیمات مسابقه",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

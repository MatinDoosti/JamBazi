package com.example.ui.snakesandladders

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
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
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
import com.example.game.snakesandladders.SnakesAndLaddersConstants
import com.example.game.snakesandladders.SnakesAndLaddersFinishRule
import com.example.game.snakesandladders.SnakesAndLaddersMode
import com.example.game.snakesandladders.SnakesAndLaddersRulesConfig
import com.example.ui.components.GameConfigPresetsCard
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight

internal val SNAKES_BUILT_IN_PRESETS: List<BuiltInGamePreset> = listOf(
    BuiltInGamePreset(
        tier = GamePresetTier.QUICK,
        labelFa = "سریع",
        hintFa = "چالشی دورهمی با خانه‌های ویژه و برگشت از ۱۰۰ برای هیجان بیشتر",
        configOverrides = mapOf(
            SnakesAndLaddersConstants.KEY_MODE to SnakesAndLaddersMode.PARTY_CHALLENGE.wireCode,
            SnakesAndLaddersConstants.KEY_FINISH_RULE to SnakesAndLaddersFinishRule.BOUNCE_BACK.wireCode,
            SnakesAndLaddersConstants.KEY_EXTRA_TURN_ON_SIX to "true",
            SnakesAndLaddersConstants.KEY_TRIPLE_SIX_FORFEITS to "false"
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.CLASSIC,
        labelFa = "کلاسیک",
        hintFa = "مار و پله اصیل ۱۰×۱۰ بدون خانه‌های ویژه با تاس جایزه روی ۶",
        configOverrides = mapOf(
            SnakesAndLaddersConstants.KEY_MODE to SnakesAndLaddersMode.CLASSIC.wireCode,
            SnakesAndLaddersConstants.KEY_FINISH_RULE to SnakesAndLaddersFinishRule.BOUNCE_BACK.wireCode,
            SnakesAndLaddersConstants.KEY_EXTRA_TURN_ON_SIX to "true",
            SnakesAndLaddersConstants.KEY_TRIPLE_SIX_FORFEITS to "true"
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.PRO,
        labelFa = "حرفه‌ای",
        hintFa = "چالشی با عدد دقیق برای خانه ۱۰۰ و سوختن نوبت در سه ۶ پیاپی",
        configOverrides = mapOf(
            SnakesAndLaddersConstants.KEY_MODE to SnakesAndLaddersMode.PARTY_CHALLENGE.wireCode,
            SnakesAndLaddersConstants.KEY_FINISH_RULE to SnakesAndLaddersFinishRule.EXACT_STAY.wireCode,
            SnakesAndLaddersConstants.KEY_EXTRA_TURN_ON_SIX to "true",
            SnakesAndLaddersConstants.KEY_TRIPLE_SIX_FORFEITS to "true"
        )
    )
)

internal fun SnakesAndLaddersRulesConfig.matchingBuiltInTier(): GamePresetTier? = when {
    mode == SnakesAndLaddersMode.PARTY_CHALLENGE &&
        finishRule == SnakesAndLaddersFinishRule.BOUNCE_BACK &&
        extraTurnOnSix &&
        !tripleSixForfeitsTurn -> GamePresetTier.QUICK
    mode == SnakesAndLaddersMode.CLASSIC &&
        finishRule == SnakesAndLaddersFinishRule.BOUNCE_BACK &&
        extraTurnOnSix &&
        tripleSixForfeitsTurn -> GamePresetTier.CLASSIC
    mode == SnakesAndLaddersMode.PARTY_CHALLENGE &&
        finishRule == SnakesAndLaddersFinishRule.EXACT_STAY &&
        extraTurnOnSix &&
        tripleSixForfeitsTurn -> GamePresetTier.PRO
    else -> null
}

/**
 * شیت تنظیمات اختصاصی بازی «مار و پله» با پیش‌تنظیم‌های آماده سریع / کلاسیک / حرفه‌ای،
 * انتخاب حالت کلاسیک یا چالشی دورهمی، قانون رسیدن به خانه ۱۰۰ و قوانین تاس ۶.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnakesAndLaddersSettingsSheet(
    currentConfig: SnakesAndLaddersRulesConfig,
    savedPresets: List<SavedGameConfigPreset> = emptyList(),
    onSavePreset: ((String, SnakesAndLaddersRulesConfig) -> Unit)? = null,
    onDeletePreset: ((Long) -> Unit)? = null,
    onApply: (SnakesAndLaddersRulesConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberTabletopHaptics()
    var mode by remember(currentConfig) { mutableStateOf(currentConfig.mode) }
    var finishRule by remember(currentConfig) { mutableStateOf(currentConfig.finishRule) }
    var extraTurnOnSix by remember(currentConfig) { mutableStateOf(currentConfig.extraTurnOnSix) }
    var tripleSixForfeits by remember(currentConfig) { mutableStateOf(currentConfig.tripleSixForfeitsTurn) }

    val draftConfig = remember(mode, finishRule, extraTurnOnSix, tripleSixForfeits) {
        SnakesAndLaddersRulesConfig(
            mode = mode,
            finishRule = finishRule,
            extraTurnOnSix = extraTurnOnSix,
            tripleSixForfeitsTurn = tripleSixForfeits
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF14241C),
        contentColor = Color(0xFFF3F8F2),
        modifier = Modifier.testTag("snakes_settings_sheet")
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
                        imageVector = Icons.Filled.Casino,
                        contentDescription = null,
                        tint = SaffronGoldLight,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "تنظیمات مار و پله",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = SaffronGoldLight
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("snakes_settings_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "بستن",
                        tint = Color(0xFFEAF5EA)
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
                    builtInPresets = SNAKES_BUILT_IN_PRESETS,
                    selectedBuiltInTier = draftConfig.matchingBuiltInTier(),
                    onApplyBuiltInPreset = { preset ->
                        haptics.lightTap()
                        SnakesAndLaddersRulesConfig.fromRawConfigMap(preset.configOverrides)
                            .getOrNull()
                            ?.let { parsed ->
                                mode = parsed.mode
                                finishRule = parsed.finishRule
                                extraTurnOnSix = parsed.extraTurnOnSix
                                tripleSixForfeits = parsed.tripleSixForfeitsTurn
                            }
                    },
                    onApplyPreset = { preset ->
                        haptics.lightTap()
                        SnakesAndLaddersRulesConfig.fromRawConfigMap(preset.entries)
                            .getOrNull()
                            ?.let { parsed ->
                                mode = parsed.mode
                                finishRule = parsed.finishRule
                                extraTurnOnSix = parsed.extraTurnOnSix
                                tripleSixForfeits = parsed.tripleSixForfeitsTurn
                            }
                    },
                    onSavePreset = { name -> onSavePreset?.invoke(name, draftConfig) },
                    onDeletePreset = { id -> onDeletePreset?.invoke(id) }
                )

                Text(
                    text = "حالت بازی",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = SaffronGoldLight
                )
                SnakesAndLaddersMode.entries.forEach { entry ->
                    val isSelected = mode == entry
                    Surface(
                        onClick = {
                            haptics.lightTap()
                            mode = entry
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) Color(0xFF1E3A2C) else Color(0xFF192E23),
                        border = BorderStroke(
                            if (isSelected) 1.5.dp else 1.dp,
                            if (isSelected) SaffronGold else Color(0x33A7F3D0)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("snakes_mode_${entry.wireCode}")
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
                                    text = entry.titleFa,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFF3F8F2)
                                )
                                Text(
                                    text = entry.descriptionFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFC5DFCA)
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
                    text = "قانون رسیدن به خانه ۱۰۰",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = SaffronGoldLight
                )
                SnakesAndLaddersFinishRule.entries.forEach { rule ->
                    val isSelected = finishRule == rule
                    Surface(
                        onClick = {
                            haptics.lightTap()
                            finishRule = rule
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) Color(0xFF1E3A2C) else Color(0xFF192E23),
                        border = BorderStroke(
                            if (isSelected) 1.5.dp else 1.dp,
                            if (isSelected) SaffronGold else Color(0x33A7F3D0)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("snakes_finish_${rule.wireCode}")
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
                                    text = rule.titleFa,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFF3F8F2)
                                )
                                Text(
                                    text = rule.descriptionFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFC5DFCA)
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
                    color = Color(0xFF192E23),
                    border = BorderStroke(1.dp, Color(0x33A7F3D0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "جایزه تاس اضافه با عدد ۶",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF3F8F2),
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = extraTurnOnSix,
                                onCheckedChange = {
                                    haptics.lightTap()
                                    extraTurnOnSix = it
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF14241C),
                                    checkedTrackColor = SaffronGold
                                )
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "سوختن نوبت با سه ۶ پیاپی",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF3F8F2),
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = tripleSixForfeits,
                                onCheckedChange = {
                                    haptics.lightTap()
                                    tripleSixForfeits = it
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF14241C),
                                    checkedTrackColor = SaffronGold
                                )
                            )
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
                    .testTag("snakes_settings_apply")
            ) {
                Text(
                    text = "اعمال تنظیمات مار و پله",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

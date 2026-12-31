package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.gameapi.BuiltInPresetResolver
import com.example.core.gameapi.GamePlugin
import com.example.core.gameapi.GameSettingSpec
import com.example.core.gameapi.SettingControlType
import com.example.core.util.PersianDigits
import com.example.domain.model.SavedGameConfigPreset
import com.example.ui.feedback.rememberTabletopHaptics

/**
 * شیت یکپارچه تنظیمات اتاق بر پایه قرارداد `GamePlugin.settingSpecs` با طراحی گردو و برنج.
 * شامل چیپ‌های آماده «سریع / کلاسیک / حرفه‌ای»، راهنمای تک‌خطی و پشتیبانی از پیش‌تنظیم‌های ذخیره‌شده.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UniversalGameSettingsSheet(
    plugin: GamePlugin,
    currentConfig: Map<String, String>,
    onApplyConfig: (Map<String, String>) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    savedPresets: List<SavedGameConfigPreset> = emptyList(),
    onSavePreset: ((presetNameFa: String, config: Map<String, String>) -> Unit)? = null,
    onDeletePreset: ((presetId: Long) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberTabletopHaptics()
    val defaultConfig = remember(plugin.metadata.id) { plugin.defaultConfig() }
    val builtInPresets = remember(plugin.metadata.id) { BuiltInPresetResolver.resolveFor(plugin) }

    var draftConfig by remember(plugin.metadata.id, currentConfig) {
        mutableStateOf(
            LinkedHashMap(defaultConfig).apply {
                putAll(currentConfig)
            }.toMap()
        )
    }

    val activeTier = remember(draftConfig, builtInPresets) {
        BuiltInPresetResolver.detectActiveTier(draftConfig, builtInPresets)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = shellOverlayColor(),
        contentColor = shellPrimaryTextColor(),
        modifier = modifier.testTag("universal_game_settings_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = shellAccentColor(),
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "تنظیمات ${plugin.metadata.titleFa}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = shellPrimaryTextColor(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "انتخاب سریع حالت میز یا شخصی‌سازی قوانین",
                            style = MaterialTheme.typography.bodySmall,
                            color = shellSecondaryTextColor(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("universal_settings_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "بستن",
                        tint = shellSecondaryTextColor()
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (onSavePreset != null && onDeletePreset != null) {
                    GameConfigPresetsCard(
                        presets = savedPresets,
                        builtInPresets = builtInPresets,
                        selectedBuiltInTier = activeTier,
                        onApplyBuiltInPreset = { preset ->
                            draftConfig = LinkedHashMap(draftConfig).apply {
                                putAll(preset.configOverrides)
                            }
                        },
                        onApplyPreset = { saved ->
                            // Apply saved presets safely via JSON-free fallback if caller maps externally
                            draftConfig = LinkedHashMap(draftConfig).apply {
                                put("_preset_id", saved.id.toString())
                            }
                        },
                        onSavePreset = { name -> onSavePreset(name, draftConfig) },
                        onDeletePreset = onDeletePreset
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = shellPanelColor(),
                        border = BorderStroke(1.dp, shellBrassBorderColor(0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        BuiltInPresetModeStrip(
                            builtInPresets = builtInPresets,
                            selectedTier = activeTier,
                            onSelect = { preset ->
                                haptics.lightTap()
                                draftConfig = LinkedHashMap(draftConfig).apply {
                                    putAll(preset.configOverrides)
                                }
                            },
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                plugin.metadata.settingSpecs.forEach { spec ->
                    UniversalSettingControlCard(
                        spec = spec,
                        rawValue = draftConfig[spec.key] ?: defaultConfig[spec.key].orEmpty(),
                        onValueChange = { updated ->
                            haptics.lightTap()
                            draftConfig = LinkedHashMap(draftConfig).apply {
                                put(spec.key, updated)
                            }
                        }
                    )
                }
            }

            // Action bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        haptics.lightTap()
                        draftConfig = defaultConfig
                    },
                    border = BorderStroke(1.dp, shellBrassBorderColor(0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = shellPrimaryTextColor()),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("universal_settings_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("پیش‌فرض", fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = {
                        haptics.accentPulse()
                        onApplyConfig(draftConfig)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("universal_settings_apply_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("اعمال تنظیمات", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UniversalSettingControlCard(
    spec: GameSettingSpec,
    rawValue: String,
    onValueChange: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = shellPanelColor(),
        border = BorderStroke(1.dp, shellBrassBorderColor(0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("setting_spec_card_${spec.key}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = spec.titleFa,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = shellPrimaryTextColor(),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "پیشنهاد: ${spec.recommendedValueFa}",
                    style = MaterialTheme.typography.labelSmall,
                    color = shellAccentColor()
                )
            }
            Text(
                text = spec.whatItDoesFa,
                style = MaterialTheme.typography.bodySmall,
                color = shellSecondaryTextColor()
            )

            when (val control = spec.controlType) {
                is SettingControlType.Stepper -> {
                    val current = rawValue.toIntOrNull()?.coerceIn(control.min, control.max) ?: control.min
                    val step = control.step.coerceAtLeast(1)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                    ) {
                        IconButton(
                            onClick = { onValueChange((current - step).coerceIn(control.min, control.max).toString()) },
                            enabled = current > control.min,
                            modifier = Modifier.testTag("setting_dec_${spec.key}")
                        ) {
                            Icon(Icons.Filled.Remove, contentDescription = "کاهش", tint = shellPrimaryTextColor())
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = shellInnerColor(),
                            border = BorderStroke(1.dp, shellBrassBorderColor(0.55f))
                        ) {
                            val unit = control.unitFa?.let { " $it" }.orEmpty()
                            Text(
                                text = "${PersianDigits.format(current)}$unit",
                                style = shellTightTextStyle(MaterialTheme.typography.titleMedium, tabularNums = true),
                                fontWeight = FontWeight.Bold,
                                color = shellAccentColor(),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                        IconButton(
                            onClick = { onValueChange((current + step).coerceIn(control.min, control.max).toString()) },
                            enabled = current < control.max,
                            modifier = Modifier.testTag("setting_inc_${spec.key}")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "افزایش", tint = shellPrimaryTextColor())
                        }
                    }
                }

                is SettingControlType.SingleChoice -> {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        control.options.forEach { option ->
                            FilterChip(
                                selected = rawValue == option.value,
                                onClick = { onValueChange(option.value) },
                                label = { Text(option.labelFa, maxLines = 1) },
                                modifier = Modifier.testTag("setting_opt_${spec.key}_${option.value}")
                            )
                        }
                    }
                }

                is SettingControlType.Toggle -> {
                    val checked = rawValue.equals("true", ignoreCase = true) || rawValue == "1"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (checked) control.onLabelFa else control.offLabelFa,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (checked) shellAccentColor() else shellSecondaryTextColor(),
                            fontWeight = FontWeight.SemiBold
                        )
                        Switch(
                            checked = checked,
                            onCheckedChange = { onValueChange(it.toString()) },
                            modifier = Modifier.testTag("setting_toggle_${spec.key}")
                        )
                    }
                }

                is SettingControlType.CustomList -> {
                    OutlinedTextField(
                        value = rawValue,
                        onValueChange = onValueChange,
                        label = { Text("${control.itemNameFa} (با ویرگول جدا کنید)") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setting_list_${spec.key}")
                    )
                }
            }
        }
    }
}

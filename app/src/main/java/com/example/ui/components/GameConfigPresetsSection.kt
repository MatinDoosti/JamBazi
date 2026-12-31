package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.core.gameapi.BuiltInGamePreset
import com.example.core.gameapi.GamePresetTier
import com.example.core.util.PersianDigits
import com.example.domain.model.SavedGameConfigPreset
import com.example.ui.feedback.rememberTabletopHaptics

/**
 * بخش مدیریت پیش‌تنظیم‌های دوسطحی برای صفحات تنظیمات هر بازی:
 * ۱) چیپ‌های آماده «سریع / کلاسیک / حرفه‌ای» با راهنمای تک‌خطی فارسی
 * ۲) پیش‌تنظیم‌های دلخواه ذخیره‌شده محلی (جمع‌شونده در صورت حضور چیپ‌های آماده)
 */
@Composable
fun GameConfigPresetsCard(
    presets: List<SavedGameConfigPreset>,
    onApplyPreset: (SavedGameConfigPreset) -> Unit,
    onSavePreset: (presetNameFa: String) -> Unit,
    onDeletePreset: (presetId: Long) -> Unit,
    modifier: Modifier = Modifier,
    builtInPresets: List<BuiltInGamePreset> = emptyList(),
    selectedBuiltInTier: GamePresetTier? = null,
    onApplyBuiltInPreset: ((BuiltInGamePreset) -> Unit)? = null
) {
    val haptics = rememberTabletopHaptics()
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }
    var nameErrorFa by remember { mutableStateOf<String?>(null) }
    val hasBuiltInTier = builtInPresets.isNotEmpty() && onApplyBuiltInPreset != null
    var customSectionExpanded by remember(hasBuiltInTier) { mutableStateOf(!hasBuiltInTier) }

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("game_presets_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (hasBuiltInTier) {
                BuiltInPresetModeStrip(
                    builtInPresets = builtInPresets,
                    selectedTier = selectedBuiltInTier,
                    onSelect = { preset ->
                        haptics.lightTap()
                        onApplyBuiltInPreset(preset)
                    }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (hasBuiltInTier) {
                            Modifier
                                .clickable { customSectionExpanded = !customSectionExpanded }
                                .padding(vertical = 2.dp)
                                .testTag("custom_presets_toggle")
                        } else {
                            Modifier
                        }
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (hasBuiltInTier) {
                            if (presets.isNotEmpty()) {
                                "تنظیمات دلخواه ذخیره‌شده (${PersianDigits.format(presets.size)})"
                            } else {
                                "تنظیمات دلخواه ذخیره‌شده"
                            }
                        } else {
                            "پیش‌تنظیم‌های ذخیره‌شده"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (hasBuiltInTier) {
                        Icon(
                            imageVector = if (customSectionExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (customSectionExpanded) "بستن" else "باز کردن",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                FilledTonalButton(
                    onClick = {
                        presetNameInput = ""
                        nameErrorFa = null
                        showSaveDialog = true
                    },
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("save_preset_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.BookmarkAdd,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ذخیره تنظیمات", style = MaterialTheme.typography.labelMedium)
                }
            }

            AnimatedVisibility(visible = customSectionExpanded) {
                if (presets.isEmpty()) {
                    Text(
                        text = "هنوز پیش‌تنظیمی برای این بازی ذخیره نشده است.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("empty_presets_hint")
                    )
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(presets, key = { it.id }) { preset ->
                            InputChip(
                                selected = false,
                                onClick = { onApplyPreset(preset) },
                                modifier = Modifier.testTag("preset_chip_${preset.id}"),
                                label = {
                                    Text(
                                        text = preset.presetNameFa,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { onDeletePreset(preset.id) },
                                        modifier = Modifier
                                            .size(24.dp)
                                            .testTag("delete_preset_${preset.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "حذف ${preset.presetNameFa}",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            modifier = Modifier.testTag("save_preset_dialog"),
            title = { Text("ذخیره پیش‌تنظیم جدید") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = presetNameInput,
                        onValueChange = {
                            presetNameInput = it.take(32)
                            nameErrorFa = null
                        },
                        singleLine = true,
                        label = { Text("نام پیش‌تنظیم (مثلاً دورهمی سریع)") },
                        isError = nameErrorFa != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("preset_name_input")
                    )
                    nameErrorFa?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = presetNameInput.trim()
                        if (trimmed.isEmpty()) {
                            nameErrorFa = "لطفاً یک نام فارسی برای پیش‌تنظیم بنویسید."
                        } else {
                            onSavePreset(trimmed)
                            showSaveDialog = false
                        }
                    },
                    modifier = Modifier.testTag("confirm_save_preset_button")
                ) {
                    Text("ذخیره")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("انصراف")
                }
            }
        )
    }
}

/**
 * نوار سه‌تایی چیپ‌های آماده «سریع / کلاسیک / حرفه‌ای» همراه با توضیح تک‌خطی فارسی زیر چیپ فعال.
 */
@Composable
fun BuiltInPresetModeStrip(
    builtInPresets: List<BuiltInGamePreset>,
    selectedTier: GamePresetTier?,
    onSelect: (BuiltInGamePreset) -> Unit,
    modifier: Modifier = Modifier
) {
    if (builtInPresets.isEmpty()) return
    val activePreset = builtInPresets.firstOrNull { it.tier == selectedTier }
        ?: builtInPresets.firstOrNull { it.tier == GamePresetTier.CLASSIC }
        ?: builtInPresets.first()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("builtin_presets_strip"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            builtInPresets.forEach { preset ->
                val isSelected = preset.tier == selectedTier
                val icon = when (preset.tier) {
                    GamePresetTier.QUICK -> Icons.Filled.Bolt
                    GamePresetTier.CLASSIC -> Icons.Filled.Shield
                    GamePresetTier.PRO -> Icons.Filled.EmojiEvents
                }
                Surface(
                    onClick = { onSelect(preset) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    },
                    border = BorderStroke(
                        width = if (isSelected) 1.4.dp else 0.9.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .testTag("builtin_preset_chip_${preset.tier.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = preset.labelFa,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Text(
            text = activePreset.hintFa,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .testTag("builtin_preset_hint_text")
        )
    }
}

package com.example.ui.trivia

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Quiz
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
import com.example.game.trivia.TriviaCategory
import com.example.game.trivia.TriviaConstants
import com.example.game.trivia.TriviaPlayMode
import com.example.game.trivia.TriviaRulesConfig
import com.example.game.trivia.TriviaVariant
import com.example.ui.components.GameConfigPresetsCard
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight

internal val TRIVIA_BUILT_IN_PRESETS: List<BuiltInGamePreset> = listOf(
    BuiltInGamePreset(
        tier = GamePresetTier.QUICK,
        labelFa = "سریع",
        hintFa = "مسابقه سرعتی ۸ ثانیه‌ای با ۱۵ سوال تند و امتیاز دوبرابر پایانی",
        configOverrides = mapOf(
            TriviaConstants.KEY_VARIANT to TriviaVariant.SPEED_BLITZ.wireCode,
            TriviaConstants.KEY_PLAY_MODE to TriviaPlayMode.SIMULTANEOUS.wireCode
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.CLASSIC,
        labelFa = "کلاسیک",
        hintFa = "۱۰ سوال استاندارد با تایمر ۱۵ ثانیه، پاداش سرعت و زنجیره درست",
        configOverrides = mapOf(
            TriviaConstants.KEY_VARIANT to TriviaVariant.CLASSIC_10.wireCode,
            TriviaConstants.KEY_PLAY_MODE to TriviaPlayMode.SIMULTANEOUS.wireCode
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.PRO,
        labelFa = "بقا (حرفه‌ای)",
        hintFa = "۳ جان برای کل مسابقه — هر اشتباه یک قلب کم می‌کند تا آخرین بازمانده!",
        configOverrides = mapOf(
            TriviaConstants.KEY_VARIANT to TriviaVariant.SURVIVAL_3_LIVES.wireCode,
            TriviaConstants.KEY_PLAY_MODE to TriviaPlayMode.SIMULTANEOUS.wireCode
        )
    )
)

internal fun TriviaRulesConfig.matchingBuiltInTier(): GamePresetTier? = when {
    variant == TriviaVariant.SPEED_BLITZ && playMode == TriviaPlayMode.SIMULTANEOUS -> GamePresetTier.QUICK
    variant == TriviaVariant.CLASSIC_10 && playMode == TriviaPlayMode.SIMULTANEOUS -> GamePresetTier.CLASSIC
    variant == TriviaVariant.SURVIVAL_3_LIVES && playMode == TriviaPlayMode.SIMULTANEOUS -> GamePresetTier.PRO
    else -> null
}

/**
 * شیت تنظیمات اختصاصی بازی «اطلاعات عمومی» با پیش‌تنظیم‌های سریع / کلاسیک / بقا،
 * انتخاب گونه مسابقه و فیلتر موضوعی سوالات.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TriviaSettingsSheet(
    currentConfig: TriviaRulesConfig,
    savedPresets: List<SavedGameConfigPreset> = emptyList(),
    onSavePreset: ((String, TriviaRulesConfig) -> Unit)? = null,
    onDeletePreset: ((Long) -> Unit)? = null,
    onApply: (TriviaRulesConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberTabletopHaptics()

    var variant by remember(currentConfig) { mutableStateOf(currentConfig.variant) }
    var playMode by remember(currentConfig) { mutableStateOf(currentConfig.playMode) }
    var focusCategories by remember(currentConfig) { mutableStateOf(currentConfig.focusCategories) }

    val draftConfig = remember(variant, playMode, focusCategories) {
        TriviaRulesConfig(
            variant = variant,
            playMode = playMode,
            focusCategories = focusCategories
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF151929),
        contentColor = Color(0xFFF6EFE7),
        modifier = Modifier.testTag("trivia_settings_sheet")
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
                        imageVector = Icons.Filled.Quiz,
                        contentDescription = null,
                        tint = SaffronGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "تنظیمات اطلاعات عمومی",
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
                builtInPresets = TRIVIA_BUILT_IN_PRESETS,
                selectedBuiltInTier = draftConfig.matchingBuiltInTier(),
                onApplyBuiltInPreset = { preset ->
                    haptics.lightTap()
                    val merged = draftConfig.toRawConfigMap() + preset.configOverrides
                    TriviaRulesConfig.fromRawConfigMap(merged).onSuccess { parsed ->
                        variant = parsed.variant
                        playMode = parsed.playMode
                    }
                },
                onApplyPreset = { preset ->
                    haptics.lightTap()
                    TriviaRulesConfig.fromRawConfigMap(preset.entries).onSuccess { parsed ->
                        variant = parsed.variant
                        playMode = parsed.playMode
                        focusCategories = parsed.focusCategories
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TriviaVariant.entries.forEach { option ->
                    val selected = variant == option
                    Surface(
                        onClick = {
                            haptics.lightTap()
                            variant = option
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) Color(0xFF283052) else Color(0xFF0E111D),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) SaffronGold else Color(0x44C8A27A)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("trivia_variant_${option.wireCode}")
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
                                    color = Color(0xFFCBBFB5)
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

            Text(
                text = "موضوعات تمرکز (خالی = همه موضوعات)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = SaffronGoldLight
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TriviaCategory.entries.forEach { cat ->
                    val selected = cat in focusCategories
                    FilterChip(
                        selected = selected,
                        onClick = {
                            haptics.lightTap()
                            focusCategories = if (selected) {
                                focusCategories - cat
                            } else {
                                focusCategories + cat
                            }
                        },
                        label = { Text(cat.shortTitleFa) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF2B355C),
                            selectedLabelColor = SaffronGoldLight,
                            selectedLeadingIconColor = SaffronGold
                        ),
                        modifier = Modifier.testTag("trivia_cat_${cat.wireCode}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    haptics.accentPulse()
                    onApply(draftConfig)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = SaffronGold,
                    contentColor = Color(0xFF1E1308)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("trivia_settings_apply_button")
            ) {
                Text(
                    text = "ذخیره تنظیمات اطلاعات عمومی",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

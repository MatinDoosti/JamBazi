package com.example.ui.sheryadetnare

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
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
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
import com.example.core.util.PersianDigits
import com.example.domain.model.SavedGameConfigPreset
import com.example.game.sheryadetnare.PoetryCollection
import com.example.game.sheryadetnare.SherYadetNareConstants
import com.example.game.sheryadetnare.SherYadetNareMode
import com.example.game.sheryadetnare.SherYadetNareRulesConfig
import com.example.ui.components.GameConfigPresetsCard
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight

internal val SHER_YADET_NARE_BUILT_IN_PRESETS: List<BuiltInGamePreset> = listOf(
    BuiltInGamePreset(
        tier = GamePresetTier.QUICK,
        labelFa = "سریع",
        hintFa = "۴گزینه‌ای پرسرعت — ۲ دور با تایمر ۲۰ ثانیه و ۲ راهنما",
        configOverrides = mapOf(
            SherYadetNareConstants.KEY_MODE to SherYadetNareMode.MISSING_WORD_CHOICE.wireCode,
            SherYadetNareConstants.KEY_ROUNDS_PER_PLAYER to "2",
            SherYadetNareConstants.KEY_TURN_DURATION_SEC to "20",
            SherYadetNareConstants.KEY_HINTS_PER_PLAYER to "2"
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.CLASSIC,
        labelFa = "کلاسیک",
        hintFa = "۴گزینه‌ای استاندارد — ۳ دور با تایمر ۳۰ ثانیه و همه شعرا",
        configOverrides = mapOf(
            SherYadetNareConstants.KEY_MODE to SherYadetNareMode.MISSING_WORD_CHOICE.wireCode,
            SherYadetNareConstants.KEY_ROUNDS_PER_PLAYER to "3",
            SherYadetNareConstants.KEY_TURN_DURATION_SEC to "30",
            SherYadetNareConstants.KEY_HINTS_PER_PLAYER to "2"
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.PRO,
        labelFa = "دورهمی شفاهی",
        hintFa = "خواندن ادامه بیت در جمع با داوری گروه — ۳ دور و ۴۵ ثانیه",
        configOverrides = mapOf(
            SherYadetNareConstants.KEY_MODE to SherYadetNareMode.PARTY_RECITE.wireCode,
            SherYadetNareConstants.KEY_ROUNDS_PER_PLAYER to "3",
            SherYadetNareConstants.KEY_TURN_DURATION_SEC to "45",
            SherYadetNareConstants.KEY_HINTS_PER_PLAYER to "1"
        )
    )
)

internal fun SherYadetNareRulesConfig.matchingBuiltInTier(): GamePresetTier? = when {
    mode == SherYadetNareMode.MISSING_WORD_CHOICE && roundsPerPlayer == 2 && turnDurationSec == 20 && hintsPerPlayer == 2 -> GamePresetTier.QUICK
    mode == SherYadetNareMode.MISSING_WORD_CHOICE && roundsPerPlayer == 3 && turnDurationSec == 30 && hintsPerPlayer == 2 -> GamePresetTier.CLASSIC
    mode == SherYadetNareMode.PARTY_RECITE && roundsPerPlayer == 3 && turnDurationSec == 45 && hintsPerPlayer == 1 -> GamePresetTier.PRO
    else -> null
}

/**
 * شیت تنظیمات اختصاصی بازی «شعر یادت نره» با پیش‌تنظیم‌های سریع / کلاسیک / دورهمی شفاهی،
 * تعداد دور، زمان نوبت، تعداد راهنما و فیلتر ۵ مجموعه ادب فارسی.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SherYadetNareSettingsSheet(
    currentConfig: SherYadetNareRulesConfig,
    savedPresets: List<SavedGameConfigPreset> = emptyList(),
    onSavePreset: ((String, SherYadetNareRulesConfig) -> Unit)? = null,
    onDeletePreset: ((Long) -> Unit)? = null,
    onApply: (SherYadetNareRulesConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberTabletopHaptics()

    var mode by remember(currentConfig) { mutableStateOf(currentConfig.mode) }
    var roundsPerPlayer by remember(currentConfig) { mutableIntStateOf(currentConfig.roundsPerPlayer) }
    var turnDurationSec by remember(currentConfig) { mutableIntStateOf(currentConfig.turnDurationSec) }
    var hintsPerPlayer by remember(currentConfig) { mutableIntStateOf(currentConfig.hintsPerPlayer) }
    var enabledCollections by remember(currentConfig) { mutableStateOf(currentConfig.enabledCollections) }

    val draftConfig = remember(mode, roundsPerPlayer, turnDurationSec, hintsPerPlayer, enabledCollections) {
        SherYadetNareRulesConfig(
            mode = mode,
            roundsPerPlayer = roundsPerPlayer,
            turnDurationSec = turnDurationSec,
            hintsPerPlayer = hintsPerPlayer,
            enabledCollections = enabledCollections.ifEmpty { PoetryCollection.entries.toSet() }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF1F1610),
        contentColor = Color(0xFFF6EFE7),
        modifier = Modifier.testTag("sher_settings_sheet")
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
                        imageVector = Icons.Filled.AutoStories,
                        contentDescription = null,
                        tint = SaffronGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "تنظیمات شعر یادت نره",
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
                builtInPresets = SHER_YADET_NARE_BUILT_IN_PRESETS,
                selectedBuiltInTier = draftConfig.matchingBuiltInTier(),
                onApplyBuiltInPreset = { preset ->
                    haptics.lightTap()
                    val merged = draftConfig.toRawConfigMap() + preset.configOverrides
                    SherYadetNareRulesConfig.fromRawConfigMap(merged).onSuccess { parsed ->
                        mode = parsed.mode
                        roundsPerPlayer = parsed.roundsPerPlayer
                        turnDurationSec = parsed.turnDurationSec
                        hintsPerPlayer = parsed.hintsPerPlayer
                    }
                },
                onApplyPreset = { preset ->
                    haptics.lightTap()
                    SherYadetNareRulesConfig.fromRawConfigMap(preset.entries).onSuccess { parsed ->
                        mode = parsed.mode
                        roundsPerPlayer = parsed.roundsPerPlayer
                        turnDurationSec = parsed.turnDurationSec
                        hintsPerPlayer = parsed.hintsPerPlayer
                        enabledCollections = parsed.enabledCollections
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SherYadetNareMode.entries.forEach { option ->
                    val selected = mode == option
                    Surface(
                        onClick = {
                            haptics.lightTap()
                            mode = option
                            turnDurationSec = option.defaultTurnDurationSec
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) Color(0xFF3E2C1B) else Color(0xFF17100B),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) SaffronGold else Color(0x44C8A27A)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sher_mode_${option.wireCode}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = option.labelFa,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (selected) SaffronGoldLight else Color(0xFFF3EAE4)
                            )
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
                text = "تعداد دور هر بازیکن",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = SaffronGoldLight
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (2..5).forEach { count ->
                    val selected = roundsPerPlayer == count
                    Surface(
                        onClick = {
                            haptics.lightTap()
                            roundsPerPlayer = count
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) SaffronGold else Color(0xFF17100B),
                        border = BorderStroke(1.dp, if (selected) SaffronGold else Color(0x44C8A27A)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sher_rounds_$count")
                    ) {
                        Text(
                            text = "${PersianDigits.format(count)} دور",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (selected) Color(0xFF1F140A) else Color(0xFFF3EAE4),
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                        )
                    }
                }
            }

            Text(
                text = "زمان هر نوبت (ثانیه)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = SaffronGoldLight
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(20, 30, 45, 60).forEach { sec ->
                    val selected = turnDurationSec == sec
                    Surface(
                        onClick = {
                            haptics.lightTap()
                            turnDurationSec = sec
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) SaffronGold else Color(0xFF17100B),
                        border = BorderStroke(1.dp, if (selected) SaffronGold else Color(0x44C8A27A)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sher_timer_$sec")
                    ) {
                        Text(
                            text = "${PersianDigits.format(sec)} ث",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (selected) Color(0xFF1F140A) else Color(0xFFF3EAE4),
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                        )
                    }
                }
            }

            Text(
                text = "تعداد راهنما برای هر بازیکن",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = SaffronGoldLight
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (0..3).forEach { count ->
                    val selected = hintsPerPlayer == count
                    Surface(
                        onClick = {
                            haptics.lightTap()
                            hintsPerPlayer = count
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) SaffronGold else Color(0xFF17100B),
                        border = BorderStroke(1.dp, if (selected) SaffronGold else Color(0x44C8A27A)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sher_hints_$count")
                    ) {
                        Text(
                            text = PersianDigits.format(count),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (selected) Color(0xFF1F140A) else Color(0xFFF3EAE4),
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                        )
                    }
                }
            }

            Text(
                text = "مجموعه‌های شعر فعال",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = SaffronGoldLight
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PoetryCollection.entries.forEach { col ->
                    val selected = col in enabledCollections
                    FilterChip(
                        selected = selected,
                        onClick = {
                            haptics.lightTap()
                            enabledCollections = if (selected && enabledCollections.size > 1) {
                                enabledCollections - col
                            } else {
                                enabledCollections + col
                            }
                        },
                        label = { Text(col.labelFa) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF4B361F),
                            selectedLabelColor = SaffronGoldLight,
                            selectedLeadingIconColor = SaffronGold
                        ),
                        modifier = Modifier.testTag("sher_col_${col.wireCode}")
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
                    .testTag("sher_settings_apply_button")
            ) {
                Text(
                    text = "ذخیره تنظیمات شعر یادت نره",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

package com.example.ui.pantomime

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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.TheaterComedy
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.example.game.pantomime.PantomimeCategory
import com.example.game.pantomime.PantomimeConstants
import com.example.game.pantomime.PantomimeRulesConfig
import com.example.ui.components.GameConfigPresetsCard
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight

internal val PANTOMIME_BUILT_IN_PRESETS: List<BuiltInGamePreset> = listOf(
    BuiltInGamePreset(
        tier = GamePresetTier.QUICK,
        labelFa = "سریع",
        hintFa = "۲ دور برای هر تیم، تایمر ۶۰ ثانیه ثابت، بدون جریمه خطا",
        configOverrides = mapOf(
            PantomimeConstants.KEY_ROUNDS_PER_TEAM to "2",
            PantomimeConstants.KEY_TURN_DURATION_SEC to "60",
            PantomimeConstants.KEY_SCALE_TIMER_BY_DIFFICULTY to "false",
            PantomimeConstants.KEY_APPLY_FOUL_PENALTY to "false",
            PantomimeConstants.KEY_ALLOW_ONE_WORD_SWAP to "true"
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.CLASSIC,
        labelFa = "کلاسیک",
        hintFa = "۳ دور، تایمر متناسب با سختی (۶۰/۹۰/۱۲۰ ثانیه) و یک تعویض واژه",
        configOverrides = mapOf(
            PantomimeConstants.KEY_ROUNDS_PER_TEAM to "3",
            PantomimeConstants.KEY_TURN_DURATION_SEC to "90",
            PantomimeConstants.KEY_SCALE_TIMER_BY_DIFFICULTY to "true",
            PantomimeConstants.KEY_APPLY_FOUL_PENALTY to "false",
            PantomimeConstants.KEY_ALLOW_ONE_WORD_SWAP to "true"
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.PRO,
        labelFa = "حرفه‌ای",
        hintFa = "۴ دور رقابتی، تایمر ۷۵ ثانیه، جریمه امتیاز منفی خطا، بدون تعویض",
        configOverrides = mapOf(
            PantomimeConstants.KEY_ROUNDS_PER_TEAM to "4",
            PantomimeConstants.KEY_TURN_DURATION_SEC to "75",
            PantomimeConstants.KEY_SCALE_TIMER_BY_DIFFICULTY to "false",
            PantomimeConstants.KEY_APPLY_FOUL_PENALTY to "true",
            PantomimeConstants.KEY_ALLOW_ONE_WORD_SWAP to "false"
        )
    )
)

internal fun PantomimeRulesConfig.matchingBuiltInTier(): GamePresetTier? = when {
    roundsPerTeam == 2 && turnDurationSec == 60 && !scaleTimerByDifficulty && !applyFoulPenaltyPoint && allowOneWordSwap -> GamePresetTier.QUICK
    roundsPerTeam == 3 && turnDurationSec == 90 && scaleTimerByDifficulty && !applyFoulPenaltyPoint && allowOneWordSwap -> GamePresetTier.CLASSIC
    roundsPerTeam == 4 && turnDurationSec == 75 && !scaleTimerByDifficulty && applyFoulPenaltyPoint && !allowOneWordSwap -> GamePresetTier.PRO
    else -> null
}

/**
 * شیت تنظیمات اختصاصی بازی «پانتومیم» با پیش‌تنظیم‌های سریع / کلاسیک / حرفه‌ای،
 * تعداد دور و تیم‌ها، تایمر اجرا، جریمه خطا و فیلتر ۸ دسته‌بندی واژگان.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PantomimeSettingsSheet(
    currentConfig: PantomimeRulesConfig,
    savedPresets: List<SavedGameConfigPreset> = emptyList(),
    onSavePreset: ((String, PantomimeRulesConfig) -> Unit)? = null,
    onDeletePreset: ((Long) -> Unit)? = null,
    onApply: (PantomimeRulesConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberTabletopHaptics()

    var roundsPerTeam by remember(currentConfig) { mutableIntStateOf(currentConfig.roundsPerTeam) }
    var turnDurationSec by remember(currentConfig) { mutableIntStateOf(currentConfig.turnDurationSec) }
    var scaleTimerByDifficulty by remember(currentConfig) { mutableStateOf(currentConfig.scaleTimerByDifficulty) }
    var applyFoulPenalty by remember(currentConfig) { mutableStateOf(currentConfig.applyFoulPenaltyPoint) }
    var allowWordSwap by remember(currentConfig) { mutableStateOf(currentConfig.allowOneWordSwap) }
    var teamCount by remember(currentConfig) { mutableIntStateOf(currentConfig.teamCount) }
    var enabledCategories by remember(currentConfig) { mutableStateOf(currentConfig.enabledCategories) }

    val draftConfig = remember(
        roundsPerTeam, turnDurationSec, scaleTimerByDifficulty,
        applyFoulPenalty, allowWordSwap, teamCount, enabledCategories
    ) {
        PantomimeRulesConfig(
            roundsPerTeam = roundsPerTeam,
            turnDurationSec = turnDurationSec,
            scaleTimerByDifficulty = scaleTimerByDifficulty,
            applyFoulPenaltyPoint = applyFoulPenalty,
            allowOneWordSwap = allowWordSwap,
            teamCount = teamCount,
            enabledCategories = enabledCategories.ifEmpty { PantomimeCategory.entries.toSet() }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF231316),
        contentColor = Color(0xFFF6EFE7),
        modifier = Modifier.testTag("pantomime_settings_sheet")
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
                        imageVector = Icons.Filled.TheaterComedy,
                        contentDescription = null,
                        tint = SaffronGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "تنظیمات بازی پانتومیم",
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
                builtInPresets = PANTOMIME_BUILT_IN_PRESETS,
                selectedBuiltInTier = draftConfig.matchingBuiltInTier(),
                onApplyBuiltInPreset = { preset ->
                    haptics.lightTap()
                    val merged = draftConfig.toRawConfigMap() + preset.configOverrides
                    PantomimeRulesConfig.fromRawConfigMap(merged).onSuccess { parsed ->
                        roundsPerTeam = parsed.roundsPerTeam
                        turnDurationSec = parsed.turnDurationSec
                        scaleTimerByDifficulty = parsed.scaleTimerByDifficulty
                        applyFoulPenalty = parsed.applyFoulPenaltyPoint
                        allowWordSwap = parsed.allowOneWordSwap
                    }
                },
                onApplyPreset = { preset ->
                    haptics.lightTap()
                    PantomimeRulesConfig.fromRawConfigMap(preset.entries).onSuccess { parsed ->
                        roundsPerTeam = parsed.roundsPerTeam
                        turnDurationSec = parsed.turnDurationSec
                        scaleTimerByDifficulty = parsed.scaleTimerByDifficulty
                        applyFoulPenalty = parsed.applyFoulPenaltyPoint
                        allowWordSwap = parsed.allowOneWordSwap
                        teamCount = parsed.teamCount
                        enabledCategories = parsed.enabledCategories
                    }
                },
                onSavePreset = { name -> onSavePreset?.invoke(name, draftConfig) },
                onDeletePreset = { id -> onDeletePreset?.invoke(id) }
            )

            Text(
                text = "تعداد دور هر تیم",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = SaffronGoldLight
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (2..5).forEach { count ->
                    val selected = roundsPerTeam == count
                    Surface(
                        onClick = {
                            haptics.lightTap()
                            roundsPerTeam = count
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) SaffronGold else Color(0xFF180D10),
                        border = BorderStroke(1.dp, if (selected) SaffronGold else Color(0x44C8A27A)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pantomime_rounds_$count")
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
                text = "مدت زمان ثابت نوبت (ثانیه)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = SaffronGoldLight
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(60, 75, 90, 120).forEach { sec ->
                    val selected = turnDurationSec == sec
                    Surface(
                        onClick = {
                            haptics.lightTap()
                            turnDurationSec = sec
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) SaffronGold else Color(0xFF180D10),
                        border = BorderStroke(1.dp, if (selected) SaffronGold else Color(0x44C8A27A)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pantomime_timer_$sec")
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
                text = "تعداد تیم‌ها",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = SaffronGoldLight
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (2..4).forEach { count ->
                    val selected = teamCount == count
                    Surface(
                        onClick = {
                            haptics.lightTap()
                            teamCount = count
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) SaffronGold else Color(0xFF180D10),
                        border = BorderStroke(1.dp, if (selected) SaffronGold else Color(0x44C8A27A)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pantomime_teams_$count")
                    ) {
                        Text(
                            text = "${PersianDigits.format(count)} تیم",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (selected) Color(0xFF1F140A) else Color(0xFFF3EAE4),
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                        )
                    }
                }
            }

            PantomimeSwitchRow(
                titleFa = "زمان متناسب با سختی واژه",
                subtitleFa = "ساده ۶۰ ثانیه، متوسط ۹۰ ثانیه، سخت ۱۲۰ ثانیه",
                checked = scaleTimerByDifficulty,
                onCheckedChange = {
                    haptics.lightTap()
                    scaleTimerByDifficulty = it
                },
                testTag = "pantomime_scale_timer_switch"
            )

            PantomimeSwitchRow(
                titleFa = "جریمه امتیاز منفی برای خطا",
                subtitleFa = "در صورت رسیدن به سقف خطا، ۱ امتیاز کسر می‌شود",
                checked = applyFoulPenalty,
                onCheckedChange = {
                    haptics.lightTap()
                    applyFoulPenalty = it
                },
                testTag = "pantomime_foul_penalty_switch"
            )

            PantomimeSwitchRow(
                titleFa = "اجازه یک تعویض واژه در نوبت",
                subtitleFa = "اجراکننده می‌تواند یک بار قبل از شروع اجرا واژه را عوض کند",
                checked = allowWordSwap,
                onCheckedChange = {
                    haptics.lightTap()
                    allowWordSwap = it
                },
                testTag = "pantomime_word_swap_switch"
            )

            Text(
                text = "دسته‌بندی‌های فعال واژگان",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = SaffronGoldLight
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PantomimeCategory.entries.forEach { cat ->
                    val selected = cat in enabledCategories
                    FilterChip(
                        selected = selected,
                        onClick = {
                            haptics.lightTap()
                            enabledCategories = if (selected && enabledCategories.size > 1) {
                                enabledCategories - cat
                            } else {
                                enabledCategories + cat
                            }
                        },
                        label = { Text(cat.labelFa) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF4B242B),
                            selectedLabelColor = SaffronGoldLight,
                            selectedLeadingIconColor = SaffronGold
                        ),
                        modifier = Modifier.testTag("pantomime_cat_${cat.wireCode}")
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
                    .testTag("pantomime_settings_apply_button")
            ) {
                Text(
                    text = "ذخیره تنظیمات پانتومیم",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
private fun PantomimeSwitchRow(
    titleFa: String,
    subtitleFa: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF180D10),
        border = BorderStroke(1.dp, Color(0x33C8A27A)),
        modifier = Modifier.fillMaxWidth()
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
                    text = titleFa,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF3EAE4)
                )
                Text(
                    text = subtitleFa,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFBBAEA4)
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF1F140A),
                    checkedTrackColor = SaffronGold
                ),
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

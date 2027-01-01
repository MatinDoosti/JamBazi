package com.example.ui.daberna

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
import com.example.game.daberna.DabernaConstants
import com.example.game.daberna.DabernaDaubMode
import com.example.game.daberna.DabernaRulesConfig
import com.example.game.daberna.DabernaVariant
import com.example.ui.components.GameConfigPresetsCard
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight

internal val DABERNA_BUILT_IN_PRESETS: List<BuiltInGamePreset> = listOf(
    BuiltInGamePreset(
        tier = GamePresetTier.QUICK,
        labelFa = "سریع",
        hintFa = "دبرنای ۶۰ مهره‌ای فشرده با مهره‌گذاری خودکار برای دورهای کوتاه",
        configOverrides = mapOf(
            DabernaConstants.KEY_VARIANT to DabernaVariant.FAST_60.wireCode,
            DabernaConstants.KEY_CARDS_PER_PLAYER to "1",
            DabernaConstants.KEY_DAUB_MODE to DabernaDaubMode.AUTO.wireCode,
            DabernaConstants.KEY_PARTY_CALLER to "false",
            DabernaConstants.KEY_AUTO_DRAW to "true"
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.CLASSIC,
        labelFa = "کلاسیک",
        hintFa = "دبرنای اصیل ۹۰ مهره‌ای با ۱ کارت و مهره‌گذاری دستی هیجان‌انگیز",
        configOverrides = mapOf(
            DabernaConstants.KEY_VARIANT to DabernaVariant.CLASSIC_90.wireCode,
            DabernaConstants.KEY_CARDS_PER_PLAYER to "1",
            DabernaConstants.KEY_DAUB_MODE to DabernaDaubMode.MANUAL.wireCode,
            DabernaConstants.KEY_PARTY_CALLER to "false",
            DabernaConstants.KEY_AUTO_DRAW to "true"
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.PRO,
        labelFa = "حرفه‌ای",
        hintFa = "چندکارته ۹۰ مهره‌ای (۲ کارت هم‌زمان) با مهره‌گذاری دستی",
        configOverrides = mapOf(
            DabernaConstants.KEY_VARIANT to DabernaVariant.MULTI_CARD_90.wireCode,
            DabernaConstants.KEY_CARDS_PER_PLAYER to "2",
            DabernaConstants.KEY_DAUB_MODE to DabernaDaubMode.MANUAL.wireCode,
            DabernaConstants.KEY_PARTY_CALLER to "false",
            DabernaConstants.KEY_AUTO_DRAW to "true"
        )
    )
)

internal fun DabernaRulesConfig.matchingBuiltInTier(): GamePresetTier? = when {
    !partyCallerMode && variant == DabernaVariant.FAST_60 && daubMode == DabernaDaubMode.AUTO && autoDrawEnabled -> GamePresetTier.QUICK
    !partyCallerMode && variant == DabernaVariant.CLASSIC_90 && daubMode == DabernaDaubMode.MANUAL && autoDrawEnabled -> GamePresetTier.CLASSIC
    !partyCallerMode && variant == DabernaVariant.MULTI_CARD_90 && cardsPerPlayer == 2 && daubMode == DabernaDaubMode.MANUAL && autoDrawEnabled -> GamePresetTier.PRO
    else -> null
}

/**
 * شیت تنظیمات اختصاصی بازی «دبرنا» با پیش‌تنظیم‌های سریع / کلاسیک / حرفه‌ای،
 * تعداد کارت، نحوه مهره‌گذاری، حالت مجری دورهمی و قرعه‌کشی خودکار.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DabernaSettingsSheet(
    currentConfig: DabernaRulesConfig,
    savedPresets: List<SavedGameConfigPreset> = emptyList(),
    onSavePreset: ((String, DabernaRulesConfig) -> Unit)? = null,
    onDeletePreset: ((Long) -> Unit)? = null,
    onApply: (DabernaRulesConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberTabletopHaptics()
    var variant by remember(currentConfig) { mutableStateOf(currentConfig.variant) }
    var cardsPerPlayer by remember(currentConfig) { mutableIntStateOf(currentConfig.cardsPerPlayer.coerceIn(1, 3)) }
    var daubMode by remember(currentConfig) { mutableStateOf(currentConfig.daubMode) }
    var partyCallerMode by remember(currentConfig) { mutableStateOf(currentConfig.partyCallerMode) }
    var autoDrawEnabled by remember(currentConfig) { mutableStateOf(currentConfig.autoDrawEnabled) }

    val draftConfig = remember(variant, cardsPerPlayer, daubMode, partyCallerMode, autoDrawEnabled) {
        DabernaRulesConfig(
            variant = variant,
            cardsPerPlayer = if (variant == DabernaVariant.MULTI_CARD_90) cardsPerPlayer.coerceIn(2, 3) else 1,
            daubMode = daubMode,
            partyCallerMode = partyCallerMode,
            autoDrawEnabled = autoDrawEnabled
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF231810),
        contentColor = Color(0xFFF6EFE7),
        modifier = Modifier.testTag("daberna_settings_sheet")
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
                        imageVector = Icons.Filled.Casino,
                        contentDescription = null,
                        tint = SaffronGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "تنظیمات بازی دبرنا",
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
                builtInPresets = DABERNA_BUILT_IN_PRESETS,
                selectedBuiltInTier = draftConfig.matchingBuiltInTier(),
                onApplyBuiltInPreset = { preset ->
                    haptics.lightTap()
                    DabernaRulesConfig.fromRawConfigMap(preset.configOverrides).onSuccess { parsed ->
                        variant = parsed.variant
                        cardsPerPlayer = parsed.cardsPerPlayer
                        daubMode = parsed.daubMode
                        partyCallerMode = parsed.partyCallerMode
                        autoDrawEnabled = parsed.autoDrawEnabled
                    }
                },
                onApplyPreset = { preset ->
                    haptics.lightTap()
                    DabernaRulesConfig.fromRawConfigMap(preset.entries).onSuccess { parsed ->
                        variant = parsed.variant
                        cardsPerPlayer = parsed.cardsPerPlayer
                        daubMode = parsed.daubMode
                        partyCallerMode = parsed.partyCallerMode
                        autoDrawEnabled = parsed.autoDrawEnabled
                    }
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
                DabernaVariant.entries.forEach { option ->
                    val selected = variant == option
                    Surface(
                        onClick = {
                            haptics.lightTap()
                            variant = option
                            cardsPerPlayer = option.defaultCardsPerPlayer
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) Color(0xFF422C1A) else Color(0xFF18110C),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) SaffronGold else Color(0x44C8A27A)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("daberna_variant_${option.name}")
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

            if (variant == DabernaVariant.MULTI_CARD_90 && !partyCallerMode) {
                Text(
                    text = "تعداد کارت هر بازیکن",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = SaffronGoldLight
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(2, 3).forEach { count ->
                        val selected = cardsPerPlayer == count
                        Surface(
                            onClick = {
                                haptics.lightTap()
                                cardsPerPlayer = count
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) SaffronGold else Color(0xFF18110C),
                            border = BorderStroke(1.dp, if (selected) SaffronGold else Color(0x44C8A27A)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("daberna_cards_$count")
                        ) {
                            Text(
                                text = "${PersianDigits.format(count)} کارت",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (selected) Color(0xFF1F140A) else Color(0xFFF3EAE4),
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = "نحوه مهره‌گذاری",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = SaffronGoldLight
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DabernaDaubMode.entries.forEach { mode ->
                    val selected = daubMode == mode
                    Surface(
                        onClick = {
                            haptics.lightTap()
                            daubMode = mode
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) Color(0xFF422C1A) else Color(0xFF18110C),
                        border = BorderStroke(1.dp, if (selected) SaffronGold else Color(0x44C8A27A)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("daberna_daub_${mode.name}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = mode.titleFa,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (selected) SaffronGoldLight else Color(0xFFF3EAE4)
                            )
                        }
                    }
                }
            }

            DabernaSwitchRow(
                titleFa = "قرعه‌کشی خودکار مهره‌ها",
                subtitleFa = "مهره‌ها به‌صورت منظم و بدون نیاز به ضربه دستی خارج شوند",
                checked = autoDrawEnabled,
                onCheckedChange = {
                    haptics.lightTap()
                    autoDrawEnabled = it
                },
                testTag = "daberna_autodraw_switch"
            )

            DabernaSwitchRow(
                titleFa = "حالت مجری دورهمی (بدون کارت دیجیتال)",
                subtitleFa = "فقط دستگاه گوشی به‌عنوان کیسه مهره و تخته اصلی عمل می‌کند",
                checked = partyCallerMode,
                onCheckedChange = {
                    haptics.lightTap()
                    partyCallerMode = it
                },
                testTag = "daberna_party_caller_switch"
            )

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
                    .testTag("daberna_settings_apply_button")
            ) {
                Text(
                    text = "ذخیره تنظیمات دبرنا",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
private fun DabernaSwitchRow(
    titleFa: String,
    subtitleFa: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF18110C),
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

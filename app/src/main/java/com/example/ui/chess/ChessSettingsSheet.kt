package com.example.ui.chess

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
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
import com.example.game.chess.ChessBoardPalette
import com.example.game.chess.ChessConstants
import com.example.game.chess.ChessRulesConfig
import com.example.game.chess.ChessVariant
import com.example.ui.components.GameConfigPresetsCard
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight

internal val CHESS_BUILT_IN_PRESETS: List<BuiltInGamePreset> = listOf(
    BuiltInGamePreset(
        tier = GamePresetTier.QUICK,
        labelFa = "سریع",
        hintFa = "بلیتس ۳ دقیقه + ۲ ثانیه پاداش برای بازی پرهیجان",
        configOverrides = mapOf(
            ChessConstants.KEY_VARIANT to ChessVariant.BLITZ_3_2.wireCode
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.CLASSIC,
        labelFa = "کلاسیک",
        hintFa = "شطرنج استاندارد بدون محدودیت ساعت و با چیدمان اصلی",
        configOverrides = mapOf(
            ChessConstants.KEY_VARIANT to ChessVariant.CLASSIC.wireCode
        )
    ),
    BuiltInGamePreset(
        tier = GamePresetTier.PRO,
        labelFa = "حرفه‌ای",
        hintFa = "شطرنج ۹۶۰ (فیشر رندوم) با چیدمان تصادفی ردیف اول",
        configOverrides = mapOf(
            ChessConstants.KEY_VARIANT to ChessVariant.CHESS960.wireCode
        )
    )
)

internal fun ChessRulesConfig.matchingBuiltInTier(): GamePresetTier? = when (variant) {
    ChessVariant.BLITZ_3_2 -> GamePresetTier.QUICK
    ChessVariant.CLASSIC -> GamePresetTier.CLASSIC
    ChessVariant.CHESS960 -> GamePresetTier.PRO
    else -> null
}

/**
 * شیت تنظیمات اختصاصی بازی «شطرنج» با پیش‌تنظیم‌های آماده سریع / کلاسیک / حرفه‌ای،
 * انتخاب گونه (کلاسیک، بلیتس ۳+۲، رپید ۱۰+۰، شطرنج ۹۶۰)، پالت تخته و چرخش خودکار در دونفره.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChessSettingsSheet(
    currentConfig: ChessRulesConfig,
    savedPresets: List<SavedGameConfigPreset> = emptyList(),
    onSavePreset: ((String, ChessRulesConfig) -> Unit)? = null,
    onDeletePreset: ((Long) -> Unit)? = null,
    onApply: (ChessRulesConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberTabletopHaptics()
    var selectedVariant by remember(currentConfig) { mutableStateOf(currentConfig.variant) }
    var selectedPalette by remember(currentConfig) { mutableStateOf(currentConfig.boardPalette) }
    var autoRotateBoard by remember(currentConfig) { mutableStateOf(currentConfig.autoRotatePassAndPlay) }

    val draftConfig = remember(currentConfig, selectedVariant, selectedPalette, autoRotateBoard) {
        currentConfig.copy(
            variant = selectedVariant,
            boardPalette = selectedPalette,
            autoRotatePassAndPlay = autoRotateBoard
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF1D120C),
        contentColor = Color(0xFFFFF4E0),
        modifier = Modifier.testTag("chess_settings_sheet")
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
                        imageVector = Icons.Filled.GridView,
                        contentDescription = null,
                        tint = SaffronGoldLight,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "تنظیمات شطرنج",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = SaffronGoldLight
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("chess_settings_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "بستن",
                        tint = Color(0xFFFFF0D4)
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
                    builtInPresets = CHESS_BUILT_IN_PRESETS,
                    selectedBuiltInTier = draftConfig.matchingBuiltInTier(),
                    onApplyBuiltInPreset = { preset ->
                        haptics.lightTap()
                        ChessVariant.fromWireCode(preset.configOverrides[ChessConstants.KEY_VARIANT])
                            .let { selectedVariant = it }
                    },
                    onApplyPreset = { preset ->
                        haptics.lightTap()
                        ChessRulesConfig.fromRawConfigMap(preset.entries)
                            .getOrNull()
                            ?.let { parsed ->
                                selectedVariant = parsed.variant
                                selectedPalette = parsed.boardPalette
                                autoRotateBoard = parsed.autoRotatePassAndPlay
                            }
                    },
                    onSavePreset = { name -> onSavePreset?.invoke(name, draftConfig) },
                    onDeletePreset = { id -> onDeletePreset?.invoke(id) }
                )

                Text(
                    text = "زمان‌بندی و گونه بازی",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = SaffronGoldLight
                )

                ChessVariant.entries.forEach { variant ->
                    val isSelected = selectedVariant == variant
                    Surface(
                        onClick = {
                            haptics.lightTap()
                            selectedVariant = variant
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) Color(0xFF3A2417) else Color(0xFF281911),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) SaffronGold else Color(0x33F3D5A5)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chess_variant_${variant.wireCode}")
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
                                    color = Color(0xFFFFF8EB)
                                )
                                Text(
                                    text = variant.subtitleFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFDCC9AE)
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
                    text = "طرح و رنگ صفحه",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = SaffronGoldLight
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChessBoardPalette.entries.forEach { palette ->
                        val isSelected = selectedPalette == palette
                        Surface(
                            onClick = {
                                haptics.lightTap()
                                selectedPalette = palette
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) Color(0xFF3A2417) else Color(0xFF281911),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) SaffronGold else Color(0x33F3D5A5)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chess_palette_${palette.wireCode}")
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .background(Color(palette.lightSquareHex), RoundedCornerShape(3.dp))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .background(Color(palette.darkSquareHex), RoundedCornerShape(3.dp))
                                    )
                                }
                                Text(
                                    text = palette.titleFa.substringBefore(" "),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFFF8EB)
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF281911),
                    border = BorderStroke(1.dp, Color(0x33F3D5A5)),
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
                                text = "چرخش خودکار تخته (دونفره)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFFF8EB)
                            )
                            Text(
                                text = "در حالت یک‌گوشی، صفحه پس از هر حرکت برای بازیکن بعدی می‌چرخد.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFDCC9AE)
                            )
                        }
                        Switch(
                            checked = autoRotateBoard,
                            onCheckedChange = {
                                haptics.lightTap()
                                autoRotateBoard = it
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF1D120C),
                                checkedTrackColor = SaffronGold
                            ),
                            modifier = Modifier.testTag("chess_auto_rotate_switch")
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
                    .testTag("chess_settings_apply")
            ) {
                Text(
                    text = "اعمال تنظیمات شطرنج",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

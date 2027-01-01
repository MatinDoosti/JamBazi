package com.example.ui.dotsandboxes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.core.util.PersianDigits
import com.example.domain.model.BotDifficulty
import com.example.game.dotsandboxes.DotsAndBoxesConfig
import com.example.game.dotsandboxes.DotsAndBoxesConstants
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight

/**
 * پنجره راه‌اندازی بازی تک‌نفره (Solo vs AI) برای «نقطه و خط».
 */
@Composable
fun SoloDotsAndBoxesSetupDialog(
    initialBotDifficulty: BotDifficulty = BotDifficulty.MEDIUM,
    onStart: (totalPlayers: Int, difficulty: BotDifficulty, config: DotsAndBoxesConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberTabletopHaptics()
    var totalPlayers by remember { mutableIntStateOf(2) }
    var difficulty by remember { mutableStateOf(initialBotDifficulty) }
    var gridSize by remember { mutableIntStateOf(DotsAndBoxesConstants.DEFAULT_GRID_SIZE) }
    var turnTimerSec by remember { mutableIntStateOf(0) }

    val draftConfig = remember(gridSize, turnTimerSec) {
        DotsAndBoxesConfig(
            dotsRows = gridSize,
            dotsCols = gridSize,
            turnTimeLimitMs = if (turnTimerSec == 0) null else turnTimerSec * 1_000L
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF1A1410),
            border = BorderStroke(1.2.dp, SaffronGold.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("solo_dots_and_boxes_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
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
                            imageVector = Icons.Filled.GridOn,
                            contentDescription = null,
                            tint = SaffronGoldLight
                        )
                        Text(
                            text = "نقطه و خط تک‌نفره",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = SaffronGoldLight
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "بستن",
                            tint = Color(0xFFFFF4D6)
                        )
                    }
                }

                // Quick / Classic / Pro chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        Triple("سریع", 4, 15),
                        Triple("کلاسیک", 5, 0),
                        Triple("حرفه‌ای", 7, 30)
                    ).forEach { (label, side, timer) ->
                        val selected = gridSize == side && turnTimerSec == timer
                        Surface(
                            onClick = {
                                haptics.lightTap()
                                gridSize = side
                                turnTimerSec = timer
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) Color(0xFF332616) else Color(0xFF251D19),
                            border = BorderStroke(
                                if (selected) 1.4.dp else 0.8.dp,
                                if (selected) SaffronGold else Color(0x33FDE68A)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("solo_db_preset_${side}")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) SaffronGoldLight else Color(0xFFE7DAC3),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "تعداد بازیکنان",
                    style = MaterialTheme.typography.labelLarge,
                    color = SaffronGoldLight
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(2, 3, 4).forEach { count ->
                        val selected = totalPlayers == count
                        Surface(
                            onClick = {
                                haptics.lightTap()
                                totalPlayers = count
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) Color(0xFF332616) else Color(0xFF251D19),
                            border = BorderStroke(
                                if (selected) 1.4.dp else 0.8.dp,
                                if (selected) SaffronGold else Color(0x33FDE68A)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("solo_card_${count}p_chip")
                        ) {
                            Text(
                                text = "${PersianDigits.format(count)} نفر",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) SaffronGoldLight else Color(0xFFE7DAC3),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "اندازه صفحه",
                    style = MaterialTheme.typography.labelLarge,
                    color = SaffronGoldLight
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DotsAndBoxesConstants.ALLOWED_GRID_SIZES.forEach { size ->
                        val selected = gridSize == size
                        Surface(
                            onClick = {
                                haptics.lightTap()
                                gridSize = size
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) Color(0xFF332616) else Color(0xFF251D19),
                            border = BorderStroke(
                                if (selected) 1.4.dp else 0.8.dp,
                                if (selected) SaffronGold else Color(0x33FDE68A)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("solo_db_grid_$size")
                        ) {
                            Text(
                                text = "${PersianDigits.format(size)}×${PersianDigits.format(size)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) SaffronGoldLight else Color(0xFFE7DAC3),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "سطح هوش مصنوعی",
                    style = MaterialTheme.typography.labelLarge,
                    color = SaffronGoldLight
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BotDifficulty.entries.forEach { level ->
                        val selected = difficulty == level
                        val label = when (level) {
                            BotDifficulty.EASY -> "آسان"
                            BotDifficulty.MEDIUM -> "متوسط"
                            BotDifficulty.HARD -> "سخت"
                        }
                        Surface(
                            onClick = {
                                haptics.lightTap()
                                difficulty = level
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) Color(0xFF332616) else Color(0xFF251D19),
                            border = BorderStroke(
                                if (selected) 1.4.dp else 0.8.dp,
                                if (selected) SaffronGold else Color(0x33FDE68A)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("solo_db_diff_${level.name}")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) SaffronGoldLight else Color(0xFFE7DAC3),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        haptics.accentPulse()
                        onStart(totalPlayers, difficulty, draftConfig)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SaffronGold,
                        contentColor = Color(0xFF1A1205)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("solo_card_start_button")
                ) {
                    Text(
                        text = "شروع نبرد نقطه و خط",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
    }
}

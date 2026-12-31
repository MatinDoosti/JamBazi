package com.example.ui.uno

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Button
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.core.util.PersianDigits
import com.example.domain.model.BotDifficulty
import com.example.game.uno.UnoConfig
import com.example.game.uno.UnoMode
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight

/**
 * پنجره راه‌اندازی بازی تک‌نفره (Solo vs AI) برای «اونو» با پشتیبانی از هر ۵ حالت بازی.
 */
@Composable
fun SoloUnoSetupDialog(
    initialBotDifficulty: BotDifficulty = BotDifficulty.MEDIUM,
    onStart: (totalPlayers: Int, difficulty: BotDifficulty, config: UnoConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberTabletopHaptics()
    var totalPlayers by remember { mutableIntStateOf(4) }
    var difficulty by remember { mutableStateOf(initialBotDifficulty) }
    var mode by remember { mutableStateOf(UnoMode.PARTY_STACKING) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF191418),
            border = BorderStroke(1.2.dp, SaffronGold.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("solo_uno_setup_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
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
                            imageVector = Icons.Filled.Style,
                            contentDescription = null,
                            tint = SaffronGoldLight
                        )
                        Text(
                            text = "اونو تک‌نفره",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = SaffronGoldLight
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "بستن", tint = Color(0xFFFFF4D6))
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("تعداد بازیکنان", style = MaterialTheme.typography.labelLarge, color = SaffronGoldLight)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(2, 3, 4, 6).forEach { count ->
                            val selected = totalPlayers == count
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) Color(0xFF332616) else Color(0xFF251E24),
                                border = BorderStroke(if (selected) 1.4.dp else 0.8.dp, if (selected) SaffronGold else Color(0x33FDE68A)),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        haptics.lightTap()
                                        totalPlayers = count
                                    }
                                    .testTag("solo_uno_players_$count")
                            ) {
                                Text(
                                    text = "${PersianDigits.toPersianDigits(count.toString())} نفر",
                                    color = if (selected) SaffronGoldLight else Color(0xFFE7DAC4),
                                    fontWeight = if (selected) FontWeight.Black else FontWeight.Medium,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                                )
                            }
                        }
                    }

                    Text("حالت بازی", style = MaterialTheme.typography.labelLarge, color = SaffronGoldLight)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        UnoMode.entries.forEach { option ->
                            val selected = mode == option
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) Color(0xFF332616) else Color(0xFF251E24),
                                border = BorderStroke(if (selected) 1.4.dp else 0.8.dp, if (selected) SaffronGold else Color(0x33FDE68A)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        haptics.lightTap()
                                        mode = option
                                    }
                                    .testTag("solo_uno_mode_${option.wireCode}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = option.titleFa,
                                        color = if (selected) SaffronGoldLight else Color(0xFFE7DAC4),
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = option.shortSummaryFa,
                                        color = Color(0xFFCBBFD2),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Text("سطح ربات‌ها", style = MaterialTheme.typography.labelLarge, color = SaffronGoldLight)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        BotDifficulty.entries.forEach { diff ->
                            val selected = difficulty == diff
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) Color(0xFF332616) else Color(0xFF251E24),
                                border = BorderStroke(if (selected) 1.4.dp else 0.8.dp, if (selected) SaffronGold else Color(0x33FDE68A)),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        haptics.lightTap()
                                        difficulty = diff
                                    }
                                    .testTag("solo_uno_diff_${diff.name}")
                            ) {
                                Text(
                                    text = diff.titleFa,
                                    color = if (selected) SaffronGoldLight else Color(0xFFE7DAC4),
                                    fontWeight = if (selected) FontWeight.Black else FontWeight.Medium,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        haptics.accentPulse()
                        onStart(
                            totalPlayers,
                            difficulty,
                            UnoConfig(mode = mode)
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("solo_uno_start_button")
                ) {
                    Text(
                        text = "شروع بازی",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
    }
}

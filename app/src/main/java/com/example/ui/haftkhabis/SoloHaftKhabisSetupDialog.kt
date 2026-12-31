package com.example.ui.haftkhabis

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.game.haftkhabis.HaftKhabisConfig
import com.example.game.haftkhabis.HaftKhabisMode
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldLight

/**
 * پنجره راه‌اندازی بازی تک‌نفره (Solo vs AI) برای «هفت خبیث».
 */
@Composable
fun SoloHaftKhabisSetupDialog(
    initialBotDifficulty: BotDifficulty = BotDifficulty.MEDIUM,
    onStart: (totalPlayers: Int, difficulty: BotDifficulty, config: HaftKhabisConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = rememberTabletopHaptics()
    var totalPlayers by remember { mutableIntStateOf(4) }
    var difficulty by remember { mutableStateOf(initialBotDifficulty) }
    var mode by remember { mutableStateOf(HaftKhabisMode.STANDARD_IRANIAN) }
    var penaltyLimit by remember { mutableIntStateOf(0) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF1A1412),
            border = BorderStroke(1.2.dp, SaffronGold.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("solo_haft_khabis_setup_dialog")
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
                            text = "هفت خبیث تک‌نفره",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = SaffronGoldLight
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "بستن", tint = Color(0xFFFFF4D6))
                    }
                }

                Text("تعداد بازیکنان", style = MaterialTheme.typography.labelLarge, color = SaffronGoldLight)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(2, 3, 4, 6).forEach { count ->
                        val selected = totalPlayers == count
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) Color(0xFF332616) else Color(0xFF251D19),
                            border = BorderStroke(if (selected) 1.4.dp else 0.8.dp, if (selected) SaffronGold else Color(0x33FDE68A)),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    haptics.lightTap()
                                    totalPlayers = count
                                }
                                .testTag("solo_hk_players_$count")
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
                    HaftKhabisMode.entries.forEach { option ->
                        val selected = mode == option
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) Color(0xFF332616) else Color(0xFF251D19),
                            border = BorderStroke(if (selected) 1.4.dp else 0.8.dp, if (selected) SaffronGold else Color(0x33FDE68A)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    haptics.lightTap()
                                    mode = option
                                    if (option == HaftKhabisMode.NEGATIVE_POINTS && penaltyLimit == 0) {
                                        penaltyLimit = 100
                                    }
                                }
                                .testTag("solo_hk_mode_${option.wireCode}")
                        ) {
                            Text(
                                text = option.titleFa,
                                color = if (selected) SaffronGoldLight else Color(0xFFE7DAC4),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                Text("سطح ربات‌ها", style = MaterialTheme.typography.labelLarge, color = SaffronGoldLight)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    BotDifficulty.entries.forEach { diff ->
                        val selected = difficulty == diff
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) Color(0xFF332616) else Color(0xFF251D19),
                            border = BorderStroke(if (selected) 1.4.dp else 0.8.dp, if (selected) SaffronGold else Color(0x33FDE68A)),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    haptics.lightTap()
                                    difficulty = diff
                                }
                                .testTag("solo_hk_diff_${diff.name}")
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

                Button(
                    onClick = {
                        haptics.accentPulse()
                        onStart(
                            totalPlayers,
                            difficulty,
                            HaftKhabisConfig(
                                mode = mode,
                                penaltyLimit = penaltyLimit
                            )
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("solo_hk_start_button")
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

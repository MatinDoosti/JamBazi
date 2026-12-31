package com.example.ui.dastehjoor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.core.util.PersianDigits
import com.example.domain.model.BotDifficulty
import com.example.game.dastehjoor.DastehJoorConfig
import com.example.game.dastehjoor.DastehJoorMode

/**
 * پنجره شروع مستقیم بازی تک‌نفره «دسته‌جور» با ربات‌های ۳ سطحی (سرعت واکنش انسانی).
 */
@Composable
fun SoloDastehJoorSetupDialog(
    onDismiss: () -> Unit,
    onStart: (botCount: Int, config: DastehJoorConfig, difficulty: BotDifficulty) -> Unit
) {
    var selectedBotCount by remember { mutableIntStateOf(4) } // 5 total players
    var selectedDifficulty by remember { mutableStateOf(BotDifficulty.MEDIUM) }
    var selectedMode by remember { mutableStateOf(DastehJoorMode.CLASSIC) }
    var bluffEnabled by remember { mutableStateOf(false) }
    var totalRounds by remember { mutableIntStateOf(5) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "شروع تک‌نفره «دسته‌جور»",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("حالت بازی:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                DastehJoorMode.entries.forEach { mode ->
                    val sel = selectedMode == mode
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedMode = mode }
                            .testTag("solo_dj_mode_${mode.wireCode}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (sel) Color(0xFFD1FAE5) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(if (sel) 2.dp else 1.dp, if (sel) Color(0xFF059669) else Color.Transparent)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(mode.titleFa, fontWeight = FontWeight.ExtraBold, color = if (sel) Color(0xFF064E3B) else MaterialTheme.colorScheme.onSurface)
                            Text(mode.subtitleFa, style = MaterialTheme.typography.labelSmall, color = if (sel) Color(0xFF065F46) else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("حالت بلوف («دست!» دروغی)", fontWeight = FontWeight.Bold)
                    Switch(checked = bluffEnabled, onCheckedChange = { bluffEnabled = it })
                }

                Text("تعداد ربات‌ها (${PersianDigits.format(selectedBotCount + 1)} نفر کل):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(2, 3, 4, 5, 6, 7).forEach { bots ->
                        val sel = selectedBotCount == bots
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedBotCount = bots },
                            shape = RoundedCornerShape(10.dp),
                            color = if (sel) Color(0xFF059669) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        ) {
                            Text(
                                text = PersianDigits.format(bots),
                                fontWeight = FontWeight.Black,
                                textAlign = TextAlign.Center,
                                color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }

                Text("تعداد دور:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(3, 5, 7).forEach { r ->
                        val sel = totalRounds == r
                        Surface(
                            modifier = Modifier.weight(1f).clickable { totalRounds = r },
                            shape = RoundedCornerShape(10.dp),
                            color = if (sel) Color(0xFFD97706) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        ) {
                            Text(
                                text = "${PersianDigits.format(r)} دور",
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }

                Text("سختی و سرعت واکنش ربات‌ها:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    BotDifficulty.entries.forEach { diff ->
                        val sel = selectedDifficulty == diff
                        Surface(
                            modifier = Modifier.weight(1f).clickable { selectedDifficulty = diff },
                            shape = RoundedCornerShape(10.dp),
                            color = if (sel) Color(0xFF047857) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        ) {
                            Text(
                                text = diff.titleFa,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cfg = DastehJoorConfig(
                        mode = selectedMode,
                        bluffEnabled = bluffEnabled,
                        totalRounds = totalRounds,
                        turnTimerSec = if (selectedMode == DastehJoorMode.FAST_SIMULTANEOUS) 8 else 10
                    )
                    onStart(selectedBotCount, cfg, selectedDifficulty)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669), contentColor = Color.White),
                modifier = Modifier.testTag("solo_dj_start_button")
            ) {
                Text("شروع بازی", fontWeight = FontWeight.Black)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}

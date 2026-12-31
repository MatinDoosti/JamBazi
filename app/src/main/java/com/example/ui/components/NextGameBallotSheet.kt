package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.gameapi.GameMetadata
import com.example.core.util.PersianDigits
import com.example.governance.NextGameVoteState
import com.example.governance.PlayerId
import com.example.governance.RoomGovernanceConstants
import com.example.ui.feedback.rememberTabletopHaptics
import com.example.ui.theme.SaffronGold

/**
 * شیت «رأی بازی بعدی» داخل همان اتاق (بدون قطع اتصال شبکه یا اتصال مجدد Raft/SAS).
 * - اگر رأی‌گیری فعالی باز نباشد: نمایش ۴ بازی پیشنهادی متناسب با تعداد بازیکنان و انتخاب ۲ تا ۴ گزینه.
 * - اگر رأی‌گیری باز باشد: نمایش شمارش زنده آرا، دکمه‌های رأی تک‌لمسی و نتیجه نهایی.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NextGameBallotSheet(
    localPlayerId: PlayerId,
    availableGames: List<GameMetadata>,
    suggestedGames: List<GameMetadata>,
    activeVote: NextGameVoteState?,
    onProposeVote: (candidateGameIds: List<String>) -> Unit,
    onCastVote: (voteId: String, selectedGameId: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberTabletopHaptics()
    val gamesById = remember(availableGames) { availableGames.associateBy { it.id } }

    var selectedDraftIds by remember(suggestedGames) {
        mutableStateOf(
            suggestedGames
                .take(RoomGovernanceConstants.MAX_NEXT_GAME_CANDIDATES)
                .map { it.id }
                .toSet()
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = shellOverlayColor(),
        contentColor = shellPrimaryTextColor(),
        modifier = modifier.testTag("next_game_ballot_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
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
                        imageVector = Icons.Filled.HowToVote,
                        contentDescription = null,
                        tint = SaffronGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = if (activeVote != null && activeVote.isOpen) {
                            "رأی‌گیری بازی بعدی در حال انجام"
                        } else {
                            "انتخاب و رأی بازی بعدی"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = shellPrimaryTextColor()
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("next_game_ballot_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "بستن",
                        tint = shellSecondaryTextColor()
                    )
                }
            }

            if (activeVote != null && activeVote.isOpen) {
                val tallies = activeVote.tallies()
                val totalEligible = activeVote.eligibleVoters.size.coerceAtLeast(1)
                val myChoice = activeVote.votes[localPlayerId]

                Text(
                    text = "${PersianDigits.format(activeVote.votes.size)} از ${PersianDigits.format(totalEligible)} بازیکن رأی داده‌اند",
                    style = MaterialTheme.typography.bodySmall,
                    color = shellSecondaryTextColor()
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    activeVote.candidateGameIds.forEach { gameId ->
                        val meta = gamesById[gameId]
                        val votesForGame = tallies[gameId] ?: 0
                        val ratio = (votesForGame.toFloat() / totalEligible.toFloat()).coerceIn(0f, 1f)
                        val isMyPick = myChoice == gameId

                        Surface(
                            onClick = {
                                if (myChoice == null) {
                                    haptics.lightTap()
                                    onCastVote(activeVote.voteId, gameId)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isMyPick) Color(0xFF2B3A24) else shellPanelColor(),
                            border = BorderStroke(
                                width = if (isMyPick) 1.6.dp else 1.dp,
                                color = if (isMyPick) Color(0xFF4ADE80) else shellBrassBorderColor(0.55f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("next_game_vote_option_$gameId")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (isMyPick) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = "رأی شما",
                                                tint = Color(0xFF4ADE80),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Text(
                                            text = meta?.titleFa ?: gameId,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = shellPrimaryTextColor(),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "${PersianDigits.format(votesForGame)} رأی",
                                        style = shellTightTextStyle(MaterialTheme.typography.labelLarge, tabularNums = true),
                                        fontWeight = FontWeight.Bold,
                                        color = SaffronGold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    color = if (isMyPick) Color(0xFF4ADE80) else SaffronGold,
                                    trackColor = Color(0x33FFFFFF),
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "۲ تا ۴ بازی متناسب با تعداد بازیکنان فعلی را انتخاب کنید تا همگی بدون خروج از اتاق رأی دهند.",
                    style = MaterialTheme.typography.bodySmall,
                    color = shellSecondaryTextColor()
                )

                val candidatePool = remember(suggestedGames, availableGames) {
                    (suggestedGames + availableGames).distinctBy { it.id }.take(8)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    candidatePool.forEach { game ->
                        val isSelected = game.id in selectedDraftIds
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                haptics.lightTap()
                                selectedDraftIds = when {
                                    isSelected -> selectedDraftIds - game.id
                                    selectedDraftIds.size < RoomGovernanceConstants.MAX_NEXT_GAME_CANDIDATES ->
                                        selectedDraftIds + game.id
                                    else -> selectedDraftIds
                                }
                            },
                            label = {
                                Text(
                                    text = "${game.titleFa} • ${game.playerLimit.badgeTextFa}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("next_game_candidate_${game.id}")
                        )
                    }
                }

                val validCount = selectedDraftIds.size in
                    RoomGovernanceConstants.MIN_NEXT_GAME_CANDIDATES..RoomGovernanceConstants.MAX_NEXT_GAME_CANDIDATES

                Button(
                    onClick = {
                        haptics.accentPulse()
                        onProposeVote(selectedDraftIds.toList())
                    },
                    enabled = validCount,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("start_next_game_vote_button")
                ) {
                    Icon(Icons.Filled.HowToVote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "شروع رأی‌گیری (${PersianDigits.format(selectedDraftIds.size)} بازی)",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

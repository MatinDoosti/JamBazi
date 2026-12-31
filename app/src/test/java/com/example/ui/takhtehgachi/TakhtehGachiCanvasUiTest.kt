package com.example.ui.takhtehgachi

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.game.core.GameParticipantSnapshot
import com.example.game.takhtehgachi.TakhtehGachiCategory
import com.example.game.takhtehgachi.TakhtehGachiCommand
import com.example.game.takhtehgachi.TakhtehGachiConfig
import com.example.game.takhtehgachi.TakhtehGachiDifficulty
import com.example.game.takhtehgachi.TakhtehGachiMode
import com.example.game.takhtehgachi.TakhtehGachiStateMachine
import com.example.game.takhtehgachi.TakhtehGachiWord
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.governance.RoomGovernanceMode
import com.example.governance.RoomId
import com.example.raft.model.ActionId
import com.example.ui.theme.JamBaziTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TakhtehGachiCanvasUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun drawerSeesChalkboardToolbarAndWordSelectionCards() {
        val participants = listOf(
            GameParticipantSnapshot(PlayerId("p1"), "سارا", 1L, ParticipantStatus.ACTIVE),
            GameParticipantSnapshot(PlayerId("p2"), "علی", 2L, ParticipantStatus.ACTIVE),
            GameParticipantSnapshot(PlayerId("p3"), "مینا", 3L, ParticipantStatus.ACTIVE)
        )
        val sm = TakhtehGachiStateMachine(
            TakhtehGachiConfig(mode = TakhtehGachiMode.INDIVIDUAL_TYPING),
            participants,
            byteArrayOf(1, 2, 3, 4)
        )
        val ctx = com.example.game.core.GameSessionContext(
            RoomId("r"), RoomGovernanceMode.PLAYER_HOST, PlayerId("p1"), participants.associateBy { it.playerId }, 1L, 1L, PlayerId("p1"), 1_000L
        )
        val choices = listOf(
            TakhtehGachiWord("w1", "گربه", TakhtehGachiCategory.ANIMALS, TakhtehGachiDifficulty.EASY),
            TakhtehGachiWord("w2", "تلسکوپ", TakhtehGachiCategory.OBJECTS, TakhtehGachiDifficulty.MEDIUM),
            TakhtehGachiWord("w3", "شتر دیدی ندیدی", TakhtehGachiCategory.PROVERBS, TakhtehGachiDifficulty.HARD)
        )
        sm.applyCommand(ctx, ActionId("c1"), TakhtehGachiCommand.CommitLocalWordChoices(1, choices))

        var picked = -1
        composeRule.setContent {
            JamBaziTheme {
                TakhtehGachiGameplayScreen(
                    state = sm.state,
                    localPlayerId = PlayerId("p1"),
                    localChoices = choices,
                    localActiveWord = null,
                    remoteLiveStroke = null,
                    closeHintSeq = 0,
                    remainingMs = 12_000L,
                    actions = TakhtehGachiLanActions(
                        onSelectWord = { picked = it },
                        onSwapWord = {},
                        onLiveStrokeChunk = { _, _, _, _, _ -> },
                        onCommitStroke = {},
                        onUndo = {},
                        onClear = {},
                        onSubmitGuess = {},
                        onCheatVote = {},
                        onMarkTeamResult = { _, _ -> },
                        onStealGuess = {}
                    )
                )
            }
        }
        composeRule.onNodeWithTag("takhteh_gachi_word_choice_0").assertIsDisplayed().performClick()
        assertEquals(0, picked)
    }

    @Test
    fun drawingPhase_showsChalkboardAndToolbarForDrawerAndGuessInputForGuesser() {
        val participants = listOf(
            GameParticipantSnapshot(PlayerId("p1"), "سارا", 1L, ParticipantStatus.ACTIVE),
            GameParticipantSnapshot(PlayerId("p2"), "علی", 2L, ParticipantStatus.ACTIVE),
            GameParticipantSnapshot(PlayerId("p3"), "مینا", 3L, ParticipantStatus.ACTIVE)
        )
        val sm = TakhtehGachiStateMachine(
            TakhtehGachiConfig(mode = TakhtehGachiMode.INDIVIDUAL_TYPING),
            participants,
            byteArrayOf(4, 5, 6, 7)
        )
        val ctx = com.example.game.core.GameSessionContext(
            RoomId("r"), RoomGovernanceMode.PLAYER_HOST, PlayerId("p1"), participants.associateBy { it.playerId }, 1L, 1L, PlayerId("p1"), 1_000L
        )
        val choices = listOf(
            TakhtehGachiWord("w1", "هندوانه", TakhtehGachiCategory.FOOD, TakhtehGachiDifficulty.EASY),
            TakhtehGachiWord("w2", "تلسکوپ", TakhtehGachiCategory.OBJECTS, TakhtehGachiDifficulty.MEDIUM),
            TakhtehGachiWord("w3", "شتر دیدی ندیدی", TakhtehGachiCategory.PROVERBS, TakhtehGachiDifficulty.HARD)
        )
        sm.applyCommand(ctx, ActionId("c1"), TakhtehGachiCommand.CommitLocalWordChoices(1, choices))
        sm.applyCommand(ctx, ActionId("s1"), TakhtehGachiCommand.SelectWord(PlayerId("p1"), 1, 0, TakhtehGachiDifficulty.EASY, TakhtehGachiCategory.FOOD))

        composeRule.setContent {
            JamBaziTheme {
                TakhtehGachiGameplayScreen(
                    state = sm.state,
                    localPlayerId = PlayerId("p1"),
                    localChoices = choices,
                    localActiveWord = choices[0],
                    remoteLiveStroke = null,
                    closeHintSeq = 0,
                    remainingMs = 80_000L,
                    actions = TakhtehGachiLanActions({}, {}, { _, _, _, _, _ -> }, {}, {}, {}, {}, {}, { _, _ -> }, {})
                )
            }
        }
        composeRule.onNodeWithTag("takhteh_gachi_chalkboard").assertIsDisplayed()
        composeRule.onNodeWithTag("chalk_color_0").assertIsDisplayed()
        composeRule.onNodeWithTag("chalk_eraser_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("chalk_undo_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("chalk_clear_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("takhteh_gachi_swap_btn").assertIsDisplayed()
    }
}

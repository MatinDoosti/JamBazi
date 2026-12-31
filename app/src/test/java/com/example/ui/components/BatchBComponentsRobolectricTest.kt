package com.example.ui.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import com.example.core.gameapi.BuiltInPresetResolver
import com.example.core.gameapi.DefaultGameRegistry
import com.example.core.gameapi.GamePresetTier
import com.example.governance.NextGameVoteResolution
import com.example.governance.NextGameVoteState
import com.example.governance.ParticipantStatus
import com.example.governance.PlayerId
import com.example.governance.RoomParticipant
import com.example.raft.model.RaftNodeId
import com.example.session.AwardIconToken
import com.example.session.MatchAwardContextStats
import com.example.session.MatchAwardResolver
import com.example.session.PodiumPlayerEntry
import com.example.session.TabletopEmotes
import com.example.session.UnifiedVictoryPodiumPayload
import com.example.ui.motion.GamePacingConfig
import com.example.ui.session.LobbyOvalTableSeatRing
import com.example.ui.session.LobbySeatSlot
import com.example.ui.session.computeOvalSeatNormalizedPositions
import com.example.ui.theme.JamBaziTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-mdpi")
class BatchBComponentsRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tabletopEmotes_extendedPartyPreservesLegacy7AndSupports12TotalWireRoundTrip() {
        assertEquals(7, TabletopEmotes.ALL.size)
        assertEquals(5, TabletopEmotes.EXTENDED_PARTY.size)
        assertEquals(12, TabletopEmotes.ALL_REACTIONS.size)
        assertEquals(12, TabletopEmotes.ALL_REACTIONS.map { it.id }.toSet().size)

        for (def in TabletopEmotes.ALL_REACTIONS) {
            val encoded = TabletopEmotes.encodeWirePayload(def.id)
            assertNotNull(encoded)
            assertTrue(TabletopEmotes.isEmotePayload(encoded))
            assertEquals(def, TabletopEmotes.parseWirePayload(encoded))
        }
    }

    @Test
    fun matchAwardResolver_richAwardsReturnUpTo3WithVectorTokensAndSuggestedNextGames() {
        val entries = listOf(
            PodiumPlayerEntry(PlayerId("p1"), "علی", score = 90, rank = 1),
            PodiumPlayerEntry(PlayerId("p2"), "سارا", score = 88, rank = 2),
            PodiumPlayerEntry(PlayerId("p3"), "رضا", score = 40, rank = 3)
        )
        val awards = MatchAwardResolver.resolveRichAwards(
            gameId = "hokm",
            entries = entries,
            maxAwards = 3,
            stats = MatchAwardContextStats(fastestSlapPlayerId = PlayerId("p3"))
        )
        assertEquals(3, awards.size)
        assertTrue(awards.all { it.iconToken != null })
        assertTrue(awards.any { it.id == "fastest_hand" && it.titleFa == "دست‌برقی" })

        val catalog = DefaultGameRegistry.create().catalogGames()
        val suggestions = MatchAwardResolver.buildSuggestedNextGames("hokm", playerCount = 4, availableGames = catalog)
        assertEquals(4, suggestions.size)
        assertFalse(suggestions.any { it.id == "hokm" })
        assertTrue(suggestions.all { it.playerLimit.isSupported(4) })
    }

    @Test
    fun ovalSeatPositions_distribute2To12SeatsWithoutNaNOrOverlap() {
        for (count in 2..12) {
            val positions = computeOvalSeatNormalizedPositions(count)
            assertEquals(count, positions.size)
            for ((x, y) in positions) {
                assertFalse(x.isNaN() || y.isNaN())
            }
            assertEquals(count, positions.map { "${"%.3f".format(it.first)},${"%.3f".format(it.second)}" }.toSet().size)
        }
    }

    @Test
    fun lobbyOvalTableSeatRing_rendersSeatsAndCenterStatus() {
        val p1 = RoomParticipant(PlayerId("p1"), RaftNodeId("n1"), "علی", 1L, ParticipantStatus.ACTIVE, isReady = true)
        val p2 = RoomParticipant(PlayerId("p2"), RaftNodeId("n2"), "سارا", 2L, ParticipantStatus.ACTIVE, isReady = false)
        val seats = listOf(
            LobbySeatSlot.Occupied(p1, null, isYou = true, isBot = false, isSasVerified = false, isHumanHost = true, isTechnicalLeader = true, canManagePlayer = false, canRemoveBot = false),
            LobbySeatSlot.Occupied(p2, null, isYou = false, isBot = false, isSasVerified = true, isHumanHost = false, isTechnicalLeader = false, canManagePlayer = true, canRemoveBot = false)
        )

        composeRule.setContent {
            JamBaziTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    LobbyOvalTableSeatRing(
                        occupiedSeats = seats,
                        maxPlayers = 4,
                        gameTitleFa = "حکم",
                        readyCount = 1,
                        canAddBot = true,
                        onInviteQrClick = {},
                        onAddBotClick = {},
                        onRemoveBot = {},
                        onKickPlayer = {},
                        onTransferHost = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("lobby_oval_table_seat_ring").assertIsDisplayed()
        composeRule.onNodeWithTag("oval_seat_filled_p1").assertIsDisplayed()
        composeRule.onNodeWithTag("oval_seat_filled_p2").assertIsDisplayed()
        composeRule.onNodeWithTag("oval_seat_empty_3").assertIsDisplayed()
        composeRule.onNodeWithTag("oval_seat_empty_4").assertIsDisplayed()
    }

    @Test
    fun gameConfigPresetsCard_rendersBuiltInQuickClassicProTierAndHint() {
        val plugin = DefaultGameRegistry.create().allVerifiedPlugins().first()
        val presets = BuiltInPresetResolver.resolveFor(plugin)
        var selectedTier: GamePresetTier? = null

        composeRule.setContent {
            JamBaziTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    GameConfigPresetsCard(
                        presets = emptyList(),
                        builtInPresets = presets,
                        selectedBuiltInTier = GamePresetTier.CLASSIC,
                        onApplyBuiltInPreset = { selectedTier = it.tier },
                        onApplyPreset = {},
                        onSavePreset = {},
                        onDeletePreset = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("builtin_presets_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("builtin_preset_chip_quick").performClick()
        assertEquals(GamePresetTier.QUICK, selectedTier)
        composeRule.onNodeWithTag("builtin_preset_hint_text").assertIsDisplayed()
    }

    @Test
    fun universalGameSettingsSheet_appliesSelectedPreset() {
        val plugin = DefaultGameRegistry.create().allVerifiedPlugins().first()
        var appliedConfig: Map<String, String>? = null

        composeRule.setContent {
            JamBaziTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    UniversalGameSettingsSheet(
                        plugin = plugin,
                        currentConfig = plugin.defaultConfig(),
                        onApplyConfig = { appliedConfig = it },
                        onDismiss = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("universal_game_settings_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("builtin_preset_chip_pro").performClick()
        composeRule.onNodeWithTag("universal_settings_apply_button").performClick()
        assertNotNull(appliedConfig)
    }

    @Test
    fun nextGameBallotSheet_proposesAndCastsVotes() {
        val catalog = DefaultGameRegistry.create().catalogGames()
        val suggested = catalog.take(4)
        var proposed: List<String>? = null
        var castChoice: String? = null
        val activeVote = NextGameVoteState(
            voteId = "v1",
            proposedBy = PlayerId("p1"),
            candidateGameIds = listOf("hokm", "uno"),
            startedAtLogicalMs = 0L,
            expiresAtLogicalMs = 30_000L,
            eligibleVoters = setOf(PlayerId("p1"), PlayerId("p2")),
            votes = mapOf(PlayerId("p1") to "hokm"),
            resolution = NextGameVoteResolution.OPEN
        )

        composeRule.setContent {
            JamBaziTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    NextGameBallotSheet(
                        localPlayerId = PlayerId("p2"),
                        availableGames = catalog,
                        suggestedGames = suggested,
                        activeVote = activeVote,
                        onProposeVote = { proposed = it },
                        onCastVote = { _, gameId -> castChoice = gameId },
                        onDismiss = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("next_game_ballot_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("next_game_vote_option_uno").performClick()
        assertEquals("uno", castChoice)
        assertEquals(null, proposed)
    }

    @Test
    fun unifiedVictoryPodiumCard_rendersVectorAwardAndNextGameVoteButton() {
        GamePacingConfig.instantForTests = true
        var voteClicked = false
        val payload = UnifiedVictoryPodiumPayload(
            gameId = "hokm",
            entries = listOf(
                PodiumPlayerEntry(PlayerId("p1"), "علی", score = 7, rank = 1),
                PodiumPlayerEntry(PlayerId("p2"), "سارا", score = 5, rank = 2),
                PodiumPlayerEntry(PlayerId("p3"), "رضا", score = 3, rank = 3)
            ),
            awards = listOf(
                com.example.session.MatchAwardBadge("champ", "حاکم بلامنازع", PlayerId("p1"), "علی", "👑", AwardIconToken.CROWN)
            ),
            isSharedFirstPlace = false
        )

        composeRule.setContent {
            JamBaziTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    UnifiedVictoryPodiumCard(
                        payload = payload,
                        onRematch = {},
                        onOpenNextGameVote = { voteClicked = true },
                        onReturnToLobby = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("unified_victory_podium_card").assertIsDisplayed()
        composeRule.onNodeWithTag("unified_podium_next_game_vote_button").performClick()
        assertTrue(voteClicked)
    }
}

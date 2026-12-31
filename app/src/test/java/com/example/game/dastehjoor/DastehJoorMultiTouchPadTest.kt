package com.example.game.dastehjoor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import com.example.ui.dastehjoor.MultiTouchRadialSlapPad
import com.example.ui.dastehjoor.hitTestWedgeIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DastehJoorMultiTouchPadTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun hitTestWedgeIndex_mapsFourQuadrantsClockwiseFromTop() {
        assertEquals(0, hitTestWedgeIndex(x = 150f, y = 40f, width = 200f, height = 200f, playerCount = 4))
        assertEquals(1, hitTestWedgeIndex(x = 160f, y = 160f, width = 200f, height = 200f, playerCount = 4))
        assertEquals(2, hitTestWedgeIndex(x = 40f, y = 160f, width = 200f, height = 200f, playerCount = 4))
        assertEquals(3, hitTestWedgeIndex(x = 40f, y = 40f, width = 200f, height = 200f, playerCount = 4))
    }

    @Test
    fun multiTouchPad_recordsSimultaneousDownPointersWithoutStealing() {
        val slaps = mutableListOf<Pair<Int, Long>>()
        composeRule.setContent {
            MultiTouchRadialSlapPad(
                raceEpoch = 1,
                playerNames = listOf("علی", "سارا", "رضا", "مینا"),
                initiatorIndex = 0,
                slappedOrder = emptyList(),
                onPlayerSlap = { idx, uptime -> slaps += idx to uptime }
            )
        }
        composeRule.onNodeWithTag("dj_multitouch_slap_pad").performTouchInput {
            val w = right - left
            val h = bottom - top
            // Two distinct friends slam their wedges simultaneously!
            down(pointerId = 1, position = Offset(left + w * 0.78f, top + h * 0.78f)) // wedge 1
            down(pointerId = 2, position = Offset(left + w * 0.22f, top + h * 0.78f)) // wedge 2
            up(pointerId = 1)
            up(pointerId = 2)
        }
        val hitWedges = slaps.map { it.first }.toSet()
        assertTrue("Expected wedge 1 & 2 to both register, got $hitWedges", 1 in hitWedges && 2 in hitWedges)
    }
}

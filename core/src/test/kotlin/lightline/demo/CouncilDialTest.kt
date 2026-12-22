package lightline.demo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CouncilDialTest {
    private val dial = CouncilDial(3)

    @Test
    fun `three stops sit left, top and right`() {
        assertEquals(listOf(-60.0, 0.0, 60.0), (0..2).map(dial::angleOf))
    }

    @Test
    fun `the pointer goes to the stop nearest the hand`() {
        assertEquals(0, dial.stopTowards(-10.0, 3.0, 2.0))
        assertEquals(1, dial.stopTowards(1.0, 10.0, 2.0))
        assertEquals(2, dial.stopTowards(10.0, 0.0, 2.0))
        // Under the dial it stays on whichever side the hand is
        assertEquals(0, dial.stopTowards(-1.0, -10.0, 2.0))
        assertEquals(2, dial.stopTowards(1.0, -10.0, 2.0))
    }

    @Test
    fun `a hand on the middle turns nothing`() {
        assertNull(dial.stopTowards(0.5, 0.5, 2.0))
    }

    @Test
    fun `tapping goes round`() {
        assertEquals(listOf(1, 2, 0), (0..2).map(dial::after))
    }
}

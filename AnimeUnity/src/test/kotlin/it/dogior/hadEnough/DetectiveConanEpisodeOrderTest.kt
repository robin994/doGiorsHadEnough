package it.dogior.hadEnough

import org.junit.Assert.*
import org.junit.Test

class DetectiveConanEpisodeOrderTest {
    @Test fun verifiedInternationalCoordinatesIncludeSplitSpecialsAndHoles() {
        val order = DetectiveConanEpisodeOrder
        assertEquals(11,order.number(11))
        assertEquals(11,order.number(12))
        assertEquals(52,order.number(53))
        assertEquals(52,order.number(54))
        assertEquals(184,order.number(198))
        assertEquals(184,order.number(199))
        assertEquals(460,order.number(500))
        assertNull(order.number(1134))
        assertNull(order.number(1262))
        assertEquals(1222,order.number(1282))
        assertNull(order.number(1283))
        assertEquals(1280,order.mapping().size)
    }

    @Test fun localizedTitleAndCanonicalIndexAreIndependent() {
        assertTrue(DetectiveConanEpisodeTitles.get("500")!!.contains("Gli indizi",ignoreCase=true))
        assertNotEquals(DetectiveConanEpisodeTitles.get("53"),DetectiveConanEpisodeTitles.get("54"))
        assertEquals(DetectiveConanEpisodeOrder.number(53),DetectiveConanEpisodeOrder.number(54))
    }
}

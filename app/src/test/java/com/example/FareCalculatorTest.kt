package com.example

import com.example.domain.FareCalculator
import com.example.domain.Station
import com.example.domain.StationDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FareCalculatorTest {

    private val directory = StationDirectory(
        listOf(
            Station("PY01", "Kwasa Damansara"),
            Station("PY03", "Kampung Selamat"),
            Station("PY04", "Sungai Buloh"),
            Station("PY05", "Damansara Damai"),
            Station("PY06", "Sri Damansara Barat"),
            Station("PY07", "Sri Damansara Sentral"),
            Station("PY08", "Sri Damansara Timur"),
            Station("PY09", "Metro Prima"),
            Station("PY10", "Kepong Baru"),
            Station("PY11", "Jinjang"),
            Station("PY12", "Sri Delima"),
            Station("PY13", "Kampung Batu"),
            Station("PY14", "Kentonmen"),
            Station("PY15", "Jalan Ipoh"),
            Station("PY16", "Sentul Barat"),
            Station("PY17", "Titiwangsa"),
            Station("PY18", "Hospital Kuala Lumpur"),
            Station("PY19", "Raja Uda"),
            Station("PY20", "Ampang Park"),
            Station("PY21", "Persiaran KLCC"),
            Station("PY22", "Conlay"),
            Station("PY23", "Tun Razak Exchange"),
            Station("PY24", "Chan Sow Lin"),
            Station("PY27", "Kuchai"),
            Station("PY28", "Taman Naga Emas"),
            Station("PY29", "Sungai Besi"),
            Station("PY31", "Serdang Raya Utara"),
            Station("PY32", "Serdang Raya Selatan"),
            Station("PY33", "Serdang Jaya"),
            Station("PY34", "UPM"),
            Station("PY36", "Taman Equine"),
            Station("PY37", "Putra Permai"),
            Station("PY38", "16 Sierra"),
            Station("PY39", "Cyberjaya Utara"),
            Station("PY40", "Cyberjaya City Centre"),
            Station("PY41", "Putrajaya Sentral"),
        )
    )

    @Test
    fun `station directory contains exactly 36 stations without skipped codes`() {
        assertEquals(36, directory.stations.size)
        listOf("PY02", "PY25", "PY26", "PY30", "PY35").forEach { skipped ->
            assertFalse("Skipped code $skipped must not exist", directory.contains(skipped))
        }
    }

    @Test
    fun `adjacent stations across code gaps count as 1 stop`() {
        val gapPairs = listOf(
            "PY01" to "PY03", // skips PY02
            "PY24" to "PY27", // skips PY25, PY26
            "PY29" to "PY31", // skips PY30
            "PY34" to "PY36", // skips PY35
        )
        gapPairs.forEach { (origin, dest) ->
            val quote = FareCalculator.quote(directory, origin, dest)
            assertNotNull("Expected valid quote for $origin -> $dest", quote)
            assertEquals("Expected 1 stop for $origin -> $dest", 1, quote!!.stopsTravelled)
            assertEquals(135, quote.fareSen)
            assertEquals("RM1.35", quote.formattedRm)
            assertFalse(quote.isCapped)
        }
    }

    @Test
    fun `fare is symmetric regardless of travel direction`() {
        val forward = FareCalculator.quote(directory, "PY01", "PY23")!!
        val reverse = FareCalculator.quote(directory, "PY23", "PY01")!!
        assertEquals(forward.stopsTravelled, reverse.stopsTravelled)
        assertEquals(forward.fareSen, reverse.fareSen)
    }

    @Test
    fun `fare hits RM6 cap at 32 stops and beyond`() {
        // 120 + 15 * 32 = 600 sen (exact cap)
        assertEquals(600, FareCalculator.calculateSen(32))
        // 120 + 15 * 35 = 645 sen -> capped to 600 sen
        val fullLine = FareCalculator.quote(directory, "PY01", "PY41")!!
        assertEquals(35, fullLine.stopsTravelled)
        assertEquals(600, fullLine.fareSen)
        assertEquals("RM6.00", fullLine.formattedRm)
        assertTrue(fullLine.isCapped)
    }

    @Test
    fun `same station or unknown station returns null`() {
        assertNull(FareCalculator.quote(directory, "PY23", "PY23"))
        assertNull(FareCalculator.quote(directory, "PY02", "PY04"))
        assertNull(FareCalculator.quote(directory, "PY01", "PY99"))
    }

    @Test
    fun `formatRm handles leading zeros cleanly`() {
        assertEquals("RM1.20", FareCalculator.formatRm(120))
        assertEquals("RM1.05", FareCalculator.formatRm(105))
        assertEquals("RM6.00", FareCalculator.formatRm(600))
        assertEquals("RM0.00", FareCalculator.formatRm(0))
    }
}

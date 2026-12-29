package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.StationRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches PY QR Ticket`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("PY QR Ticket", appName)
    }

    @Test
    fun `assets stations json has exact 36 operating stations in order`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val directory = StationRepository(context).directory

        val expectedCodes = listOf(
            "PY01", "PY03", "PY04", "PY05", "PY06", "PY07", "PY08", "PY09",
            "PY10", "PY11", "PY12", "PY13", "PY14", "PY15", "PY16", "PY17",
            "PY18", "PY19", "PY20", "PY21", "PY22", "PY23", "PY24", "PY27",
            "PY28", "PY29", "PY31", "PY32", "PY33", "PY34", "PY36", "PY37",
            "PY38", "PY39", "PY40", "PY41",
        )
        assertEquals(36, directory.stations.size)
        assertEquals(expectedCodes, directory.stations.map { it.code })
        listOf("PY02", "PY25", "PY26", "PY30", "PY35").forEach { skipped ->
            assertFalse("Skipped station $skipped must not appear", directory.contains(skipped))
        }
        assertEquals("Kwasa Damansara", directory.findByCode("PY01")?.name)
        assertEquals("Putrajaya Sentral", directory.findByCode("PY41")?.name)
        assertTrue(directory.listDistance("PY24", "PY27") == 1)
    }
}

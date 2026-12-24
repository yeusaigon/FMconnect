package vn.personal.vohradio.data

import org.junit.Assert.assertEquals
import org.junit.Test

class LocalTrackTest {

    @Test
    fun formatDuration_handlesZeroNegativeAndMinutes() {
        assertEquals("0:00", LocalTrack.formatDuration(0L))
        assertEquals("0:00", LocalTrack.formatDuration(-5_000L))
        assertEquals("0:59", LocalTrack.formatDuration(59_999L))
        assertEquals("3:00", LocalTrack.formatDuration(180_000L))
        assertEquals("61:01", LocalTrack.formatDuration(3_661_000L))
    }
}

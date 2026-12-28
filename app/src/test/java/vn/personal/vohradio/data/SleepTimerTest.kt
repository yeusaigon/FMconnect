package vn.personal.vohradio.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SleepTimerTest {

    @Test
    fun formatCountdown_roundsUpPartialSecondsCleanly() {
        assertEquals("00:00", StationRepository.formatSleepTimerCountdown(0L))
        assertEquals("00:00", StationRepository.formatSleepTimerCountdown(-100L))
        assertEquals("00:01", StationRepository.formatSleepTimerCountdown(100L))
        assertEquals("00:59", StationRepository.formatSleepTimerCountdown(59_000L))
        assertEquals("14:59", StationRepository.formatSleepTimerCountdown(14 * 60_000L + 58_200L))
        assertEquals("15:00", StationRepository.formatSleepTimerCountdown(15 * 60_000L))
        assertEquals("60:00", StationRepository.formatSleepTimerCountdown(60 * 60_000L))
        assertEquals("90:00", StationRepository.formatSleepTimerCountdown(90 * 60_000L))
    }
}

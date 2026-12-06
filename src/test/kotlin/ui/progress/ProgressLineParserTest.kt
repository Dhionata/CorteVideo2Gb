package ui.progress

import data.timeCalculator.DefaultTimeCalculator
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ProgressLineParserTest {
    private val parser = ProgressLineParser(DefaultTimeCalculator())

    @Test
    fun parsesFfmpegTimeAndSpeedLine() {
        val update = parser.parse("frame=120 fps=60 time=00:00:30.00 bitrate=5000kbits/s speed=2.0x", totalDuration = 100.0)

        assertNotNull(update)
        assertEquals(30.0, update!!.progressPercent, 0.01)
        assertEquals(35.0, update.estimatedSecondsRemaining, 0.01)
    }

    @Test
    fun parsesFfmpegFrameFallbackLine() {
        val update = parser.parse("frame=250 fps=30", totalDuration = 0.0, totalFrames = 1000L)

        assertNotNull(update)
        assertEquals(25.0, update!!.progressPercent, 0.01)
        assertEquals(0.0, update.estimatedSecondsRemaining, 0.01)
    }

    @Test
    fun parsesYtDlpProgressWithAndWithoutEta() {
        val withEta = parser.parse(
            "[download]  45.2% of ~ 125.40MiB at   12.34MiB/s ETA 01:05 (frag 18/40)",
            totalDuration = 0.0,
        )
        assertNotNull(withEta)
        assertEquals(45.2, withEta!!.progressPercent, 0.01)
        assertEquals(65.0, withEta.estimatedSecondsRemaining, 0.01)

        val completed = parser.parse("[download] 100% of  125.40MiB in 00:00:10 at 12.50MiB/s", totalDuration = 0.0)
        assertNotNull(completed)
        assertEquals(100.0, completed!!.progressPercent, 0.01)
        assertEquals(0.0, completed.estimatedSecondsRemaining, 0.01)
    }

    @Test
    fun returnsNullForUnrecognizedLines() {
        assertNull(parser.parse("[info] Extracting URL: https://example.com", totalDuration = 0.0))
    }
}

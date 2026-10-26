package jp.desktime.core

import kotlin.test.*

class ClockEngineTest {
    private val engine = ClockEngine()
    @Test fun midnightAndNoon() {
        assertEquals("12:00", engine.time(0, 0, 0, false, false))
        assertEquals("AM", engine.period(0, false))
        assertEquals("12:00:09", engine.time(12, 0, 9, false, true))
        assertEquals("PM", engine.period(12, false))
        assertEquals("23:59:59", engine.time(23, 59, 59, true, true))
    }
    @Test fun updatesAreAlignedWithoutBusyLoops() {
        assertEquals(60_000L, engine.delayToNextTick(0, false))
        assertEquals(1L, engine.delayToNextTick(59_999, false))
        assertEquals(877L, engine.delayToNextTick(123, true))
        assertEquals(1L, engine.delayToNextTick(-1, true))
    }
    @Test fun boundsAndSlideshow() {
        assertEquals(1, engine.intervalSeconds(0))
        assertEquals(3600, engine.intervalSeconds(Int.MAX_VALUE))
        assertEquals(0, engine.nextSlide(3, 4))
        assertEquals(0, engine.nextSlide(9, 0))
        assertEquals(0.5, engine.coordinate(Double.NaN))
        assertEquals(1.0, engine.coordinate(2.0))
        assertEquals(0.0, engine.coordinate(-2.0))
    }
    @Test fun independentDateComponents() {
        assertEquals("2026 / 09 / 21   月曜日", engine.date(2026, 9, 21, 1, true, true))
        assertEquals("日曜日", engine.date(2026, 9, 20, 7, false, true))
        assertEquals("", engine.date(2026, 9, 20, 7, false, false))
    }
}

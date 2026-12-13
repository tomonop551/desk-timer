package jp.desktime.core

import kotlin.test.Test
import kotlin.test.assertEquals

class ClockEngineTest {
    private val engine = ClockEngine()

    @Test
    fun midnightAndNoon() {
        assertEquals("12:00", engine.time(0, 0, 0, false, false))
        assertEquals("AM", engine.period(0, false))
        assertEquals("12:00:09", engine.time(12, 0, 9, false, true))
        assertEquals("PM", engine.period(12, false))
        assertEquals("23:59:59", engine.time(23, 59, 59, true, true))
    }

    @Test
    fun twelveHourClockRepresentsEveryHour() {
        assertEquals("01:00", engine.time(1, 0, 0, false, false))
        assertEquals("11:59", engine.time(23, 59, 0, false, false))
        assertEquals("01:00", engine.time(13, 0, 0, false, false))
        assertEquals("01:00", engine.time(1, 0, 0, true, false))
        assertEquals("13:00", engine.time(13, 0, 0, true, false))
    }

    @Test
    fun periodEdgeBetweenMorningAndAfternoon() {
        assertEquals("AM", engine.period(11, false))
        assertEquals("PM", engine.period(12, false))
        assertEquals("", engine.period(12, true))
        assertEquals("", engine.period(0, true))
        assertEquals("", engine.period(23, true))
    }

    @Test
    fun updatesAreAlignedWithoutBusyLoops() {
        assertEquals(60_000L, engine.delayToNextTick(0, false))
        assertEquals(1L, engine.delayToNextTick(59_999, false))
        assertEquals(877L, engine.delayToNextTick(123, true))
        assertEquals(1L, engine.delayToNextTick(-1, true))
        assertEquals(60_000L, engine.delayToNextTick(60_000, false))
        assertEquals(1_000L, engine.delayToNextTick(8_000, true))
        assertEquals(300L, engine.delayToNextTick(8_700, true))
    }

    @Test
    fun boundsAndSlideshow() {
        assertEquals(1, engine.intervalSeconds(0))
        assertEquals(1, engine.intervalSeconds(1))
        assertEquals(299, engine.intervalSeconds(299))
        assertEquals(3600, engine.intervalSeconds(3600))
        assertEquals(3600, engine.intervalSeconds(Int.MAX_VALUE))
        assertEquals(0, engine.nextSlide(3, 4))
        assertEquals(0, engine.nextSlide(9, 0))
        assertEquals(0, engine.nextSlide(0, 1))
        assertEquals(2, engine.nextSlide(1, 3))
        assertEquals(0, engine.nextSlide(5, -1))
        assertEquals(0, engine.slideIndex(0, 3))
        assertEquals(2, engine.slideIndex(2, 3))
        assertEquals(1, engine.slideIndex(4, 3))
        assertEquals(2, engine.slideIndex(-1, 3))
        assertEquals(5, engine.slideIndex(5, 10))
        assertEquals(0, engine.slideIndex(5, 1))
        assertEquals(0, engine.slideIndex(5, 0))
        assertEquals(0, engine.slideIndex(5, -2))
        assertEquals(0.5, engine.coordinate(Double.NaN))
        assertEquals(0.5, engine.coordinate(Double.NEGATIVE_INFINITY))
        assertEquals(1.0, engine.coordinate(2.0))
        assertEquals(0.0, engine.coordinate(-2.0))
        assertEquals(0.0, engine.coordinate(0.0))
        assertEquals(1.0, engine.coordinate(1.0))
        assertEquals(0.75, engine.coordinate(0.75))
    }

    @Test
    fun ecoOverridesOnlyPresentationRules() {
        assertEquals(1, engine.ecoMode(true, 1))
        assertEquals(0, engine.ecoMode(true, 2))
        assertEquals(0, engine.ecoMode(true, 0))
        assertEquals(2, engine.ecoMode(false, 2))
        assertEquals(false, engine.ecoSeconds(true, true))
        assertEquals(true, engine.ecoSeconds(false, true))
        assertEquals(0.05f, engine.ecoBrightness(true, 0.9f))
        assertEquals(0.9f, engine.ecoBrightness(false, 0.9f))
    }

    @Test
    fun independentDateComponents() {
        assertEquals("2026 / 09 / 21   月曜日", engine.date(2026, 9, 21, 1, true, true))
        assertEquals("日曜日", engine.date(2026, 9, 20, 7, false, true))
        assertEquals("", engine.date(2026, 9, 20, 7, false, false))
        assertEquals("2026 / 01 / 01", engine.date(2026, 1, 1, 1, true, false))
        assertEquals("月曜日", engine.date(2026, 9, 28, 8, false, true))
    }
}

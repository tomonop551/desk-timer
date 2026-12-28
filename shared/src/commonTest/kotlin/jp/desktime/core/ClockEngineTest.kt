package jp.desktime.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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
    fun shuffleIsDeterministicAndLeavesFilenameOrder() {
        // 並びは Linux/Android/iOS で同じにならなければならないので、期待値はアルゴリズムから独立に出した固定値。
        assertEquals(listOf(2, 3, 5, 0, 4, 6, 7, 1), engine.shuffleOrder(8, 12345))
        assertEquals(listOf(2, 3, 1, 4, 0), engine.shuffleOrder(5, 777))
        assertEquals(listOf(1, 3, 0, 2, 5, 4), engine.shuffleOrder(6, 0))
        assertEquals(engine.shuffleOrder(8, 12345), engine.shuffleOrder(8, 12345))
        assertTrue(engine.shuffleOrder(8, 12345) != (0 until 8).toList())
        assertEquals(emptyList(), engine.shuffleOrder(0, 12345))
        assertEquals(emptyList(), engine.shuffleOrder(-3, 12345))
        assertEquals(listOf(0), engine.shuffleOrder(1, 12345))
        for (seed in listOf(0, 1, -1, 42, Int.MIN_VALUE, Int.MAX_VALUE)) {
            assertEquals((0 until 6).toList(), engine.shuffleOrder(6, seed).sorted(), "seed=$seed")
        }
    }

    @Test
    fun shuffleResumesSameOrderFromSavedSeedAndPosition() {
        val order = engine.shuffleOrder(5, 777)
        assertEquals(order, (0 until 5).map { engine.slideFile(it, 5, 777, true) })
        // 保存した seed と位置から、再起動後の最初の1枚も続きの1枚も同じ順列で再現できる。
        assertEquals(order[3], engine.slideFile(3, 5, 777, true))
        val next = engine.nextSlide(3, 5)
        assertEquals(order[4], engine.slideFile(next, 5, 777, true))
        assertEquals(order[0], engine.slideFile(engine.nextSlide(4, 5), 5, 777, true))
        // 範囲外の保存位置も巡回位置に丸めてから並びを引く。
        assertEquals(order[4], engine.slideFile(-1, 5, 777, true))
        assertEquals(order[0], engine.slideFile(5, 5, 777, true))
        // シャッフル OFF は seed に関係なく従来どおりファイル名順。
        assertEquals(listOf(0, 1, 2, 3, 4), (0 until 5).map { engine.slideFile(it, 5, 777, false) })
        assertEquals(0, engine.slideFile(3, 0, 777, true))
        assertEquals(0, engine.slideFile(3, -1, 777, true))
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

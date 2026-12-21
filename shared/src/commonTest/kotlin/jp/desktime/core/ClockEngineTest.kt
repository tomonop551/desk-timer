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
    fun photoTransformCropsToFillAndMovesToEdges() {
        val cover = engine.photoTransform(2000f, 1000f, 1000f, 1000f, 1f, 0f, 0f)
        assertEquals(1f, cover.scale)
        assertEquals(0f, cover.tx)
        assertEquals(0f, cover.ty)
        val zoomed = engine.photoTransform(2000f, 1000f, 1000f, 1000f, 2f, 1f, 1f)
        assertEquals(2f, zoomed.scale)
        assertEquals(1500f, zoomed.tx)
        assertEquals(500f, zoomed.ty)
        val portrait = engine.photoTransform(1000f, 2000f, 1000f, 1000f, 1f, 1f, -1f)
        assertEquals(0f, portrait.tx)
        assertEquals(-500f, portrait.ty)
    }

    @Test
    fun photoTransformClampsZoomPanAndDegenerateSizes() {
        assertEquals(3f, engine.imageZoom(5f))
        assertEquals(1f, engine.imageZoom(0.5f))
        assertEquals(1f, engine.imageZoom(Float.NaN))
        assertEquals(1f, engine.imageZoom(Float.POSITIVE_INFINITY))
        assertEquals(1f, engine.imagePan(2f))
        assertEquals(-1f, engine.imagePan(-2f))
        assertEquals(0f, engine.imagePan(Float.NaN))
        val clamped = engine.photoTransform(2000f, 1000f, 1000f, 1000f, 9f, 4f, -4f)
        assertEquals(3f, clamped.scale)
        assertEquals(2500f, clamped.tx)
        assertEquals(-1000f, clamped.ty)
        assertEquals(PhotoTransform(1f, 0f, 0f), engine.photoTransform(0f, 1000f, 1000f, 1000f, 2f, 1f, 1f))
        assertEquals(PhotoTransform(1f, 0f, 0f), engine.photoTransform(2000f, 1000f, 0f, 1000f, 2f, 1f, 1f))
    }

    @Test
    fun photoGestureZoomsClampsAndPansWithinEdges() {
        val zoomed = engine.photoGesture(2000f, 1000f, 1000f, 1000f, 1f, 0f, 0f, 1.5f, 0f, 0f)
        assertEquals(1.5f, zoomed.zoom)
        assertEquals(0f, zoomed.panX)
        assertEquals(0f, zoomed.panY)
        val drag = engine.photoGesture(2000f, 1000f, 1000f, 1000f, 2f, 0f, 0f, 1f, 300f, -150f)
        assertEquals(2f, drag.zoom)
        assertEquals(0.2f, drag.panX, 0.0001f)
        assertEquals(-0.3f, drag.panY, 0.0001f)
        val edge = engine.photoGesture(2000f, 1000f, 1000f, 1000f, 1f, 0.9f, 0f, 1f, 10_000f, 0f)
        assertEquals(1f, edge.panX)
        val noRoom = engine.photoGesture(1000f, 1000f, 1000f, 1000f, 1f, 0.5f, 0.5f, 1f, 100f, 100f)
        assertEquals(PhotoState(1f, 0f, 0f), noRoom)
        assertEquals(3f, engine.photoGesture(2000f, 1000f, 1000f, 1000f, 2f, 0f, 0f, 2f, 0f, 0f).zoom)
        assertEquals(1f, engine.photoGesture(2000f, 1000f, 1000f, 1000f, 1f, 0f, 0f, 0.25f, 0f, 0f).zoom)
        val ignoredChange = engine.photoGesture(2000f, 1000f, 1000f, 1000f, 2f, 0.5f, 0f, Float.NaN, Float.NaN, 0f)
        assertEquals(PhotoState(2f, 0.5f, 0f), ignoredChange)
        assertEquals(PhotoState(2f, 0f, 0f), engine.photoGesture(0f, 1000f, 1000f, 1000f, 1f, 0.5f, 0.5f, 2f, 10f, 10f))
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

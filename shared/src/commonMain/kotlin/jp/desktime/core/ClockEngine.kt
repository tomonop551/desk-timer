package jp.desktime.core

data class PhotoTransform(
    val scale: Float,
    val tx: Float,
    val ty: Float,
)

data class PhotoState(
    val zoom: Float,
    val panX: Float,
    val panY: Float,
)

/** All scheduling and presentation rules shared by Android and iOS. No polling or I/O. */
class ClockEngine {
    fun intervalSeconds(value: Int): Int = value.coerceIn(1, 3600)

    fun imageZoom(value: Float): Float = if (value.isFinite()) value.coerceIn(1f, 3f) else 1f

    fun imagePan(value: Float): Float = if (value.isFinite()) value.coerceIn(-1f, 1f) else 0f

    /**
     * Crop-fill base scale plus zoom and translation for a photo.
     * Pan is normalized, so ±1 reaches the photo edge at the current zoom.
     */
    fun photoTransform(
        imageWidth: Float,
        imageHeight: Float,
        viewWidth: Float,
        viewHeight: Float,
        zoom: Float,
        panX: Float,
        panY: Float,
    ): PhotoTransform {
        if (!positive(imageWidth, imageHeight, viewWidth, viewHeight)) return PhotoTransform(1f, 0f, 0f)
        val scale = imageZoom(zoom)
        val full = maxOf(viewWidth / imageWidth, viewHeight / imageHeight) * scale
        val tx = imagePan(panX) * ((imageWidth * full - viewWidth) / 2f).coerceAtLeast(0f)
        val ty = imagePan(panY) * ((imageHeight * full - viewHeight) / 2f).coerceAtLeast(0f)
        return PhotoTransform(scale, tx, ty)
    }

    /** One gesture step: zoomChange multiplies the current zoom and drag is in view pixels. */
    fun photoGesture(
        imageWidth: Float,
        imageHeight: Float,
        viewWidth: Float,
        viewHeight: Float,
        zoom: Float,
        panX: Float,
        panY: Float,
        zoomChange: Float,
        dragX: Float,
        dragY: Float,
    ): PhotoState {
        val change = if (zoomChange.isFinite() && zoomChange > 0f) zoomChange else 1f
        val nextZoom = imageZoom(imageZoom(zoom) * change)
        if (!positive(imageWidth, imageHeight, viewWidth, viewHeight)) return PhotoState(nextZoom, 0f, 0f)
        val full = maxOf(viewWidth / imageWidth, viewHeight / imageHeight) * nextZoom
        val maxTx = ((imageWidth * full - viewWidth) / 2f).coerceAtLeast(0f)
        val maxTy = ((imageHeight * full - viewHeight) / 2f).coerceAtLeast(0f)
        val dx = if (dragX.isFinite()) dragX else 0f
        val dy = if (dragY.isFinite()) dragY else 0f
        val nextPanX = if (maxTx > 0f) imagePan(imagePan(panX) + dx / maxTx) else 0f
        val nextPanY = if (maxTy > 0f) imagePan(imagePan(panY) + dy / maxTy) else 0f
        return PhotoState(nextZoom, nextPanX, nextPanY)
    }

    private fun positive(vararg sizes: Float): Boolean = sizes.all { it > 0f && it.isFinite() }

    /** Eco mode is a display override, never a rewrite of saved settings, so turning it off restores everything. */
    fun ecoMode(
        eco: Boolean,
        mode: Int,
    ): Int =
        when {
            !eco -> mode
            // A single photo costs one decode and no timer, so eco keeps it. Folder slideshows stop entirely.
            mode == 1 -> 1
            else -> 0
        }

    /** With eco on, seconds are forced off so the clock wakes once per minute instead of every second. */
    fun ecoSeconds(
        eco: Boolean,
        seconds: Boolean,
    ): Boolean = !eco && seconds

    fun ecoBrightness(
        eco: Boolean,
        brightness: Float,
    ): Float = if (eco) 0.05f else brightness

    fun coordinate(value: Double): Double = if (value.isFinite()) value.coerceIn(0.0, 1.0) else 0.5

    fun delayToNextTick(
        epochMillis: Long,
        showSeconds: Boolean,
    ): Long {
        val period = if (showSeconds) 1_000L else 60_000L
        return period - ((epochMillis % period + period) % period)
    }

    fun nextSlide(
        index: Int,
        count: Int,
    ): Int = if (count <= 1) 0 else (index + 1).mod(count)

    /** Saved position folded into the current slide count, so a shrunk or reordered folder still resumes safely. */
    fun slideIndex(
        saved: Int,
        count: Int,
    ): Int = if (count <= 0) 0 else saved.mod(count)

    fun time(
        hour: Int,
        minute: Int,
        second: Int,
        use24Hour: Boolean,
        showSeconds: Boolean,
    ): String {
        val h = if (use24Hour) hour else ((hour + 11) % 12 + 1)
        val base = "${h.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
        return if (showSeconds) "$base:${second.toString().padStart(2, '0')}" else base
    }

    fun period(
        hour: Int,
        use24Hour: Boolean,
    ): String =
        if (use24Hour) {
            ""
        } else if (hour < 12) {
            "AM"
        } else {
            "PM"
        }

    /** weekday is ISO: Monday=1, Sunday=7. */
    fun date(
        year: Int,
        month: Int,
        day: Int,
        weekday: Int,
        showDate: Boolean,
        showWeekday: Boolean,
    ): String {
        val date = if (showDate) "$year / ${month.toString().padStart(2, '0')} / ${day.toString().padStart(2, '0')}" else ""
        val week = if (showWeekday) listOf("月曜日", "火曜日", "水曜日", "木曜日", "金曜日", "土曜日", "日曜日")[(weekday - 1).mod(7)] else ""
        return listOf(date, week).filter { it.isNotEmpty() }.joinToString("   ")
    }
}

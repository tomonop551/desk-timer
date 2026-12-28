package jp.desktime.core

/** All scheduling and presentation rules shared by Android and iOS. No polling or I/O. */
class ClockEngine {
    fun intervalSeconds(value: Int): Int = value.coerceIn(1, 3600)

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

    /**
     * Fisher-Yates over 0..count-1 driven by a plain LCG. The permutation is fixed by count + seed alone,
     * so Android and iOS show the same order for the same saved seed even after a restart.
     */
    fun shuffleOrder(
        count: Int,
        seed: Int,
    ): List<Int> {
        if (count <= 0) return emptyList()
        val order = MutableList(count) { it }
        var state = seed.toLong()
        for (i in count - 1 downTo 1) {
            state = nextRandom(state)
            val j = ((state ushr 32) and 0x7fff_ffffL).mod(i + 1L).toInt()
            val swap = order[i]
            order[i] = order[j]
            order[j] = swap
        }
        return order
    }

    /** Position in the slideshow order mapped to the file index to show. Filename order is the order itself when shuffle is off. */
    fun slideFile(
        position: Int,
        count: Int,
        seed: Int,
        shuffle: Boolean,
    ): Int {
        if (count <= 0) return 0
        val p = slideIndex(position, count)
        return if (shuffle) shuffleOrder(count, seed)[p] else p
    }

    private fun nextRandom(state: Long): Long = state * 6_364_136_223_846_793_005L + 1_442_695_040_888_963_407L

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

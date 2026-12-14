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

    /**
     * Burn-in mitigation: a slow creep of at most [BURN_IN_AMPLITUDE_DP] dp around the saved position, so no lit
     * pixel sits still for hours. The offset is a function of the wall clock only, and callers add it to the drawing
     * position — the saved drag position is never rewritten, and OFF always means exactly zero.
     * X and Y are separate scalars instead of a pair so Swift gets plain floats.
     */
    fun burnInOffsetX(
        enabled: Boolean,
        elapsedMinutes: Long,
    ): Float = burnInOffset(enabled, elapsedMinutes, phase = 0)

    fun burnInOffsetY(
        enabled: Boolean,
        elapsedMinutes: Long,
    ): Float = burnInOffset(enabled, elapsedMinutes, phase = 1)

    /** Four steps of [BURN_IN_STEP_MINUTES] each: 0 → +A → 0 → -A, then it wraps. Y runs the same cycle one step ahead. */
    private fun burnInOffset(
        enabled: Boolean,
        elapsedMinutes: Long,
        phase: Int,
    ): Float {
        if (!enabled) return 0f
        return when ((elapsedMinutes.floorDiv(BURN_IN_STEP_MINUTES) + phase).mod(BURN_IN_STEPS)) {
            1 -> BURN_IN_AMPLITUDE_DP
            2 -> 0f
            3 -> -BURN_IN_AMPLITUDE_DP
            else -> 0f
        }
    }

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

    private companion object {
        /** Three minutes per step is slow enough to stay invisible, fast enough to protect the panel. */
        const val BURN_IN_STEP_MINUTES = 3L

        /** A 12-minute round trip with at most this much movement, which fits inside any sane margin. */
        const val BURN_IN_AMPLITUDE_DP = 6f
        const val BURN_IN_STEPS = 4
    }
}

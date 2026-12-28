package jp.desktime.android

import android.content.Context
import jp.desktime.core.ClockEngine

internal data class Settings(
    val mode: Int = 0, // 0: clock, 1: single image, 2: folder
    val source: String = "",
    val use24: Boolean = true,
    val seconds: Boolean = false,
    val date: Boolean = true,
    val weekday: Boolean = true,
    val interval: Int = 30,
    val x: Double = 0.5,
    val y: Double = 0.5,
    val size: Float = 1f,
    val brightness: Float = 0.35f,
    val imageZoom: Float = 1f,
    val imagePanX: Float = 0f,
    val imagePanY: Float = 0f,
    val slideIndex: Int = 0,
    val eco: Boolean = false, // 完全節約モード: 保存設定は壊さず表示上だけ上書きする
    val shuffle: Boolean = false, // スライドショーの表示順を seed から決めた並びにする
    val shuffleSeed: Int = 0, // 並びの再現に使う種。shuffle ON 中は保存して再起動後も同じ並びの続きから再開する
) {
    fun save(context: Context) {
        context
            .getSharedPreferences("clock", Context.MODE_PRIVATE)
            .edit()
            .putInt("mode", mode)
            .putString("source", source)
            .putBoolean("use24", use24)
            .putBoolean("seconds", seconds)
            .putBoolean("date", date)
            .putBoolean("weekday", weekday)
            .putInt("interval", interval)
            .putFloat("x", x.toFloat())
            .putFloat("y", y.toFloat())
            .putFloat("size", size)
            .putFloat("brightness", brightness)
            .putFloat("imageZoom", imageZoom)
            .putFloat("imagePanX", imagePanX)
            .putFloat("imagePanY", imagePanY)
            .putInt("slideIndex", slideIndex)
            .putBoolean("eco", eco)
            .putBoolean("shuffle", shuffle)
            .putInt("shuffleSeed", shuffleSeed)
            .apply()
    }

    companion object {
        fun load(context: Context): Settings {
            val p = context.getSharedPreferences("clock", Context.MODE_PRIVATE)
            val engine = ClockEngine()
            return Settings(
                p.getInt("mode", 0).coerceIn(0, 2),
                p.getString("source", "") ?: "",
                p.getBoolean("use24", true),
                p.getBoolean("seconds", false),
                p.getBoolean("date", true),
                p.getBoolean("weekday", true),
                engine.intervalSeconds(p.getInt("interval", 30)),
                engine.coordinate(p.getFloat("x", .5f).toDouble()),
                engine.coordinate(p.getFloat("y", .5f).toDouble()),
                p.getFloat("size", 1f).coerceIn(.5f, 1.5f),
                p.getFloat("brightness", .35f).coerceIn(.05f, 1f),
                p.getFloat("imageZoom", 1f).coerceIn(1f, 3f),
                p.getFloat("imagePanX", 0f).coerceIn(-1f, 1f),
                p.getFloat("imagePanY", 0f).coerceIn(-1f, 1f),
                p.getInt("slideIndex", 0).coerceAtLeast(0),
                p.getBoolean("eco", false),
                p.getBoolean("shuffle", false),
                p.getInt("shuffleSeed", 0),
            )
        }
    }
}

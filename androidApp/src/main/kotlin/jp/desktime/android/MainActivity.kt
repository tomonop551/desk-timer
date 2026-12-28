package jp.desktime.android

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import jp.desktime.core.ClockEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.time.ZonedDateTime
import kotlin.math.roundToInt
import kotlin.random.Random

private val Ink = Color(0xFF090B0C)
private val Sand = Color(0xFFE3CBA5)
private val Muted = Color(0xFF9CA3A1)
private val engine = ClockEngine()

private fun photoTransform(
    imgW: Int,
    imgH: Int,
    viewW: Float,
    viewH: Float,
    zoom: Float,
    panX: Float,
    panY: Float,
): Triple<Float, Float, Float> {
    val base = maxOf(viewW / imgW, viewH / imgH)
    val full = base * zoom
    val tx = panX * ((imgW * full - viewW) / 2f).coerceAtLeast(0f)
    val ty = panY * ((imgH * full - viewH) / 2f).coerceAtLeast(0f)
    return Triple(zoom, tx, ty)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        setContent {
            MaterialTheme(
                colorScheme =
                    darkColorScheme(
                        primary = Sand,
                        onPrimary = Ink,
                        secondaryContainer = Color(0xFF30362F),
                        onSecondaryContainer = Sand,
                        background = Ink,
                        surface = Color(0xFF151918),
                        onSurface = Color(0xFFECEDE8),
                    ),
            ) {
                Surface(Modifier.fillMaxSize(), color = Ink) {
                    DeskClock { brightness -> window.attributes = window.attributes.apply { screenBrightness = brightness } }
                }
            }
        }
    }
}

@Composable
private fun DeskClock(setBrightness: (Float) -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var settings by remember { mutableStateOf(Settings.load(context)) }
    var editing by remember { mutableStateOf(false) }
    var controls by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var photo by remember { mutableStateOf<ImageBitmap?>(null) }
    var photoCount by remember { mutableIntStateOf(0) }
    BackHandler(enabled = editing) {
        editing = false
        controls = false
    }
    var viewport by remember { mutableStateOf(IntSize(1920, 1080)) }

    // 節約モードは保存設定を上書きするだけ。OFF にすれば写真も間隔もそのまま戻る。
    val effectiveMode = engine.ecoMode(settings.eco, settings.mode)
    val effectiveSeconds = engine.ecoSeconds(settings.eco, settings.seconds)
    val effectiveBrightness = engine.ecoBrightness(settings.eco, settings.brightness)
    val shown = settings.copy(mode = effectiveMode, seconds = effectiveSeconds)

    fun update(value: Settings) {
        settings = value
    }
    val latestSettings by rememberUpdatedState(settings)
    LaunchedEffect(settings) {
        delay(250)
        settings.save(context)
    }
    DisposableEffect(lifecycle) {
        val observer =
            androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) latestSettings.save(context)
            }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            latestSettings.save(context)
        }
    }
    val selected: (android.net.Uri?, Int) -> Unit = { uri, mode ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val previous = settings.source
                update(settings.copy(mode = mode, source = uri.toString(), slideIndex = 0))
                if (previous.isNotEmpty() && previous != uri.toString()) {
                    runCatching {
                        context.contentResolver.releasePersistableUriPermission(
                            android.net.Uri.parse(previous),
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                }
                error = null
            } catch (_: Exception) {
                error = "写真へのアクセスを保存できませんでした。別の写真・フォルダを選んでください。"
            }
        }
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { selected(it, 1) }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { selected(it, 2) }

    LaunchedEffect(effectiveBrightness) { setBrightness(effectiveBrightness) }
    LaunchedEffect(controls, editing) {
        if (controls && !editing) {
            delay(5000)
            controls = false
        }
    }
    LaunchedEffect(effectiveMode, settings.source, settings.interval, settings.shuffle) {
        photo = null
        photoCount = 0
        error = null
        if (effectiveMode == 0) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                val files = Photos.list(context, settings.copy(mode = effectiveMode))
                photoCount = files.size
                if (files.isEmpty()) {
                    error = "画像がありません。写真のあるフォルダを選んでください。"
                    return@repeatOnLifecycle
                }
                error = null
                var position = engine.slideIndex(latestSettings.slideIndex, files.size)
                do {
                    val file = engine.slideFile(position, files.size, latestSettings.shuffleSeed, latestSettings.shuffle)
                    try {
                        photo = Photos.decode(context, files[file], maxOf(viewport.width, viewport.height))
                        error = null
                    } catch (
                        cancelled: CancellationException,
                    ) {
                        throw cancelled
                    } catch (_: Exception) {
                        photo = null
                        error = "画像を読み込めません。移動・削除されていないか確認してください。"
                    }
                    if (files.size <= 1) break
                    delay(engine.intervalSeconds(settings.interval) * 1000L)
                    position = engine.nextSlide(position, files.size)
                    update(latestSettings.copy(slideIndex = position))
                } while (isActive)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = "フォルダにアクセスできません。設定から選び直してください。"
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Ink).onSizeChanged { viewport = it }) {
        if (!editing) {
            ClockFace(shown, photo, Modifier.fillMaxSize().clickable { controls = !controls })
            if (controls) {
                Row(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(24.dp)) {
                    Text(if (settings.eco) "DESK TIME · 節約中" else "DESK TIME", color = Sand, letterSpacing = 4.sp, fontSize = 12.sp)
                }
                TextButton(onClick = {
                    editing = true
                }, modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp)) { Text("設定  ↗") }
                error?.let {
                    Text(
                        it,
                        color = Sand,
                        fontSize = 12.sp,
                        modifier = Modifier.align(Alignment.BottomStart).padding(24.dp).fillMaxWidth(.7f),
                    )
                }
            }
        } else {
            SettingsScreen(
                shown,
                settings,
                photo,
                photoCount,
                error,
                ::update,
                onImage = { imagePicker.launch(arrayOf("image/*")) },
                onFolder = { folderPicker.launch(null) },
                onBatterySettings = {
                    // 省電力モードの設定画面は端末依存。開けなければ大人しくエラーを出さずに待つ。
                    runCatching {
                        context.startActivity(
                            Intent(
                                android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS,
                            ),
                        )
                    }
                },
                onDone = {
                    editing = false
                    controls = false
                },
            )
        }
    }
}

@Composable
private fun ClockFace(
    settings: Settings,
    photo: ImageBitmap?,
    modifier: Modifier = Modifier,
    editable: Boolean = false,
    onMove: (Double, Double) -> Unit = { _, _ -> },
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var time by remember { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(settings.seconds, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                time = ZonedDateTime.now()
                delay(engine.delayToNextTick(System.currentTimeMillis(), settings.seconds))
            }
        }
    }
    BoxWithConstraints(modifier.clip(RoundedCornerShape(if (editable) 20.dp else 0.dp)).background(Color.Black)) {
        val density = LocalDensity.current
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        if (photo != null && settings.mode != 0) {
            val (scale, tx, ty) =
                photoTransform(
                    photo.width,
                    photo.height,
                    widthPx,
                    heightPx,
                    settings.imageZoom,
                    settings.imagePanX,
                    settings.imagePanY,
                )
            Image(
                photo,
                null,
                Modifier.fillMaxSize().graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = tx
                    translationY = ty
                },
                contentScale = ContentScale.Crop,
            )
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .27f)))
        }
        var clockSize by remember { mutableStateOf(IntSize.Zero) }
        val currentSettings by rememberUpdatedState(settings)
        val currentMove by rememberUpdatedState(onMove)
        val drag =
            if (editable) {
                Modifier.pointerInput(widthPx, heightPx, clockSize) {
                    detectDragGestures { change, amount ->
                        change.consume()
                        currentMove(
                            engine.coordinate(currentSettings.x + amount.x / (widthPx - clockSize.width).coerceAtLeast(1f)),
                            engine.coordinate(currentSettings.y + amount.y / (heightPx - clockSize.height).coerceAtLeast(1f)),
                        )
                    }
                }
            } else {
                Modifier
            }
        val digits = if (settings.seconds) 8 else 5
        val fit = ((maxWidth.value - 24f) / (digits * .62f)).coerceAtLeast(12f)
        val font =
            (maxWidth.value / (if (settings.seconds) 5.5f else 4f) * settings.size).coerceAtMost(
                minOf(fit, if (editable) 66f else 220f),
            )
        Column(
            Modifier
                .offset {
                    IntOffset(
                        ((widthPx - clockSize.width).coerceAtLeast(0f) * settings.x).roundToInt(),
                        (
                            (
                                heightPx -
                                    clockSize.height
                            ).coerceAtLeast(0f) *
                                settings.y
                        ).roundToInt(),
                    )
                }.then(drag)
                .onSizeChanged { clockSize = it }
                .then(if (editable) Modifier.border(1.dp, Sand.copy(alpha = .5f), RoundedCornerShape(12.dp)) else Modifier)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val subtitle = engine.date(time.year, time.monthValue, time.dayOfMonth, time.dayOfWeek.value, settings.date, settings.weekday)
            if (subtitle.isNotEmpty()) {
                Text(
                    subtitle,
                    color = Color(0xFFD9DAD4),
                    fontSize = (font * .17f).coerceIn(10f, 28f).sp,
                    letterSpacing = 1.sp,
                )
            }
            Text(
                engine.time(time.hour, time.minute, time.second, settings.use24, settings.seconds),
                color = Color(0xFFF1F0E8),
                fontSize =
                    font.sp / density.fontScale,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Light,
                maxLines = 1,
            )
            if (!settings.use24) {
                Text(
                    engine.period(time.hour, false),
                    color = Sand,
                    fontSize = (font * .15f).coerceIn(10f, 26f).sp,
                    letterSpacing = 3.sp,
                )
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    shown: Settings,
    s: Settings,
    photo: ImageBitmap?,
    count: Int,
    error: String?,
    update: (Settings) -> Unit,
    onImage: () -> Unit,
    onFolder: () -> Unit,
    onBatterySettings: () -> Unit,
    onDone: () -> Unit,
) {
    var intervalText by remember(s.interval) { mutableStateOf(s.interval.toString()) }
    val validInterval = intervalText.toIntOrNull()?.let { it in 1..3600 } == true
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(
                rememberScrollState(),
            ).padding(horizontal = 24.dp, vertical = 16.dp)
            .widthIn(max = 720.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("DESK TIME", color = Sand, fontSize = 11.sp, letterSpacing = 4.sp)
                Text("時計の設定", fontSize = 22.sp, modifier = Modifier.padding(top = 8.dp))
            }
            TextButton(enabled = validInterval || shown.mode != 2, onClick = onDone) { Text("完了") }
        }
        Spacer(Modifier.height(24.dp))
        ClockFace(shown, photo, Modifier.fillMaxWidth().height(220.dp), editable = true) { x, y -> update(s.copy(x = x, y = y)) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("時計をドラッグして表示位置を調整", color = Muted, fontSize = 12.sp)
            TextButton(onClick = { update(s.copy(x = .5, y = .5)) }) { Text("中央へ", fontSize = 12.sp) }
        }
        Section("01", "背景")
        if (s.eco) {
            val saved =
                if (s.mode == 2) {
                    "スライドショー"
                } else if (s.mode == 1) {
                    "写真 1 枚"
                } else {
                    "時計のみ"
                }
            Text(
                "節約中はスライドショーが止まり、写真1枚か時計のみになります。「写真 1 枚」を選べば壁紙はそのまま使えます。OFFにすると「$saved」へ戻ります。",
                color = Muted,
                fontSize = 12.sp,
                lineHeight = 20.sp,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("時計のみ", "写真 1 枚", "スライドショー").forEachIndexed { mode, name ->
                FilterChip(selected = shown.mode == mode, enabled = !(s.eco && mode == 2), onClick = {
                    if (mode == 0) {
                        update(s.copy(mode = 0))
                    } else if (mode == 1) {
                        onImage()
                    } else {
                        onFolder()
                    }
                }, label = { Text(name, fontSize = 12.sp) })
            }
        }
        if (shown.mode != 0) {
            Spacer(Modifier.height(12.dp))
            PhotoPreview(photo, s, update, Modifier.fillMaxWidth().height(220.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("ドラッグで移動、ピンチで拡大縮小", color = Muted, fontSize = 12.sp)
                TextButton(onClick = { update(s.copy(imageZoom = 1f, imagePanX = 0f, imagePanY = 0f)) }) { Text("リセット", fontSize = 12.sp) }
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("拡大率", fontSize = 12.sp)
                Slider(
                    value = s.imageZoom,
                    onValueChange = { update(s.copy(imageZoom = it)) },
                    valueRange = 1f..3f,
                    modifier = Modifier.weight(1f),
                )
                Text("${(s.imageZoom * 100).roundToInt()}%", color = Sand, fontSize = 12.sp)
            }
            TextButton(onClick = if (s.mode == 1) onImage else onFolder) { Text(if (s.mode == 1) "写真を選び直す" else "フォルダを選び直す  ·  $count 枚") }
            Text("写真は画面いっぱいに表示し、ドラッグとピンチで見せたい範囲を調整できます。", color = Muted, fontSize = 12.sp)
        }
        if (shown.mode == 2) {
            OutlinedTextField(
                value = intervalText,
                onValueChange = { value ->
                    if (value.length <= 4 && value.all { it.isDigit() }) {
                        intervalText = value
                        value.toIntOrNull()?.takeIf { it in 1..3600 }?.let { update(s.copy(interval = it)) }
                    }
                },
                label = { Text("切り替え間隔（秒）") },
                supportingText = {
                    Text(if (s.shuffle) "1〜3,600 秒 · シャッフルした並びで繰り返します" else "1〜3,600 秒 · ファイル名順に繰り返します")
                },
                isError = !validInterval,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            SettingSwitch("シャッフル（ランダム表示）", s.shuffle) { on ->
                update(
                    s.copy(
                        shuffle = on,
                        shuffleSeed = if (on) Random.nextInt() else s.shuffleSeed,
                        // slideIndex は「今の並びの中の位置」なので、並びが変わると別の写真を指す。0 にして新しい並びの先頭から始める。
                        slideIndex = 0,
                    ),
                )
            }
            Text(
                "ON の間は同じ並びを保存し、再起動後も続きから表示します。OFF にするとファイル名順の先頭に戻ります。",
                color = Muted,
                fontSize = 12.sp,
                lineHeight = 20.sp,
            )
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        Section("02", "時刻の表示")
        SettingSwitch("24時間表示", s.use24) { update(s.copy(use24 = it)) }
        SettingSwitch("日付", s.date) { update(s.copy(date = it)) }
        SettingSwitch("曜日", s.weekday) { update(s.copy(weekday = it)) }
        SettingSwitch("秒", shown.seconds, enabled = !s.eco) { update(s.copy(seconds = it)) }
        Text("文字サイズ", modifier = Modifier.padding(top = 16.dp))
        Slider(value = s.size, onValueChange = { update(s.copy(size = it)) }, valueRange = .5f..1.5f)
        Section("03", "常時表示")
        SettingSwitch("完全節約モード", s.eco) { update(s.copy(eco = it)) }
        if (s.eco) {
            Text(
                "スライドショーと秒表示を止め、時刻の更新を1分に1回、明るさを5%に固定します。写真1枚の壁紙は節約中でも使えます。他の設定は消えず、モードをOFFにすると戻ります。",
                color = Muted,
                fontSize = 12.sp,
                lineHeight = 20.sp,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            TextButton(onClick = onBatterySettings) { Text("端末の省電力設定を開く  ↗") }
            Text("端末の省電力モードや画面の自動回転オフは、アプリからは変更できません。設定画面で合わせて有効にしてください。", color = Muted, fontSize = 12.sp, lineHeight = 20.sp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("画面の明るさ")
            Text("${(engine.ecoBrightness(s.eco, s.brightness) * 100).roundToInt()}%", color = Sand)
        }
        Slider(
            value = s.brightness,
            onValueChange = { update(s.copy(brightness = it)) },
            valueRange = .05f..1f,
            enabled = !s.eco,
        )
        Text("表示中は自動ロックを停止します。秒をOFFにすると時刻の更新は1分に1回。画面をタップすると設定ボタンが現れます。", color = Muted, fontSize = 12.sp, lineHeight = 20.sp)
        Text(
            "長時間使う場合は明るさを下げてください。有機EL画面では同じ位置への固定表示で焼き付きが発生する場合があります。",
            color = Muted,
            fontSize = 12.sp,
            lineHeight = 20.sp,
            modifier = Modifier.padding(top = 12.dp, bottom = 28.dp),
        )
    }
}

@Composable private fun PhotoPreview(
    photo: ImageBitmap?,
    s: Settings,
    update: (Settings) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.clip(RoundedCornerShape(12.dp)).background(Color.Black)) {
        val viewW = constraints.maxWidth.toFloat()
        val viewH = constraints.maxHeight.toFloat()
        if (photo != null) {
            val imgW = photo.width
            val imgH = photo.height
            val base = maxOf(viewW / imgW, viewH / imgH)
            val current by rememberUpdatedState(s)
            val (scale, tx, ty) = photoTransform(imgW, imgH, viewW, viewH, s.imageZoom, s.imagePanX, s.imagePanY)
            Image(
                photo,
                null,
                Modifier
                    .fillMaxSize()
                    .pointerInput(imgW, imgH, viewW, viewH) {
                        detectTransformGestures { _, pan, zoomChange, _ ->
                            val newZoom = (current.imageZoom * zoomChange).coerceIn(1f, 3f)
                            val full = base * newZoom
                            val maxTx = (imgW * full - viewW) / 2f
                            val maxTy = (imgH * full - viewH) / 2f
                            val newX = if (maxTx > 0f) (current.imagePanX + pan.x / maxTx).coerceIn(-1f, 1f) else 0f
                            val newY = if (maxTy > 0f) (current.imagePanY + pan.y / maxTy).coerceIn(-1f, 1f) else 0f
                            update(current.copy(imageZoom = newZoom, imagePanX = newX, imagePanY = newY))
                        }
                    }.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = tx
                        translationY = ty
                    },
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable private fun Section(
    number: String,
    title: String,
) {
    HorizontalDivider(Modifier.padding(top = 20.dp, bottom = 20.dp), color = Color(0xFF2B302D))
    Row(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(number, color = Sand, fontSize = 12.sp)
        Text(title, fontWeight = FontWeight.Medium)
    }
}

@Composable private fun SettingSwitch(
    label: String,
    value: Boolean,
    enabled: Boolean = true,
    change: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label)
        Switch(
            checked = value,
            onCheckedChange = change,
            enabled = enabled,
            modifier =
                Modifier.semantics {
                    contentDescription =
                        label
                },
        )
    }
}

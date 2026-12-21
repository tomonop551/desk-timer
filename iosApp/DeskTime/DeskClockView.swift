import SwiftUI
import DeskTimeCore
import UniformTypeIdentifiers

private let sand = Color(red: 0.89, green: 0.80, blue: 0.65)
private let ink = Color(red: 0.035, green: 0.043, blue: 0.047)

struct DeskClockView: View {
    @Environment(\.scenePhase) private var phase
    @State private var settings = ClockSettings.load()
    @State private var editing = false
    @State private var controls = true
    @State private var photo: UIImage?
    @State private var photoCount = 0
    @State private var error: String?
    @State private var showPhotoPicker = false
    @State private var showFolderPicker = false
    @State private var originalBrightness: CGFloat?
    @State private var now = Date()
    @State private var intervalText = "30"

    private var active: Bool { phase == .active }
    // 節約モードは保存設定を上書きするだけ。OFF にすれば写真も間隔もそのまま戻る。
    private var ecoMode: Int { Int(clockEngine.ecoMode(eco: settings.eco, mode: Int32(settings.mode))) }
    private var ecoSeconds: Bool { clockEngine.ecoSeconds(eco: settings.eco, seconds: settings.seconds) }
    private var ecoBrightness: CGFloat { CGFloat(clockEngine.ecoBrightness(eco: settings.eco, brightness: Float(settings.brightness))) }
    // 節約モードの表示上書きは本画面とプレビューの両方に効かせる。
    private var shown: ClockSettings {
        var value = settings
        value.mode = ecoMode
        value.seconds = ecoSeconds
        return value
    }
    private var photoKey: String { "\(active)-\(ecoMode)-\(settings.interval)-\(settings.photoRevision)-\(settings.folderBookmark?.hashValue ?? 0)" }
    private var intervalValid: Bool { Int(intervalText).map { (1...3600).contains($0) } ?? false }

    var body: some View {
        ZStack {
            ink.ignoresSafeArea()
            if editing { settingsView }
            else {
                clockFace(editable: false)
                    .contentShape(Rectangle())
                    .onTapGesture { controls.toggle() }
                if controls {
                    VStack {
                        HStack { brand; Spacer() }.padding(24)
                        Spacer()
                        HStack(alignment: .bottom) {
                            if let error { Text(error).font(.caption).foregroundStyle(sand) }
                            Spacer()
                            Button("設定  ↗") { editing = true }.foregroundStyle(sand)
                        }.padding(24)
                    }
                }
            }
        }
        .statusBarHidden(!editing)
        .tint(sand)
        .onAppear { intervalText = String(settings.interval); applyDisplay() }
        .onDisappear { restoreDisplay() }
        .onChange(of: phase) { _ in applyDisplay() }
        .onChange(of: settings.brightness) { _ in if active { UIScreen.main.brightness = ecoBrightness } }
        .onChange(of: settings.eco) { _ in if active { UIScreen.main.brightness = ecoBrightness } }
        .task(id: settings) {
            do { try await Task.sleep(nanoseconds: 250_000_000); settings.save() } catch { }
        }
        .task(id: "\(active)-\(ecoSeconds)") {
            guard active else { return }
            while !Task.isCancelled {
                now = Date()
                let delay = clockEngine.delayToNextTick(epochMillis: Int64(now.timeIntervalSince1970 * 1000), showSeconds: ecoSeconds)
                do { try await Task.sleep(nanoseconds: UInt64(delay) * 1_000_000) } catch { return }
            }
        }
        .task(id: "\(controls)-\(editing)-\(active)") {
            guard controls && !editing && active else { return }
            do { try await Task.sleep(nanoseconds: 5_000_000_000); controls = false } catch { }
        }
        .task(id: photoKey) { await runSlideshow() }
        .sheet(isPresented: $showPhotoPicker) {
            PhotoPicker { result in
                showPhotoPicker = false
                switch result {
                case .success: settings.mode = 1; settings.photoRevision += 1; settings.slideIndex = 0; error = nil
                case .failure(let failure): error = failure.localizedDescription
                }
            }
        }
        .fileImporter(isPresented: $showFolderPicker, allowedContentTypes: [.folder]) { result in
            do {
                let url = try result.get()
                let accessed = url.startAccessingSecurityScopedResource()
                defer { if accessed { url.stopAccessingSecurityScopedResource() } }
                settings.folderBookmark = try url.bookmarkData(options: [.minimalBookmark], includingResourceValuesForKeys: nil, relativeTo: nil)
                settings.mode = 2
                settings.photoRevision += 1
                settings.slideIndex = 0
                error = nil
            } catch { self.error = error.localizedDescription }
        }
    }

    private var brand: some View { Text(settings.eco ? "DESK TIME · 節約中" : "DESK TIME").font(.system(size: 11, weight: .medium)).tracking(4).foregroundStyle(sand) }

    private func applyDisplay() {
        if active {
            if originalBrightness == nil { originalBrightness = UIScreen.main.brightness }
            UIApplication.shared.isIdleTimerDisabled = true
            UIScreen.main.brightness = ecoBrightness
        } else { settings.save(); restoreDisplay() }
    }
    private func restoreDisplay() {
        UIApplication.shared.isIdleTimerDisabled = false
        if let brightness = originalBrightness { UIScreen.main.brightness = brightness; originalBrightness = nil }
    }

    @MainActor private func runSlideshow() async {
        guard active else { return }
        photo = nil
        photoCount = 0
        error = nil
        guard ecoMode != 0 else { return }
        var selection = settings
        selection.mode = ecoMode
        do {
            let files = try await PhotoLibrary.shared.files(selection)
            try Task.checkCancellation()
            photoCount = files.count
            var index = Int(clockEngine.slideIndex(saved: Int32(selection.slideIndex), count: Int32(files.count)))
            while !Task.isCancelled {
                do {
                    let next = try await PhotoLibrary.shared.image(files[index], bookmark: selection.mode == 2 ? selection.folderBookmark : nil)
                    try Task.checkCancellation()
                    photo = next
                    error = nil
                } catch is CancellationError { return }
                catch { photo = nil; self.error = error.localizedDescription }
                guard files.count > 1 else { return }
                try await Task.sleep(nanoseconds: UInt64(selection.interval) * 1_000_000_000)
                index = Int(clockEngine.nextSlide(index: Int32(index), count: Int32(files.count)))
                settings.slideIndex = index
            }
        } catch is CancellationError { }
        catch { self.error = error.localizedDescription }
    }

    private func clockFace(editable: Bool) -> some View {
        GeometryReader { geometry in
            ZStack(alignment: .topLeading) {
                Color.black
                if let photo, shown.mode != 0 {
                    PhotoLayer(
                        photo: photo,
                        zoom: $settings.imageZoom,
                        panX: $settings.imagePanX,
                        panY: $settings.imagePanY,
                        size: geometry.size,
                        editable: editable
                    )
                    // タッチを写真レイヤーのジェスチャーへ通す。
                    Color.black.opacity(0.27).allowsHitTesting(false)
                }
                ClockLabel(settings: shown, now: now, editable: editable, available: geometry.size)
                    .modifier(ClockPosition(x: $settings.x, y: $settings.y, available: geometry.size, editable: editable))
            }.coordinateSpace(name: "clockFace")
        }
        .clipShape(RoundedRectangle(cornerRadius: editable ? 20 : 0))
    }

    private var settingsView: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack {
                    VStack(alignment: .leading, spacing: 8) { brand; Text("時計の設定").font(.title3) }
                    Spacer()
                    Button("完了") { editing = false; controls = false }.disabled(shown.mode == 2 && !intervalValid)
                }
                clockFace(editable: true).frame(height: 220)
                HStack { Text("時計をドラッグして表示位置を調整").font(.caption).foregroundStyle(.secondary); Spacer(); Button("中央へ") { settings.x = 0.5; settings.y = 0.5 }.font(.caption) }
                section("01", "背景")
                if settings.eco {
                    Text("節約中はスライドショーが止まり、写真1枚か時計のみになります。「写真 1 枚」を選べば壁紙はそのまま使えます。OFFにすると保存済みの設定へ戻ります。").font(.caption).foregroundStyle(.secondary)
                }
                HStack(spacing: 8) {
                    modeButton("時計のみ", mode: 0) { settings.mode = 0 }
                    modeButton("写真 1 枚", mode: 1) { showPhotoPicker = true }
                    modeButton("スライドショー", mode: 2) { showFolderPicker = true }.disabled(settings.eco)
                }
                if shown.mode != 0 {
                    Button(settings.mode == 1 ? "写真を選び直す" : "フォルダを選び直す  ·  \(photoCount) 枚") {
                        if settings.mode == 1 { showPhotoPicker = true } else { showFolderPicker = true }
                    }.font(.subheadline)
                    HStack(spacing: 12) {
                        Text("拡大率").font(.caption).foregroundStyle(.secondary)
                        Slider(value: $settings.imageZoom, in: 1...3)
                        Text("\(Int((settings.imageZoom * 100).rounded()))%").font(.caption).foregroundStyle(sand)
                        Button("リセット") {
                            settings.imageZoom = 1
                            settings.imagePanX = 0
                            settings.imagePanY = 0
                        }.font(.caption)
                    }
                    Text("写真は画面いっぱいに表示し、プレビューをドラッグ・ピンチ、またはスライダーで見せたい範囲を調整できます。").font(.caption).foregroundStyle(.secondary)
                }
                if shown.mode == 2 {
                    HStack {
                        Text("切り替え間隔")
                        TextField("30", text: $intervalText).keyboardType(.numberPad).multilineTextAlignment(.trailing).textFieldStyle(.roundedBorder).frame(width: 90)
                            .onChange(of: intervalText) { text in if let value = Int(text), (1...3600).contains(value) { settings.interval = value } }
                        Text("秒")
                    }
                    Text("1〜3,600 秒 · ファイル名順に繰り返します").font(.caption).foregroundStyle(intervalValid ? Color.secondary : Color.red)
                }
                if let error { Text(error).font(.caption).foregroundStyle(.red) }
                section("02", "時刻の表示")
                Toggle("24時間表示", isOn: $settings.use24)
                Toggle("日付", isOn: $settings.date)
                Toggle("曜日", isOn: $settings.weekday)
                Toggle("秒", isOn: $settings.seconds).disabled(settings.eco)
                Text("文字サイズ").padding(.top, 8)
                Slider(value: $settings.size, in: 0.5...1.5)
                section("03", "常時表示")
                Toggle("完全節約モード", isOn: $settings.eco)
                if settings.eco {
                    Text("スライドショーと秒表示を止め、時刻の更新を1分に1回、明るさを5%に固定します。写真1枚の壁紙は節約中でも使えます。他の設定は消えず、モードをOFFにすると戻ります。").font(.caption).foregroundStyle(.secondary)
                    Button("設定アプリを開く  ↗") {
                        if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
                    }.font(.subheadline)
                    Text("iOSの省電力モードはアプリから変更できません。設定アプリの「バッテリー」で有効にしてください。").font(.caption).foregroundStyle(.secondary)
                }
                HStack { Text("画面の明るさ"); Spacer(); Text("\(Int(ecoBrightness * 100))%").foregroundStyle(sand) }
                Slider(value: $settings.brightness, in: 0.05...1).disabled(settings.eco)
                Text("表示中は自動ロックを停止します。秒をOFFにすると時刻の更新は1分に1回。画面をタップすると設定ボタンが現れます。").font(.caption).foregroundStyle(.secondary)
                Text("長時間使う場合は明るさを下げてください。有機EL画面では同じ位置への固定表示で焼き付きが発生する場合があります。").font(.caption).foregroundStyle(.secondary)
            }.padding(24).frame(maxWidth: 720)
        }.scrollDismissesKeyboard(.interactively)
    }
    private func section(_ number: String, _ title: String) -> some View {
        VStack(alignment: .leading, spacing: 16) {
            Divider().padding(.top, 8)
            HStack(spacing: 12) { Text(number).font(.caption).foregroundStyle(sand); Text(title).fontWeight(.medium) }
        }
    }
    private func modeButton(_ title: String, mode: Int, action: @escaping () -> Void) -> some View {
        Button(action: action) { Text(title).font(.caption).padding(.horizontal, 12).padding(.vertical, 12)
            .background(settings.mode == mode ? sand.opacity(0.18) : Color.white.opacity(0.05))
            .clipShape(RoundedRectangle(cornerRadius: 12))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(settings.mode == mode ? sand : .clear)) }
    }
}

private struct ClockLabel: View {
    let settings: ClockSettings
    let now: Date
    let editable: Bool
    let available: CGSize
    var body: some View {
        let parts = Calendar.current.dateComponents([.year, .month, .day, .weekday, .hour, .minute, .second], from: now)
        let digits = settings.seconds ? 8.0 : 5.0
        let fit = max(12, (available.width - 24) / (digits * 0.62))
        let font = min(fit, min(editable ? 66.0 : 220.0, available.width / (settings.seconds ? 5.5 : 4) * settings.size))
        let date = clockEngine.date(year: Int32(parts.year!), month: Int32(parts.month!), day: Int32(parts.day!), weekday: Int32((parts.weekday! + 5) % 7 + 1), showDate: settings.date, showWeekday: settings.weekday)
        VStack(spacing: 4) {
            if !date.isEmpty { Text(date).font(.system(size: max(10, min(28, font * 0.17)))).tracking(1).foregroundStyle(Color.white.opacity(0.85)) }
            Text(clockEngine.time(hour: Int32(parts.hour!), minute: Int32(parts.minute!), second: Int32(parts.second!), use24Hour: settings.use24, showSeconds: settings.seconds))
                .font(.system(size: font, weight: .light, design: .monospaced)).lineLimit(1).minimumScaleFactor(0.3).foregroundStyle(Color(red: 0.945, green: 0.941, blue: 0.91))
            if !settings.use24 { Text(clockEngine.period(hour: Int32(parts.hour!), use24Hour: false)).font(.system(size: max(10, min(26, font * 0.15)))).tracking(3).foregroundStyle(sand) }
        }.padding(12).overlay(RoundedRectangle(cornerRadius: 12).stroke(editable ? sand.opacity(0.5) : .clear))
    }
}

private struct ClockPosition: ViewModifier {
    @Binding var x: Double
    @Binding var y: Double
    let available: CGSize
    let editable: Bool
    @State private var size: CGSize = .zero
    @State private var dragStart: CGPoint?
    func body(content: Content) -> some View {
        content
            .background(GeometryReader { proxy in Color.clear.onAppear { size = proxy.size }.onChange(of: proxy.size) { size = $0 } })
            .offset(x: max(0, available.width - size.width) * x, y: max(0, available.height - size.height) * y)
            .gesture(DragGesture(coordinateSpace: .named("clockFace")).onChanged { value in
                guard editable else { return }
                if dragStart == nil { dragStart = CGPoint(x: x, y: y) }
                guard let start = dragStart else { return }
                x = clockEngine.coordinate(value: start.x + value.translation.width / max(1, available.width - size.width))
                y = clockEngine.coordinate(value: start.y + value.translation.height / max(1, available.height - size.height))
            }.onEnded { _ in dragStart = nil }, including: editable ? .all : .none)
    }
}

private struct PhotoLayer: View {
    let photo: UIImage
    @Binding var zoom: Double
    @Binding var panX: Double
    @Binding var panY: Double
    let size: CGSize
    let editable: Bool
    @State private var dragBase: PhotoBase?
    @State private var pinchBase: PhotoBase?

    private struct PhotoBase {
        let zoom: Double
        let panX: Double
        let panY: Double
    }

    var body: some View {
        let transform = clockEngine.photoTransform(
            imageWidth: Float(photo.size.width),
            imageHeight: Float(photo.size.height),
            viewWidth: Float(size.width),
            viewHeight: Float(size.height),
            zoom: Float(zoom),
            panX: Float(panX),
            panY: Float(panY)
        )
        Image(uiImage: photo)
            .resizable()
            .scaledToFill()
            .frame(width: size.width, height: size.height)
            .scaleEffect(CGFloat(transform.scale))
            .offset(x: CGFloat(transform.tx), y: CGFloat(transform.ty))
            .clipped()
            .contentShape(Rectangle())
            .simultaneousGesture(dragGesture, including: editable ? .all : .none)
            .simultaneousGesture(pinchGesture, including: editable ? .all : .none)
    }

    private var dragGesture: some Gesture {
        DragGesture()
            .onChanged { value in
                let base = dragBase ?? PhotoBase(zoom: zoom, panX: panX, panY: panY)
                if dragBase == nil { dragBase = base }
                update(base, zoomChange: 1, dragX: Float(value.translation.width), dragY: Float(value.translation.height))
            }
            .onEnded { _ in dragBase = nil }
    }

    private var pinchGesture: some Gesture {
        MagnificationGesture()
            .onChanged { value in
                let base = pinchBase ?? PhotoBase(zoom: zoom, panX: panX, panY: panY)
                if pinchBase == nil { pinchBase = base }
                update(base, zoomChange: Float(value), dragX: 0, dragY: 0)
            }
            .onEnded { _ in pinchBase = nil }
    }

    private func update(_ base: PhotoBase, zoomChange: Float, dragX: Float, dragY: Float) {
        let next = clockEngine.photoGesture(
            imageWidth: Float(photo.size.width),
            imageHeight: Float(photo.size.height),
            viewWidth: Float(size.width),
            viewHeight: Float(size.height),
            zoom: Float(base.zoom),
            panX: Float(base.panX),
            panY: Float(base.panY),
            zoomChange: zoomChange,
            dragX: dragX,
            dragY: dragY
        )
        zoom = Double(next.zoom)
        panX = Double(next.panX)
        panY = Double(next.panY)
    }
}

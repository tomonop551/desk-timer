import Foundation
import DeskTimeCore

let clockEngine = ClockEngine()

struct ClockSettings: Codable, Hashable {
    var mode = 0
    var use24 = true
    var seconds = false
    var date = true
    var weekday = true
    var interval = 30
    var x = 0.5
    var y = 0.5
    var size = 1.0
    var brightness = 0.35
    var imageZoom = 1.0
    var imagePanX = 0.0
    var imagePanY = 0.0
    var eco = false // 完全節約モード: 保存設定は壊さず表示上だけ上書きする
    var folderBookmark: Data?
    var photoRevision = 0
    var slideIndex = 0

    // eco・slideIndex・画像の拡大率/位置は後から加えたキーのため、古い保存データでは欠落する。既定値で救済する。
    private enum CodingKeys: String, CodingKey {
        case mode, use24, seconds, date, weekday, interval, x, y, size, brightness, eco, folderBookmark, photoRevision, slideIndex
        case imageZoom, imagePanX, imagePanY
    }
    init() {}
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        mode = try c.decodeIfPresent(Int.self, forKey: .mode) ?? 0
        use24 = try c.decodeIfPresent(Bool.self, forKey: .use24) ?? true
        seconds = try c.decodeIfPresent(Bool.self, forKey: .seconds) ?? false
        date = try c.decodeIfPresent(Bool.self, forKey: .date) ?? true
        weekday = try c.decodeIfPresent(Bool.self, forKey: .weekday) ?? true
        interval = try c.decodeIfPresent(Int.self, forKey: .interval) ?? 30
        x = try c.decodeIfPresent(Double.self, forKey: .x) ?? 0.5
        y = try c.decodeIfPresent(Double.self, forKey: .y) ?? 0.5
        size = try c.decodeIfPresent(Double.self, forKey: .size) ?? 1.0
        brightness = try c.decodeIfPresent(Double.self, forKey: .brightness) ?? 0.35
        imageZoom = try c.decodeIfPresent(Double.self, forKey: .imageZoom) ?? 1.0
        imagePanX = try c.decodeIfPresent(Double.self, forKey: .imagePanX) ?? 0.0
        imagePanY = try c.decodeIfPresent(Double.self, forKey: .imagePanY) ?? 0.0
        eco = try c.decodeIfPresent(Bool.self, forKey: .eco) ?? false
        folderBookmark = try c.decodeIfPresent(Data.self, forKey: .folderBookmark)
        photoRevision = try c.decodeIfPresent(Int.self, forKey: .photoRevision) ?? 0
        slideIndex = try c.decodeIfPresent(Int.self, forKey: .slideIndex) ?? 0
    }

    static func load() -> ClockSettings {
        guard let data = UserDefaults.standard.data(forKey: "clock.settings"),
              var value = try? JSONDecoder().decode(Self.self, from: data) else { return Self() }
        value.interval = Int(clockEngine.intervalSeconds(value: Int32(clamping: value.interval)))
        value.x = clockEngine.coordinate(value: value.x)
        value.y = clockEngine.coordinate(value: value.y)
        value.size = min(1.5, max(0.5, value.size))
        value.brightness = min(1, max(0.05, value.brightness))
        value.imageZoom = Double(clockEngine.imageZoom(value: Float(value.imageZoom)))
        value.imagePanX = Double(clockEngine.imagePan(value: Float(value.imagePanX)))
        value.imagePanY = Double(clockEngine.imagePan(value: Float(value.imagePanY)))
        value.slideIndex = max(0, value.slideIndex)
        return value
    }
    func save() {
        if let data = try? JSONEncoder().encode(self) { UserDefaults.standard.set(data, forKey: "clock.settings") }
    }
}

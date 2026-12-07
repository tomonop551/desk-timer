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
    var folderBookmark: Data?
    var photoRevision = 0
    var slideIndex = 0

    static func load() -> ClockSettings {
        guard let data = UserDefaults.standard.data(forKey: "clock.settings"),
              var value = try? JSONDecoder().decode(Self.self, from: data) else { return Self() }
        value.interval = Int(clockEngine.intervalSeconds(value: Int32(clamping: value.interval)))
        value.x = clockEngine.coordinate(value: value.x)
        value.y = clockEngine.coordinate(value: value.y)
        value.size = min(1.5, max(0.5, value.size))
        value.brightness = min(1, max(0.05, value.brightness))
        value.slideIndex = max(0, value.slideIndex)
        return value
    }
    func save() {
        if let data = try? JSONEncoder().encode(self) { UserDefaults.standard.set(data, forKey: "clock.settings") }
    }
}

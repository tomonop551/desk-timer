import SwiftUI
import PhotosUI
import UniformTypeIdentifiers
import ImageIO

private func downsample(_ url: URL) throws -> UIImage {
    let sourceOptions = [kCGImageSourceShouldCache: false] as CFDictionary
    guard let source = CGImageSourceCreateWithURL(url as CFURL, sourceOptions),
          let cgImage = CGImageSourceCreateThumbnailAtIndex(source, 0, [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceCreateThumbnailWithTransform: true,
            kCGImageSourceThumbnailMaxPixelSize: 2048,
            kCGImageSourceShouldCacheImmediately: true
          ] as CFDictionary) else { throw PhotoError.unreadable }
    return UIImage(cgImage: cgImage)
}

enum PhotoError: LocalizedError {
    case unreadable, empty, unavailable
    var errorDescription: String? {
        switch self {
        case .unreadable: return "画像を読み込めません。別の写真を選んでください。"
        case .empty: return "フォルダに画像がありません。別のフォルダを選んでください。"
        case .unavailable: return "フォルダにアクセスできません。もう一度選択してください。"
        }
    }
}

actor PhotoLibrary {
    static let shared = PhotoLibrary()
    static var fixedURL: URL {
        FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0].appendingPathComponent("selected-photo.jpg")
    }
    private func folder(_ bookmark: Data?) throws -> URL {
        guard let bookmark else { throw PhotoError.unavailable }
        var stale = false
        return try URL(resolvingBookmarkData: bookmark, options: [.withoutUI], relativeTo: nil, bookmarkDataIsStale: &stale)
    }
    func files(_ settings: ClockSettings) throws -> [URL] {
        if settings.mode == 1 { return [Self.fixedURL] }
        let root = try folder(settings.folderBookmark)
        let accessed = root.startAccessingSecurityScopedResource()
        defer { if accessed { root.stopAccessingSecurityScopedResource() } }
        let files = try FileManager.default.contentsOfDirectory(at: root, includingPropertiesForKeys: [.isRegularFileKey, .contentTypeKey], options: [.skipsHiddenFiles])
            .filter { url in
                guard let values = try? url.resourceValues(forKeys: [.isRegularFileKey, .contentTypeKey]) else { return false }
                return values.isRegularFile == true && values.contentType?.conforms(to: .image) == true
            }.sorted { $0.lastPathComponent.lowercased() < $1.lastPathComponent.lowercased() }
        guard !files.isEmpty else { throw PhotoError.empty }
        return files
    }
    func image(_ url: URL, bookmark: Data?) throws -> UIImage {
        let root = try bookmark.map { try folder($0) }
        let accessed = root?.startAccessingSecurityScopedResource() ?? false
        defer { if accessed { root?.stopAccessingSecurityScopedResource() } }
        return try downsample(url)
    }
}

struct PhotoPicker: UIViewControllerRepresentable {
    var completion: (Result<Void, Error>) -> Void
    func makeCoordinator() -> Coordinator { Coordinator(completion) }
    func makeUIViewController(context: Context) -> PHPickerViewController {
        var configuration = PHPickerConfiguration()
        configuration.filter = .images
        configuration.selectionLimit = 1
        let picker = PHPickerViewController(configuration: configuration)
        picker.delegate = context.coordinator
        return picker
    }
    func updateUIViewController(_ controller: PHPickerViewController, context: Context) {}
    final class Coordinator: NSObject, PHPickerViewControllerDelegate {
        let completion: (Result<Void, Error>) -> Void
        init(_ completion: @escaping (Result<Void, Error>) -> Void) { self.completion = completion }
        func picker(_ picker: PHPickerViewController, didFinishPicking results: [PHPickerResult]) {
            picker.dismiss(animated: true)
            guard let result = results.first else { return }
            // The provider delivers a temporary file: downsample before it is released.
            result.itemProvider.loadFileRepresentation(forTypeIdentifier: UTType.image.identifier) { url, error in
                let outcome: Result<Void, Error>
                do {
                    guard let url else { throw error ?? PhotoError.unreadable }
                    guard let data = try downsample(url).jpegData(compressionQuality: 0.9) else { throw PhotoError.unreadable }
                    try data.write(to: PhotoLibrary.fixedURL, options: .atomic)
                    outcome = .success(())
                } catch { outcome = .failure(error) }
                DispatchQueue.main.async { self.completion(outcome) }
            }
        }
    }
}

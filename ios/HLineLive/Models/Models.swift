import Foundation

struct PlaylistSource: Identifiable, Codable, Equatable, Hashable {
    var id: String
    var name: String
    var url: String
}

struct Channel: Identifiable, Codable, Equatable, Hashable {
    var id: String { "\(sourceId):\(index)" }

    var name: String
    var url: String
    var logo: String?
    var group: String
    var tvgId: String?
    var tvgName: String?
    var userAgent: String?
    var referrer: String?
    var origin: String?
    var cookie: String?
    var sourceId: String
    var index: Int
    var globalNumber: Int
    var backupUrls: [String] = []

    var allUrls: [String] {
        backupUrls.isEmpty ? [url] : [url] + backupUrls
    }

    var number: Int {
        globalNumber > 0 ? globalNumber : index + 1
    }

    var isYouTube: Bool {
        let lower = url.lowercased()
        return lower.contains("youtube.com/") || lower.contains("youtu.be/")
    }

    var favoriteKey: String {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.isEmpty ? url : trimmed
    }

    var displayGroup: String {
        let trimmed = group.trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.isEmpty ? "默认分组" : trimmed
    }
}

enum AppConstants {
    static let defaultSourceId = "main"
    static let defaultSourceName = "HLine 直播源"
    static let defaultSourceURL = "https://fastly.jsdelivr.net/gh/Harleyline/hline-home@main/playlist-filtered.m3u8"
    static let defaultSourceFallbackURL = "https://raw.githubusercontent.com/Harleyline/hline-home/main/playlist-filtered.m3u8"
    static let defaultUserAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1"
}

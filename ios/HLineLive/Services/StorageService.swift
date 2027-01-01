import Foundation

final class StorageService {
    static let shared = StorageService()

    private let fm = FileManager.default
    private let encoder = JSONEncoder()
    private let decoder = JSONDecoder()

    private let favoritesKey = "hline_live_favorites"
    private let recentsKey = "hline_live_recents"
    private let seededKey = "hline_live_default_seeded"
    private let lastChannelURLKey = "hline_live_last_channel_url"

    private var baseDir: URL {
        let dir = fm.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("HLineLive", isDirectory: true)
        if !fm.fileExists(atPath: dir.path) {
            try? fm.createDirectory(at: dir, withIntermediateDirectories: true)
        }
        return dir
    }

    private var sourcesURL: URL {
        baseDir.appendingPathComponent("sources.json")
    }

    private func channelsURL(for sourceId: String) -> URL {
        let safe = sourceId.replacingOccurrences(of: "/", with: "_")
        return baseDir.appendingPathComponent("channels_\(safe).json")
    }

    func loadSources() -> [PlaylistSource] {
        guard let data = try? Data(contentsOf: sourcesURL),
              let list = try? decoder.decode([PlaylistSource].self, from: data) else {
            return []
        }
        return list
    }

    func saveSources(_ sources: [PlaylistSource]) {
        guard let data = try? encoder.encode(sources) else { return }
        try? data.write(to: sourcesURL, options: .atomic)
    }

    func loadChannels(for sourceId: String) -> [Channel] {
        let url = channelsURL(for: sourceId)
        guard let data = try? Data(contentsOf: url),
              let list = try? decoder.decode([Channel].self, from: data) else {
            return []
        }
        return list
    }

    func saveChannels(_ channels: [Channel], for sourceId: String) {
        guard let data = try? encoder.encode(channels) else { return }
        try? data.write(to: channelsURL(for: sourceId), options: .atomic)
    }

    func deleteChannels(for sourceId: String) {
        try? fm.removeItem(at: channelsURL(for: sourceId))
    }

    var isDefaultSeeded: Bool {
        get { UserDefaults.standard.bool(forKey: seededKey) }
        set { UserDefaults.standard.set(newValue, forKey: seededKey) }
    }

    func loadFavorites() -> Set<String> {
        let arr = UserDefaults.standard.stringArray(forKey: favoritesKey) ?? []
        return Set(arr)
    }

    func saveFavorites(_ favorites: Set<String>) {
        UserDefaults.standard.set(Array(favorites), forKey: favoritesKey)
    }

    func loadRecents() -> [String] {
        UserDefaults.standard.stringArray(forKey: recentsKey) ?? []
    }

    func saveRecents(_ recents: [String]) {
        UserDefaults.standard.set(Array(recents.prefix(30)), forKey: recentsKey)
    }

    var lastChannelURL: String? {
        get { UserDefaults.standard.string(forKey: lastChannelURLKey) }
        set { UserDefaults.standard.set(newValue, forKey: lastChannelURLKey) }
    }
}

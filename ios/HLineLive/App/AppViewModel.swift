import Foundation
import SwiftUI

enum SidebarTab: String, CaseIterable, Identifiable {
    case all = "全部"
    case favorites = "收藏"
    case recents = "最近"

    var id: String { rawValue }
}

@MainActor
final class AppViewModel: ObservableObject {
    @Published var sources: [PlaylistSource] = []
    @Published var channels: [Channel] = []
    @Published var favorites: Set<String> = []
    @Published var recents: [String] = []

    @Published var selectedTab: SidebarTab = .all
    @Published var selectedGroup: String = "全部分组"
    @Published var searchQuery: String = ""

    @Published var isLoadingSources: Bool = false
    @Published var statusMessage: String?
    @Published var errorMessage: String?

    @Published var activePlayerChannel: Channel?

    private let store = StorageService.shared

    init() {
        loadLocalState()
    }

    var groups: [String] {
        var seen = Set<String>()
        var ordered: [String] = ["全部分组"]
        for ch in channels {
            let g = ch.displayGroup
            if seen.insert(g).inserted {
                ordered.append(g)
            }
        }
        return ordered
    }

    var filteredChannels: [Channel] {
        var list = channels

        switch selectedTab {
        case .all:
            if selectedGroup != "全部分组" {
                list = list.filter { $0.displayGroup == selectedGroup }
            }
        case .favorites:
            list = list.filter { favorites.contains($0.favoriteKey) }
        case .recents:
            let order = Dictionary(uniqueKeysWithValues: recents.enumerated().map { ($0.element, $0.offset) })
            list = list
                .filter { order[$0.url] != nil }
                .sorted { (order[$0.url] ?? Int.max) < (order[$1.url] ?? Int.max) }
        }

        let q = searchQuery.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if !q.isEmpty {
            list = list.filter {
                $0.name.lowercased().contains(q) ||
                $0.displayGroup.lowercased().contains(q)
            }
        }
        return list
    }

    func channelCount(in group: String) -> Int {
        if group == "全部分组" { return channels.count }
        return channels.filter { $0.displayGroup == group }.count
    }

    func isFavorite(_ channel: Channel) -> Bool {
        favorites.contains(channel.favoriteKey)
    }

    func toggleFavorite(_ channel: Channel) {
        let key = channel.favoriteKey
        if favorites.contains(key) {
            favorites.remove(key)
        } else {
            favorites.insert(key)
        }
        store.saveFavorites(favorites)
    }

    func markPlayed(_ channel: Channel) {
        var list = recents.filter { $0 != channel.url }
        list.insert(channel.url, at: 0)
        recents = Array(list.prefix(30))
        store.saveRecents(recents)
        store.lastChannelURL = channel.url
    }

    func nextChannel(after current: Channel) -> Channel? {
        let pool = filteredChannels.isEmpty ? channels : filteredChannels
        guard let idx = pool.firstIndex(where: { $0.id == current.id }), !pool.isEmpty else {
            return pool.first
        }
        return pool[(idx + 1) % pool.count]
    }

    func previousChannel(before current: Channel) -> Channel? {
        let pool = filteredChannels.isEmpty ? channels : filteredChannels
        guard let idx = pool.firstIndex(where: { $0.id == current.id }), !pool.isEmpty else {
            return pool.first
        }
        return pool[(idx - 1 + pool.count) % pool.count]
    }

    func loadLocalState() {
        favorites = store.loadFavorites()
        recents = store.loadRecents()
        sources = store.loadSources()

        if !sources.isEmpty {
            rebuildMergedChannels()
            if channels.isEmpty {
                Task { await refreshAllSources() }
            }
        } else if !store.isDefaultSeeded {
            Task { await seedDefaultSource() }
        }
    }

    func seedDefaultSource() async {
        isLoadingSources = true
        errorMessage = nil
        statusMessage = "正在接入官方直播源…"
        defer { isLoadingSources = false }

        do {
            let text = try await downloadPlaylistText(url: AppConstants.defaultSourceURL)
            let parsed = M3UParser.parse(text, sourceId: AppConstants.defaultSourceId)
            guard !parsed.isEmpty else {
                errorMessage = "未解析到有效频道"
                statusMessage = nil
                return
            }
            let src = PlaylistSource(
                id: AppConstants.defaultSourceId,
                name: AppConstants.defaultSourceName,
                url: AppConstants.defaultSourceURL
            )
            sources = [src]
            store.saveSources(sources)
            store.saveChannels(parsed, for: src.id)
            store.isDefaultSeeded = true
            rebuildMergedChannels()
            statusMessage = "已加载 \(parsed.count) 个频道"
        } catch {
            errorMessage = "直播源加载失败：\(error.localizedDescription)"
            statusMessage = nil
        }
    }

    func addSource(name: String, url: String) async -> Bool {
        let cleanURL = url.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanURL.isEmpty, cleanURL.lowercased().hasPrefix("http") else {
            errorMessage = "请输入有效的 http:// 或 https:// 订阅地址"
            return false
        }
        let cleanName = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let sourceId = UUID().uuidString.prefix(8).lowercased()
        let src = PlaylistSource(
            id: String(sourceId),
            name: cleanName.isEmpty ? "自定义源" : cleanName,
            url: cleanURL
        )

        isLoadingSources = true
        errorMessage = nil
        statusMessage = "正在更新 \(src.name)…"
        defer { isLoadingSources = false }

        do {
            let text = try await downloadPlaylistText(url: cleanURL)
            let parsed = M3UParser.parse(text, sourceId: src.id)
            guard !parsed.isEmpty else {
                errorMessage = "订阅已下载，但没有解析到有效频道"
                statusMessage = nil
                return false
            }
            sources.append(src)
            store.saveSources(sources)
            store.saveChannels(parsed, for: src.id)
            rebuildMergedChannels()
            statusMessage = "已添加 \(parsed.count) 个频道"
            return true
        } catch {
            errorMessage = "添加失败：\(error.localizedDescription)"
            statusMessage = nil
            return false
        }
    }

    func refreshAllSources() async {
        guard !sources.isEmpty else {
            await seedDefaultSource()
            return
        }
        isLoadingSources = true
        errorMessage = nil
        statusMessage = "正在刷新全部播放列表…"
        defer { isLoadingSources = false }

        var successCount = 0
        for src in sources {
            do {
                let text = try await downloadPlaylistText(url: src.url)
                let parsed = M3UParser.parse(text, sourceId: src.id)
                if !parsed.isEmpty {
                    store.saveChannels(parsed, for: src.id)
                    successCount += 1
                }
            } catch {
                // Keep existing cached channels for failed sources
            }
        }
        rebuildMergedChannels()
        if successCount > 0 {
            statusMessage = "已更新 \(successCount)/\(sources.count) 个源，共 \(channels.count) 个频道"
        } else {
            errorMessage = "刷新失败，已保留本地缓存"
            statusMessage = nil
        }
    }

    func deleteSource(_ source: PlaylistSource) {
        sources.removeAll { $0.id == source.id }
        store.saveSources(sources)
        store.deleteChannels(for: source.id)
        rebuildMergedChannels()
    }

    private func rebuildMergedChannels() {
        var merged: [Channel] = []
        for src in sources {
            let list = store.loadChannels(for: src.id)
            merged.append(contentsOf: list)
        }
        for i in merged.indices {
            merged[i].globalNumber = i + 1
        }
        channels = merged
        if !groups.contains(selectedGroup) {
            selectedGroup = "全部分组"
        }
    }

    private func downloadPlaylistText(url: String) async throws -> String {
        let candidates: [String]
        if url == AppConstants.defaultSourceURL || url == AppConstants.defaultSourceFallbackURL {
            candidates = [AppConstants.defaultSourceURL, AppConstants.defaultSourceFallbackURL]
        } else {
            candidates = [url]
        }

        var lastError: Error = URLError(.badURL)
        for candidate in candidates {
            guard let reqURL = URL(string: candidate) else { continue }
            var req = URLRequest(url: reqURL, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 18)
            req.setValue(AppConstants.defaultUserAgent, forHTTPHeaderField: "User-Agent")
            do {
                let (data, response) = try await URLSession.shared.data(for: req)
                if let http = response as? HTTPURLResponse, !(200...299).contains(http.statusCode) {
                    lastError = URLError(.badServerResponse)
                    continue
                }
                if let text = String(data: data, encoding: .utf8), !text.isEmpty {
                    return text
                }
                if let text = String(data: data, encoding: .isoLatin1), !text.isEmpty {
                    return text
                }
            } catch {
                lastError = error
            }
        }
        throw lastError
    }
}

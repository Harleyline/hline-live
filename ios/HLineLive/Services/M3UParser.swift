import Foundation

enum M3UParser {
    static func parse(_ content: String, sourceId: String) -> [Channel] {
        let normalized = content
            .replacingOccurrences(of: "\u{FEFF}", with: "")
            .replacingOccurrences(of: "\r\n", with: "\n")
            .replacingOccurrences(of: "\r", with: "\n")
        let lines = normalized.components(separatedBy: "\n")

        let isM3U = lines.contains { line in
            let t = line.trimmingCharacters(in: .whitespaces)
            return t.hasPrefix("#EXTM3U") || t.hasPrefix("#EXTINF")
        }
        let rawChannels = isM3U ? parseM3U(lines, sourceId: sourceId) : parseTXT(lines, sourceId: sourceId)
        return aggregateDuplicates(rawChannels)
    }

    private static func parseM3U(_ lines: [String], sourceId: String) -> [Channel] {
        var result: [Channel] = []
        var pendingName: String?
        var pendingLogo: String?
        var pendingGroup = ""
        var pendingTvgId: String?
        var pendingTvgName: String?
        var pendingUA: String?
        var pendingRef: String?
        var pendingOrigin: String?
        var pendingCookie: String?

        func resetPending() {
            pendingName = nil
            pendingLogo = nil
            pendingGroup = ""
            pendingTvgId = nil
            pendingTvgName = nil
            pendingUA = nil
            pendingRef = nil
            pendingOrigin = nil
            pendingCookie = nil
        }

        for raw in lines {
            let line = raw.trimmingCharacters(in: .whitespacesAndNewlines)
            if line.isEmpty { continue }

            if line.hasPrefix("#EXTINF:") {
                let attrs = extractAttributes(line)
                pendingLogo = nonEmpty(attrs["tvg-logo"])
                pendingGroup = attrs["group-title"] ?? ""
                pendingTvgId = nonEmpty(attrs["tvg-id"])
                pendingTvgName = nonEmpty(attrs["tvg-name"])
                pendingUA = nonEmpty(attrs["http-user-agent"]) ?? nonEmpty(attrs["user-agent"])
                pendingRef = nonEmpty(attrs["http-referrer"]) ?? nonEmpty(attrs["http-referer"]) ?? nonEmpty(attrs["referer"])
                pendingOrigin = nonEmpty(attrs["http-origin"]) ?? nonEmpty(attrs["origin"])
                pendingCookie = nonEmpty(attrs["http-cookie"]) ?? nonEmpty(attrs["cookie"])

                if let comma = line.lastIndex(of: ",") {
                    let after = line[line.index(after: comma)...].trimmingCharacters(in: .whitespaces)
                    pendingName = nonEmpty(after)
                }
                continue
            }

            if line.hasPrefix("#EXTVLCOPT:") {
                let opt = String(line.dropFirst("#EXTVLCOPT:".count))
                if opt.lowercased().hasPrefix("http-user-agent=") {
                    pendingUA = nonEmpty(String(opt.dropFirst("http-user-agent=".count)))
                } else if opt.lowercased().hasPrefix("http-referrer=") {
                    pendingRef = nonEmpty(String(opt.dropFirst("http-referrer=".count)))
                } else if opt.lowercased().hasPrefix("http-origin=") {
                    pendingOrigin = nonEmpty(String(opt.dropFirst("http-origin=".count)))
                }
                continue
            }

            if line.hasPrefix("#EXTGRP:") {
                pendingGroup = String(line.dropFirst("#EXTGRP:".count)).trimmingCharacters(in: .whitespaces)
                continue
            }

            if line.hasPrefix("#") { continue }

            let (cleanURL, pipeHeaders) = splitPipeHeaders(line)
            if !isPlayableURL(cleanURL) {
                resetPending()
                continue
            }

            let name = pendingName ?? pendingTvgName ?? fallbackName(for: cleanURL)
            let channel = Channel(
                name: name,
                url: cleanURL,
                logo: pendingLogo,
                group: pendingGroup,
                tvgId: pendingTvgId,
                tvgName: pendingTvgName,
                userAgent: pendingUA ?? pipeHeaders["user-agent"],
                referrer: pendingRef ?? pipeHeaders["referer"] ?? pipeHeaders["referrer"],
                origin: pendingOrigin ?? pipeHeaders["origin"],
                cookie: pendingCookie ?? pipeHeaders["cookie"],
                sourceId: sourceId,
                index: result.count,
                globalNumber: result.count + 1
            )
            result.append(channel)
            resetPending()
        }
        return result
    }

    private static func parseTXT(_ lines: [String], sourceId: String) -> [Channel] {
        var result: [Channel] = []
        var currentGroup = ""

        for raw in lines {
            let line = raw.trimmingCharacters(in: .whitespacesAndNewlines)
            if line.isEmpty || line.hasPrefix("#") { continue }

            if let comma = line.firstIndex(of: ",") {
                let lhs = String(line[..<comma]).trimmingCharacters(in: .whitespaces)
                let rhs = String(line[line.index(after: comma)...]).trimmingCharacters(in: .whitespaces)

                if rhs == "#genre#" {
                    currentGroup = lhs
                    continue
                }

                let rawURLs = rhs.components(separatedBy: "#").map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
                var parsedURLs: [String] = []
                var headers: [String: String] = [:]
                for entry in rawURLs {
                    let (u, h) = splitPipeHeaders(entry)
                    if isPlayableURL(u) {
                        parsedURLs.append(u)
                        if headers.isEmpty { headers = h }
                    }
                }
                guard let firstURL = parsedURLs.first, !lhs.isEmpty else { continue }
                let ch = Channel(
                    name: lhs,
                    url: firstURL,
                    logo: nil,
                    group: currentGroup,
                    tvgId: nil,
                    tvgName: nil,
                    userAgent: headers["user-agent"],
                    referrer: headers["referer"] ?? headers["referrer"],
                    origin: headers["origin"],
                    cookie: headers["cookie"],
                    sourceId: sourceId,
                    index: result.count,
                    globalNumber: result.count + 1,
                    backupUrls: Array(parsedURLs.dropFirst())
                )
                result.append(ch)
            }
        }
        return result
    }

    private static func aggregateDuplicates(_ channels: [Channel]) -> [Channel] {
        var order: [String] = []
        var map: [String: Channel] = [:]

        for ch in channels {
            let key = "\(ch.displayGroup.lowercased())::\(ch.name.lowercased())"
            if var existing = map[key] {
                let existingURLs = Set(existing.allUrls)
                for candidate in ch.allUrls where !existingURLs.contains(candidate) {
                    existing.backupUrls.append(candidate)
                }
                if existing.logo == nil { existing.logo = ch.logo }
                if existing.tvgId == nil { existing.tvgId = ch.tvgId }
                map[key] = existing
            } else {
                order.append(key)
                map[key] = ch
            }
        }

        var finalChannels: [Channel] = []
        for (idx, key) in order.enumerated() {
            guard var ch = map[key] else { continue }
            ch.index = idx
            ch.globalNumber = idx + 1
            finalChannels.append(ch)
        }
        return finalChannels
    }

    private static func extractAttributes(_ line: String) -> [String: String] {
        var attrs: [String: String] = [:]
        let pattern = #"([A-Za-z0-9_-]+)="([^"]*)""#
        guard let regex = try? NSRegularExpression(pattern: pattern) else { return attrs }
        let nsRange = NSRange(line.startIndex..<line.endIndex, in: line)
        let matches = regex.matches(in: line, range: nsRange)
        for match in matches {
            guard match.numberOfRanges >= 3,
                  let keyRange = Range(match.range(at: 1), in: line),
                  let valRange = Range(match.range(at: 2), in: line) else { continue }
            attrs[line[keyRange].lowercased()] = String(line[valRange])
        }
        return attrs
    }

    private static func splitPipeHeaders(_ raw: String) -> (String, [String: String]) {
        guard let pipeIdx = raw.firstIndex(of: "|") else {
            return (raw.trimmingCharacters(in: .whitespaces), [:])
        }
        let cleanURL = String(raw[..<pipeIdx]).trimmingCharacters(in: .whitespaces)
        let query = String(raw[raw.index(after: pipeIdx)...])
        var headers: [String: String] = [:]
        for pair in query.components(separatedBy: "&") {
            let parts = pair.split(separator: "=", maxSplits: 1).map(String.init)
            guard parts.count == 2 else { continue }
            let key = parts[0].trimmingCharacters(in: .whitespaces).lowercased()
            let rawVal = parts[1].trimmingCharacters(in: .whitespaces)
            let val = rawVal.removingPercentEncoding ?? rawVal
            if !key.isEmpty && !val.isEmpty {
                headers[key] = val
            }
        }
        return (cleanURL, headers)
    }

    private static func isPlayableURL(_ url: String) -> Bool {
        let lower = url.lowercased()
        return lower.hasPrefix("http://") || lower.hasPrefix("https://")
    }

    private static func nonEmpty(_ value: String?) -> String? {
        guard let t = value?.trimmingCharacters(in: .whitespacesAndNewlines), !t.isEmpty else {
            return nil
        }
        return t
    }

    private static func fallbackName(for url: String) -> String {
        if let host = URL(string: url)?.host { return host }
        return "频道"
    }
}

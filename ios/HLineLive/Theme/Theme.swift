import SwiftUI

enum AppColors {
    static let bg = Color(hex: 0x0F1722)
    static let railBg = Color(hex: 0x0C131D)
    static let listBg = Color(hex: 0x192536)
    static let deckBg = Color(hex: 0x213045)
    static let surface = Color(hex: 0x202E42)
    static let surfaceElevated = Color(hex: 0x293B54)
    static let surfaceHigh = Color(hex: 0x344966)

    static let accent = Color(hex: 0x38A8F5)
    static let accentBright = Color(hex: 0x64C4FF)
    static let focusBlue = Color(hex: 0x2374E1)

    static let textPrimary = Color(hex: 0xF3F7FC)
    static let textSecondary = Color(hex: 0xA4B6CD)
    static let textMuted = Color(hex: 0x7387A3)

    static let divider = Color.white.opacity(0.12)
    static let borderSubtle = Color.white.opacity(0.16)

    static let favorite = Color(hex: 0xFFD60A)
    static let liveRed = Color(hex: 0xFF453A)
    static let success = Color(hex: 0x30D158)
    static let danger = Color(hex: 0xE5484D)
}

extension Color {
    init(hex: UInt32, opacity: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: opacity)
    }
}

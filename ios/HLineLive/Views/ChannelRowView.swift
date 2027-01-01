import SwiftUI

struct ChannelRowView: View {
    let channel: Channel
    let isFavorite: Bool
    let isActive: Bool
    let onToggleFavorite: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            Text(String(format: "%02d", channel.number))
                .font(.system(size: 12, weight: .semibold, design: .monospaced))
                .foregroundColor(isActive ? .white.opacity(0.9) : AppColors.textMuted)
                .frame(width: 28, alignment: .trailing)

            logoView

            VStack(alignment: .leading, spacing: 3) {
                HStack(spacing: 6) {
                    Text(channel.name)
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(isActive ? .white : AppColors.textPrimary)
                        .lineLimit(1)

                    if isActive {
                        Circle()
                            .fill(AppColors.liveRed)
                            .frame(width: 6, height: 6)
                    }
                }

                HStack(spacing: 6) {
                    Text(channel.displayGroup)
                        .font(.system(size: 12))
                        .foregroundColor(isActive ? .white.opacity(0.8) : AppColors.textSecondary)
                        .lineLimit(1)

                    if channel.allUrls.count > 1 {
                        Text("\(channel.allUrls.count) 线路")
                            .font(.system(size: 10, weight: .medium))
                            .foregroundColor(AppColors.accentBright)
                            .padding(.horizontal, 5)
                            .padding(.vertical, 1)
                            .background(AppColors.accent.opacity(0.18))
                            .clipShape(RoundedRectangle(cornerRadius: 4))
                    }
                }
            }

            Spacer(minLength: 4)

            Button(action: onToggleFavorite) {
                Image(systemName: isFavorite ? "star.fill" : "star")
                    .font(.system(size: 15))
                    .foregroundColor(isFavorite ? AppColors.favorite : AppColors.textMuted)
                    .frame(width: 34, height: 34)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 10)
        .background(
            RoundedRectangle(cornerRadius: 10)
                .fill(isActive ? AppColors.focusBlue : AppColors.surface)
        )
        .overlay(
            RoundedRectangle(cornerRadius: 10)
                .strokeBorder(isActive ? Color.white.opacity(0.28) : AppColors.divider, lineWidth: 0.7)
        )
    }

    @ViewBuilder
    private var logoView: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 8)
                .fill(Color.white.opacity(0.92))
            if let logoStr = channel.logo, let url = URL(string: logoStr) {
                AsyncImage(url: url) { phase in
                    switch phase {
                    case .success(let image):
                        image
                            .resizable()
                            .scaledToFit()
                            .padding(4)
                    default:
                        fallbackBadge
                    }
                }
            } else {
                fallbackBadge
            }
        }
        .frame(width: 48, height: 32)
        .clipShape(RoundedRectangle(cornerRadius: 8))
    }

    private var fallbackBadge: some View {
        Text(String(channel.name.prefix(2)))
            .font(.system(size: 11, weight: .bold))
            .foregroundColor(AppColors.bg)
    }
}

import SwiftUI

struct PlayerSheetView: View {
    @EnvironmentObject private var vm: AppViewModel
    @Environment(\.dismiss) private var dismiss
    @StateObject private var controller = PlayerController()

    let initialChannel: Channel
    @State private var currentChannel: Channel

    init(initialChannel: Channel) {
        self.initialChannel = initialChannel
        _currentChannel = State(initialValue: initialChannel)
    }

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()

            VStack(spacing: 0) {
                topBar

                ZStack {
                    VideoSurfaceView(player: controller.player)
                        .frame(maxWidth: .infinity)
                        .aspectRatio(16 / 9, contentMode: .fit)
                        .background(Color.black)

                    if controller.isLoading {
                        ProgressView()
                            .scaleEffect(1.25)
                            .tint(AppColors.accentBright)
                            .padding(14)
                            .background(.ultraThinMaterial)
                            .clipShape(Circle())
                    }

                    if let err = controller.errorMessage {
                        VStack(spacing: 10) {
                            Image(systemName: "exclamationmark.triangle.fill")
                                .font(.system(size: 26))
                                .foregroundColor(AppColors.favorite)
                            Text(err)
                                .font(.system(size: 13))
                                .foregroundColor(.white)
                                .multilineTextAlignment(.center)
                                .padding(.horizontal, 20)
                            HStack(spacing: 12) {
                                if currentChannel.isYouTube, let u = URL(string: currentChannel.url) {
                                    Link("打开 YouTube", destination: u)
                                        .font(.system(size: 13, weight: .semibold))
                                        .padding(.horizontal, 14)
                                        .padding(.vertical, 7)
                                        .background(AppColors.liveRed)
                                        .foregroundColor(.white)
                                        .clipShape(Capsule())
                                } else {
                                    Button("重试") {
                                        controller.retry()
                                    }
                                    .font(.system(size: 13, weight: .semibold))
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 7)
                                    .background(AppColors.focusBlue)
                                    .foregroundColor(.white)
                                    .clipShape(Capsule())
                                }
                            }
                        }
                        .padding(18)
                        .background(Color.black.opacity(0.75))
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                    }
                }

                channelControls
                Spacer(minLength: 0)
            }
        }
        .onAppear {
            controller.play(currentChannel)
        }
        .onDisappear {
            controller.stop()
        }
    }

    private var topBar: some View {
        HStack(spacing: 12) {
            Button {
                controller.stop()
                dismiss()
            } label: {
                Image(systemName: "chevron.down")
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundColor(.white)
                    .frame(width: 36, height: 36)
                    .background(Color.white.opacity(0.12))
                    .clipShape(Circle())
            }

            VStack(alignment: .leading, spacing: 2) {
                Text(currentChannel.name)
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(.white)
                    .lineLimit(1)
                Text("\(currentChannel.displayGroup) · 线路 \(controller.currentLineIndex + 1)/\(currentChannel.allUrls.count)")
                    .font(.system(size: 11.5))
                    .foregroundColor(AppColors.textSecondary)
            }

            Spacer()

            AirPlayButton(tintColor: .white)
                .frame(width: 32, height: 32)

            Button {
                vm.toggleFavorite(currentChannel)
            } label: {
                let fav = vm.isFavorite(currentChannel)
                Image(systemName: fav ? "star.fill" : "star")
                    .font(.system(size: 16))
                    .foregroundColor(fav ? AppColors.favorite : .white)
                    .frame(width: 36, height: 36)
                    .background(Color.white.opacity(0.12))
                    .clipShape(Circle())
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 10)
        .background(AppColors.railBg)
    }

    private var channelControls: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(spacing: 10) {
                Button {
                    if let prev = vm.previousChannel(before: currentChannel) {
                        switchChannel(to: prev)
                    }
                } label: {
                    Label("上一台", systemImage: "backward.fill")
                        .font(.system(size: 13.5, weight: .semibold))
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                        .background(AppColors.surface)
                        .foregroundColor(AppColors.textPrimary)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                }

                Button {
                    controller.retry()
                } label: {
                    Label("重连", systemImage: "arrow.clockwise")
                        .font(.system(size: 13.5, weight: .semibold))
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                        .background(AppColors.surface)
                        .foregroundColor(AppColors.textPrimary)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                }

                Button {
                    if let next = vm.nextChannel(after: currentChannel) {
                        switchChannel(to: next)
                    }
                } label: {
                    Label("下一台", systemImage: "forward.fill")
                        .font(.system(size: 13.5, weight: .semibold))
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                        .background(AppColors.surface)
                        .foregroundColor(AppColors.textPrimary)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                }
            }

            if currentChannel.allUrls.count > 1 {
                VStack(alignment: .leading, spacing: 8) {
                    Text("切换线路")
                        .font(.system(size: 12.5, weight: .semibold))
                        .foregroundColor(AppColors.textSecondary)

                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(0..<currentChannel.allUrls.count, id: \.self) { idx in
                                let active = controller.currentLineIndex == idx
                                Button("线路 \(idx + 1)") {
                                    controller.switchLine(to: idx)
                                }
                                .font(.system(size: 12.5, weight: .semibold))
                                .foregroundColor(active ? .white : AppColors.textSecondary)
                                .padding(.horizontal, 14)
                                .padding(.vertical, 7)
                                .background(
                                    Capsule()
                                        .fill(active ? AppColors.focusBlue : AppColors.surface)
                                )
                            }
                        }
                    }
                }
            }
        }
        .padding(14)
        .background(AppColors.bg)
    }

    private func switchChannel(to ch: Channel) {
        currentChannel = ch
        vm.markPlayed(ch)
        controller.play(ch)
    }
}

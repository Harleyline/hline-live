import AVFoundation
import AVKit
import Combine
import Foundation
import SwiftUI

@MainActor
final class PlayerController: ObservableObject {
    let player = AVPlayer()

    @Published var currentChannel: Channel?
    @Published var currentLineIndex: Int = 0
    @Published var isLoading: Bool = false
    @Published var isPlaying: Bool = false
    @Published var errorMessage: String?

    private var itemStatusObserver: NSKeyValueObservation?
    private var timeControlObserver: NSKeyValueObservation?
    private var failedToEndObserver: NSObjectProtocol?

    init() {
        configureAudioSession()
        player.allowsExternalPlayback = true
        player.usesExternalPlaybackWhileExternalScreenIsActive = true
        player.preventsDisplaySleepDuringVideoPlayback = true

        timeControlObserver = player.observe(\.timeControlStatus, options: [.new]) { [weak self] avPlayer, _ in
            Task { @MainActor [weak self] in
                guard let self else { return }
                switch avPlayer.timeControlStatus {
                case .playing:
                    self.isPlaying = true
                    self.isLoading = false
                    self.errorMessage = nil
                case .waitingToPlayAtSpecifiedRate:
                    self.isLoading = true
                case .paused:
                    self.isPlaying = false
                @unknown default:
                    break
                }
            }
        }
    }

    deinit {
        itemStatusObserver?.invalidate()
        timeControlObserver?.invalidate()
        if let token = failedToEndObserver {
            NotificationCenter.default.removeObserver(token)
        }
    }

    private func configureAudioSession() {
        do {
            let session = AVAudioSession.sharedInstance()
            try session.setCategory(.playback, mode: .moviePlayback, options: [.allowAirPlay])
            try session.setActive(true)
        } catch {
            // Ignore audio session error in simulator
        }
    }

    func play(_ channel: Channel, lineIndex: Int = 0) {
        let urls = channel.allUrls
        guard !urls.isEmpty else {
            errorMessage = "没有可用的播放地址"
            return
        }
        let safeIndex = max(0, min(lineIndex, urls.count - 1))
        let rawURL = urls[safeIndex]

        currentChannel = channel
        currentLineIndex = safeIndex
        errorMessage = nil
        isLoading = true

        if channel.isYouTube {
            isLoading = false
            isPlaying = false
            errorMessage = "iOS 版暂不支持内嵌播放 YouTube 链接，可在播放页点击跳转打开"
            player.replaceCurrentItem(with: nil)
            return
        }

        guard let url = URL(string: rawURL) else {
            handleLineFailure(reason: "无效的流地址")
            return
        }

        var options: [String: Any] = [:]
        var headers: [String: String] = [:]
        if let ua = channel.userAgent, !ua.isEmpty {
            options["AVURLAssetHTTPUserAgentKey"] = ua
        } else {
            options["AVURLAssetHTTPUserAgentKey"] = AppConstants.defaultUserAgent
        }
        if let ref = channel.referrer, !ref.isEmpty {
            headers["Referer"] = ref
        }
        if let origin = channel.origin, !origin.isEmpty {
            headers["Origin"] = origin
        }
        if let cookie = channel.cookie, !cookie.isEmpty {
            headers["Cookie"] = cookie
        }
        if !headers.isEmpty {
            options["AVURLAssetHTTPHeaderFieldsKey"] = headers
        }

        let asset = AVURLAsset(url: url, options: options)
        let item = AVPlayerItem(asset: asset)
        item.preferredForwardBufferDuration = 3.0

        observeItem(item)
        player.replaceCurrentItem(with: item)
        player.play()
    }

    func switchLine(to index: Int) {
        guard let ch = currentChannel else { return }
        play(ch, lineIndex: index)
    }

    func retry() {
        guard let ch = currentChannel else { return }
        play(ch, lineIndex: currentLineIndex)
    }

    func togglePlayPause() {
        if player.timeControlStatus == .playing {
            player.pause()
        } else {
            player.play()
        }
    }

    func stop() {
        itemStatusObserver?.invalidate()
        itemStatusObserver = nil
        if let token = failedToEndObserver {
            NotificationCenter.default.removeObserver(token)
            failedToEndObserver = nil
        }
        player.pause()
        player.replaceCurrentItem(with: nil)
        isLoading = false
        isPlaying = false
    }

    private func observeItem(_ item: AVPlayerItem) {
        itemStatusObserver?.invalidate()
        if let token = failedToEndObserver {
            NotificationCenter.default.removeObserver(token)
            failedToEndObserver = nil
        }

        itemStatusObserver = item.observe(\.status, options: [.new]) { [weak self] observed, _ in
            Task { @MainActor [weak self] in
                guard let self else { return }
                switch observed.status {
                case .readyToPlay:
                    self.isLoading = false
                    self.errorMessage = nil
                    self.player.play()
                case .failed:
                    let msg = observed.error?.localizedDescription ?? "加载失败"
                    self.handleLineFailure(reason: msg)
                case .unknown:
                    break
                @unknown default:
                    break
                }
            }
        }

        failedToEndObserver = NotificationCenter.default.addObserver(
            forName: .AVPlayerItemFailedToPlayToEndTime,
            object: item,
            queue: .main
        ) { [weak self] note in
            let err = (note.userInfo?[AVPlayerItemFailedToPlayToEndTimeErrorKey] as? NSError)?.localizedDescription ?? "播放中断"
            Task { @MainActor [weak self] in
                self?.handleLineFailure(reason: err)
            }
        }
    }

    private func handleLineFailure(reason: String) {
        guard let ch = currentChannel else {
            isLoading = false
            isPlaying = false
            errorMessage = reason
            return
        }
        let nextIndex = currentLineIndex + 1
        if nextIndex < ch.allUrls.count {
            play(ch, lineIndex: nextIndex)
        } else {
            isLoading = false
            isPlaying = false
            errorMessage = "当前线路无法播放（已自动尝试全部 \(ch.allUrls.count) 条线路）"
        }
    }
}

struct VideoSurfaceView: UIViewControllerRepresentable {
    let player: AVPlayer

    func makeUIViewController(context: Context) -> AVPlayerViewController {
        let vc = AVPlayerViewController()
        vc.player = player
        vc.showsPlaybackControls = true
        vc.allowsPictureInPicturePlayback = true
        vc.canStartPictureInPictureAutomaticallyFromInline = true
        vc.videoGravity = .resizeAspect
        vc.view.backgroundColor = .black
        return vc
    }

    func updateUIViewController(_ uiViewController: AVPlayerViewController, context: Context) {
        if uiViewController.player !== player {
            uiViewController.player = player
        }
    }
}

struct AirPlayButton: UIViewRepresentable {
    var tintColor: UIColor = .white

    func makeUIView(context: Context) -> AVRoutePickerView {
        let picker = AVRoutePickerView()
        picker.tintColor = tintColor
        picker.activeTintColor = UIColor(red: 0.22, green: 0.66, blue: 0.96, alpha: 1.0)
        picker.prioritizesVideoDevices = true
        return picker
    }

    func updateUIView(_ uiView: AVRoutePickerView, context: Context) {
        uiView.tintColor = tintColor
    }
}

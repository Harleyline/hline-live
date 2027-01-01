# HLine Live for iOS (SwiftUI + AVPlayer)

原生 iOS / iPadOS 版 **HLine Live** IPTV 播放器，与 Android TV 版共享深海蓝灰视觉体系与官方默认直播源。

## 已实现功能

- **开箱即看**：首次启动自动接入官方直播源（`playlist-filtered.m3u8`，Fastly CDN 优先 + GitHub 兜底）
- **M3U / M3U8 / TXT 解析**：支持 `#EXTINF` 属性、`|User-Agent=...&Referer=...` 管道符 Header、同频道多线路聚合
- **原生播放器（AVPlayer）**：自动断流切源、手动切线、上下换台、**AirPlay 投屏**、**画中画（PiP）**、后台音频
- **频道管理**：全部 / 收藏 / 最近观看、分组横向筛选、关键词搜索、下拉刷新
- **订阅源管理**：添加 / 删除自定义 M3U 或 TXT 订阅地址，一键刷新

## 云端编译（无需本地 Xcode）

本项目通过 `.github/workflows/build-ios.yml` 在 GitHub Actions（`macos-latest`）上自动生成 Xcode 工程并打包未签名 `.ipa`：

1. 打开仓库 **Actions** 页面 → 选择最新的 **Build iOS (Cloud)** 运行记录
2. 在 **Artifacts** 区域下载 `HLineLive-iOS-unsigned-ipa`
3. 解压得到 `HLineLive-iOS-unsigned.ipa`，使用 **AltStore / SideStore / Sideloadly / TrollStore / 爱思助手** 自签或侧载安装到 iPhone / iPad

## 本地开发（有 Xcode 时）

```bash
cd ios
brew install xcodegen
xcodegen generate
open HLineLive.xcodeproj
```

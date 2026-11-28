# HLINE LIVE

![HLINE LIVE](docs/hline-live-logo.png)

TiviMate 风格的安卓电视（Android TV）IPTV 播放器：干净、无广告，遥控器友好。

**HLINE LIVE — a clean, TiviMate-style IPTV player for Android TV with M3U playlists, YouTube live channels and QR-code based setup.**

## 功能

- **M3U / M3U8 播放列表**：支持多个播放列表源，可在线更新
- **YouTube 直播频道**：播放列表里的 YouTube 链接自动内嵌提取直播流播放（NewPipeExtractor），失败时可一键跳转 YouTube 应用
- **扫码添加**：电视上显示二维码，手机扫码后在网页里粘贴播放列表 / EPG 地址，一键推送到电视（同一 Wi-Fi）
- **TiviMate 式界面**：左侧分组 · 中间频道列表 · 右侧节目预览
- **EPG 节目单**：XMLTV 格式（支持 .gz 压缩），正在播出 / 接下来 + 进度条
- **遥控器操作**：上下键换台、数字键直接选台、OK 呼出信息栏和快速频道列表
- **收藏 / 最近观看 / 频道搜索**
- **启动自动恢复上次频道**
- 简体中文 / 繁体中文 / 英文

## 遥控器按键

| 按键 | 功能 |
|---|---|
| 上 / 下 | 换台（播放中） |
| 0–9 | 数字选台 |
| OK / 中间键 | 显示 / 隐藏信息栏与频道列表 |
| 返回 | 退出播放 |

## 构建

```bash
export JAVA_HOME=<jdk-17>
./gradlew assembleRelease
```

- 最低支持 Android 5.0（minSdk 21）
- Release APK 可用 `apksigner` 自行签名

## 安装到电视

```bash
adb connect <TV-IP>:5555
adb install -r hline-live-1.0.4.apk
```

## 技术栈

Kotlin + Jetpack Compose · Media3/ExoPlayer（HLS/DASH）· NewPipeExtractor · NanoHTTPD · ZXing

## License

MIT

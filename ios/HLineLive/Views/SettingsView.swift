import SwiftUI

struct SettingsView: View {
    @EnvironmentObject private var vm: AppViewModel
    @Environment(\.dismiss) private var dismiss

    @State private var newName = ""
    @State private var newURL = ""
    @State private var showAddAlert = false
    @State private var feedbackText: String?

    var body: some View {
        NavigationStack {
            List {
                Section("播放列表源") {
                    if vm.sources.isEmpty {
                        Text("尚未添加播放列表")
                            .foregroundColor(AppColors.textSecondary)
                    } else {
                        ForEach(vm.sources) { source in
                            VStack(alignment: .leading, spacing: 4) {
                                Text(source.name)
                                    .font(.system(size: 15, weight: .semibold))
                                    .foregroundColor(AppColors.textPrimary)
                                Text(source.url)
                                    .font(.system(size: 12))
                                    .foregroundColor(AppColors.textMuted)
                                    .lineLimit(1)
                            }
                            .padding(.vertical, 2)
                        }
                        .onDelete { indices in
                            for index in indices {
                                vm.deleteSource(vm.sources[index])
                            }
                        }
                    }

                    Button {
                        Task { await vm.refreshAllSources() }
                    } label: {
                        Label("刷新全部订阅", systemImage: "arrow.clockwise")
                    }
                    .disabled(vm.isLoadingSources)

                    Button {
                        Task { await vm.seedDefaultSource() }
                    } label: {
                        Label("恢复官方默认源", systemImage: "antenna.radiowaves.left.and.right")
                    }
                    .disabled(vm.isLoadingSources)
                }

                Section("添加 M3U / TXT 订阅") {
                    TextField("源名称（可选）", text: $newName)
                    TextField("https://example.com/playlist.m3u", text: $newURL)
                        .keyboardType(.URL)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()

                    Button {
                        Task {
                            let ok = await vm.addSource(name: newName, url: newURL)
                            if ok {
                                newName = ""
                                newURL = ""
                                feedbackText = vm.statusMessage ?? "添加成功"
                            } else {
                                feedbackText = vm.errorMessage ?? "添加失败"
                            }
                            showAddAlert = true
                        }
                    } label: {
                        Label("添加并解析", systemImage: "plus.circle.fill")
                    }
                    .disabled(newURL.trimmingCharacters(in: .whitespaces).isEmpty || vm.isLoadingSources)
                }

                Section("关于 HLine Live") {
                    LabeledContent("版本", value: "1.0.0 (iOS)")
                    LabeledContent("频道总数", value: "\(vm.channels.count)")
                    Link("官方网站 hlinetv.com", destination: URL(string: "https://hlinetv.com")!)
                    Link("GitHub 仓库", destination: URL(string: "https://github.com/Harleyline/hline-live")!)
                    Link("请作者喝杯咖啡（Ko-fi）", destination: URL(string: "https://ko-fi.com/hlinetv")!)
                }
            }
            .scrollContentBackground(.hidden)
            .background(AppColors.bg)
            .navigationTitle("设置")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("完成") { dismiss() }
                }
            }
            .alert("提示", isPresented: $showAddAlert) {
                Button("确定", role: .cancel) {}
            } message: {
                Text(feedbackText ?? "")
            }
        }
    }
}

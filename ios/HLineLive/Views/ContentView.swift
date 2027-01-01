import SwiftUI

struct ContentView: View {
    @EnvironmentObject private var vm: AppViewModel
    @State private var showSettings = false

    var body: some View {
        NavigationStack {
            ZStack {
                AppColors.bg.ignoresSafeArea()

                VStack(spacing: 0) {
                    tabSelectorBar
                    if vm.selectedTab == .all && vm.groups.count > 1 {
                        groupStrip
                    }
                    channelListArea
                }
            }
            .navigationTitle("HLine Live")
            .navigationBarTitleDisplayMode(.inline)
            .toolbarBackground(AppColors.railBg, for: .navigationBar)
            .toolbarBackground(.visible, for: .navigationBar)
            .searchable(text: $vm.searchQuery, placement: .navigationBarDrawer(displayMode: .automatic), prompt: "搜索频道或分组")
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    HStack(spacing: 6) {
                        Circle()
                            .fill(AppColors.liveRed)
                            .frame(width: 7, height: 7)
                        Text("\(vm.channels.count)")
                            .font(.system(size: 12, weight: .semibold, design: .monospaced))
                            .foregroundColor(AppColors.textSecondary)
                    }
                }
                ToolbarItemGroup(placement: .topBarTrailing) {
                    Button {
                        Task { await vm.refreshAllSources() }
                    } label: {
                        if vm.isLoadingSources {
                            ProgressView()
                                .tint(AppColors.accentBright)
                        } else {
                            Image(systemName: "arrow.clockwise")
                                .foregroundColor(AppColors.textPrimary)
                        }
                    }
                    .disabled(vm.isLoadingSources)

                    Button {
                        showSettings = true
                    } label: {
                        Image(systemName: "gearshape")
                            .foregroundColor(AppColors.textPrimary)
                    }
                }
            }
            .sheet(isPresented: $showSettings) {
                SettingsView()
                    .environmentObject(vm)
                    .preferredColorScheme(.dark)
            }
            .fullScreenCover(item: $vm.activePlayerChannel) { channel in
                PlayerSheetView(initialChannel: channel)
                    .environmentObject(vm)
                    .preferredColorScheme(.dark)
            }
        }
    }

    private var tabSelectorBar: some View {
        HStack(spacing: 8) {
            ForEach(SidebarTab.allCases) { tab in
                let selected = vm.selectedTab == tab
                Button {
                    withAnimation(.easeOut(duration: 0.18)) {
                        vm.selectedTab = tab
                    }
                } label: {
                    HStack(spacing: 5) {
                        Image(systemName: iconName(for: tab))
                            .font(.system(size: 12, weight: .semibold))
                        Text(tab.rawValue)
                            .font(.system(size: 13, weight: .semibold))
                    }
                    .foregroundColor(selected ? .white : AppColors.textSecondary)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 8)
                    .background(
                        RoundedRectangle(cornerRadius: 8)
                            .fill(selected ? AppColors.focusBlue : AppColors.surface)
                    )
                }
                .buttonStyle(.plain)
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 10)
        .background(AppColors.railBg)
    }

    private var groupStrip: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(vm.groups, id: \.self) { group in
                    let selected = vm.selectedGroup == group
                    Button {
                        withAnimation(.easeOut(duration: 0.16)) {
                            vm.selectedGroup = group
                        }
                    } label: {
                        HStack(spacing: 4) {
                            Text(group)
                                .font(.system(size: 12.5, weight: selected ? .semibold : .medium))
                            Text("\(vm.channelCount(in: group))")
                                .font(.system(size: 11, design: .monospaced))
                                .opacity(selected ? 0.9 : 0.65)
                        }
                        .foregroundColor(selected ? AppColors.bg : AppColors.textSecondary)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 6)
                        .background(
                            Capsule()
                                .fill(selected ? AppColors.accentBright : AppColors.listBg)
                        )
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 8)
        }
        .background(AppColors.bg)
    }

    @ViewBuilder
    private var channelListArea: some View {
        if vm.isLoadingSources && vm.channels.isEmpty {
            VStack(spacing: 14) {
                Spacer()
                ProgressView()
                    .scaleEffect(1.2)
                    .tint(AppColors.accentBright)
                Text(vm.statusMessage ?? "正在加载直播源…")
                    .font(.system(size: 14))
                    .foregroundColor(AppColors.textSecondary)
                Spacer()
            }
        } else if vm.filteredChannels.isEmpty {
            VStack(spacing: 12) {
                Spacer()
                Image(systemName: emptyIcon)
                    .font(.system(size: 38))
                    .foregroundColor(AppColors.textMuted)
                Text(emptyTitle)
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(AppColors.textPrimary)
                if let err = vm.errorMessage {
                    Text(err)
                        .font(.system(size: 13))
                        .foregroundColor(AppColors.textSecondary)
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 32)
                }
                if vm.channels.isEmpty {
                    HStack(spacing: 12) {
                        Button("加载官方源") {
                            Task { await vm.seedDefaultSource() }
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(AppColors.focusBlue)

                        Button("管理源") {
                            showSettings = true
                        }
                        .buttonStyle(.bordered)
                        .tint(AppColors.textSecondary)
                    }
                    .padding(.top, 6)
                }
                Spacer()
            }
        } else {
            ScrollView {
                LazyVStack(spacing: 8) {
                    ForEach(vm.filteredChannels) { channel in
                        ChannelRowView(
                            channel: channel,
                            isFavorite: vm.isFavorite(channel),
                            isActive: vm.activePlayerChannel?.id == channel.id,
                            onToggleFavorite: { vm.toggleFavorite(channel) }
                        )
                        .contentShape(Rectangle())
                        .onTapGesture {
                            vm.markPlayed(channel)
                            vm.activePlayerChannel = channel
                        }
                    }
                }
                .padding(.horizontal, 14)
                .padding(.top, 6)
                .padding(.bottom, 24)
            }
            .refreshable {
                await vm.refreshAllSources()
            }
        }
    }

    private func iconName(for tab: SidebarTab) -> String {
        switch tab {
        case .all: return "tv"
        case .favorites: return "star.fill"
        case .recents: return "clock.fill"
        }
    }

    private var emptyIcon: String {
        switch vm.selectedTab {
        case .all: return "tv.slash"
        case .favorites: return "star"
        case .recents: return "clock"
        }
    }

    private var emptyTitle: String {
        if !vm.searchQuery.isEmpty { return "未找到匹配频道" }
        switch vm.selectedTab {
        case .all: return "暂无频道"
        case .favorites: return "还没有收藏频道"
        case .recents: return "还没有观看记录"
        }
    }
}

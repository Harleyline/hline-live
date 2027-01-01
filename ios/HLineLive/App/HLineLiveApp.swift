import SwiftUI

@main
struct HLineLiveApp: App {
    @StateObject private var vm = AppViewModel()

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environmentObject(vm)
                .preferredColorScheme(.dark)
                .tint(AppColors.accent)
        }
    }
}

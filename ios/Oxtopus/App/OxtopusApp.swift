import SwiftUI
import OxtopusCore

@main
struct OxtopusApp: App {
    @UIApplicationDelegateAdaptor(OxtopusAppDelegate.self) private var appDelegate
    @State private var viewModel: OxtopusViewModel = {
        #if DEBUG
        if let demo = ScreenshotDemoConfig.fromProcessArguments() {
            return OxtopusViewModel(
                store: OxtopusLocalStore(initialSnapshot: demo.makeSnapshot()),
                backend: NoopCloudBackendClient()
            )
        }
        #endif
        return OxtopusViewModel()
    }()
    @State private var incomingInviteURI: String?
    @State private var incomingTripShareToken: String?

    var body: some Scene {
        WindowGroup {
            OxtopusRootView(
                viewModel: viewModel,
                incomingInviteURI: $incomingInviteURI,
                incomingTripShareToken: $incomingTripShareToken
            )
            .onOpenURL { url in
                incomingInviteURI = url.absoluteString
            }
            .onReceive(NotificationCenter.default.publisher(for: .oxtopusDidOpenTripNotification)) { notification in
                if let token = notification.userInfo?["shareToken"] as? String {
                    incomingTripShareToken = token
                }
            }
            .onReceive(NotificationCenter.default.publisher(for: .oxtopusDidReceiveFcmToken)) { notification in
                if let token = notification.userInfo?["token"] as? String {
                    viewModel.registerFcmToken(token)
                }
            }
            .task {
                if let token = appDelegate.latestFcmToken {
                    viewModel.registerFcmToken(token)
                }
            }
        }
    }
}

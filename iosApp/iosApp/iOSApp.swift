import SwiftUI
import UIKit
import Shared

@main
struct iOSApp: App {
    init() {
        // Provide the native glass background for Compose's GlassContainer.
        // Swift can availability-guard iOS 26's Liquid Glass (UIGlassEffect); Kotlin/Native cannot.
        GlassBridge.shared.factory = { () -> UIView in
            if #available(iOS 26.0, *) {
                return UIVisualEffectView(effect: UIGlassEffect())
            } else {
                return UIVisualEffectView(effect: UIBlurEffect(style: .systemThinMaterial))
            }
        }
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}

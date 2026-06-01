import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

extension Color {
    static let claudeBackground = Color(UIColor { tc in
        tc.userInterfaceStyle == .dark
            ? UIColor(red: 0.102, green: 0.090, blue: 0.078, alpha: 1)  // #1A1714
            : UIColor(red: 0.980, green: 0.976, blue: 0.969, alpha: 1)  // #FAF9F7
    })
    static let claudeInk = Color(UIColor { tc in
        tc.userInterfaceStyle == .dark
            ? UIColor(red: 0.941, green: 0.929, blue: 0.910, alpha: 1)  // #F0EDE8
            : UIColor(red: 0.102, green: 0.094, blue: 0.082, alpha: 1)  // #1A1815
    })
    static let claudeSubtle = Color(UIColor { tc in
        tc.userInterfaceStyle == .dark
            ? UIColor(red: 0.620, green: 0.584, blue: 0.565, alpha: 1)  // #9E9590
            : UIColor(red: 0.471, green: 0.439, blue: 0.408, alpha: 1)  // #787068
    })
    static let claudeSand = Color(UIColor { tc in
        tc.userInterfaceStyle == .dark
            ? UIColor(red: 0.145, green: 0.133, blue: 0.125, alpha: 1)  // #252220
            : UIColor(red: 0.929, green: 0.914, blue: 0.890, alpha: 1)  // #EDE9E3
    })
    static let claudeCrail = Color(UIColor { tc in
        tc.userInterfaceStyle == .dark
            ? UIColor(red: 0.831, green: 0.443, blue: 0.290, alpha: 1)  // #D4714A
            : UIColor(red: 0.757, green: 0.373, blue: 0.235, alpha: 1)  // #C15F3C
    })
}

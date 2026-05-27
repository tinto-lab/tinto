import SwiftUI

enum AppTab: Hashable {
    case explore, scan, qrCode, profile
}

enum ExploreDestination: Hashable {
    case cafe(Cafe)
    case cafeAfterCheckIn(Cafe)
}

@Observable
class AppNavigationState {
    var selectedTab: AppTab = .explore
    var explorePath: [ExploreDestination] = []
}

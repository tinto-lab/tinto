import SwiftUI

enum AppTab: Hashable {
    case explore, scan, qrCode, cafeManagement, settings, profile
}

enum CafeManagementDestination: Hashable {
    case cafeOwnerDetail(Cafe)
    case createCafe
    case cafeDetailOwner(Cafe)
}

enum ExploreDestination: Hashable {
    case cafe(Cafe)
    case cafeAfterCheckIn(Cafe)
    case reviews(Cafe)
    case loyaltyCard(Cafe)
    case writeReview(Cafe)
}

@Observable
class AppNavigationState {
    var selectedTab: AppTab = .explore
    var explorePath: [ExploreDestination] = []
    var cafeManagementPath: [CafeManagementDestination] = []
}

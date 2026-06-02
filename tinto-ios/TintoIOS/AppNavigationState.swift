import SwiftUI

enum AppTab: Hashable {
    case explore, scan, qrCode, vendorManagement, profile
}

enum VendorManagementDestination: Hashable {
    case vendorDetail(Vendor)
    case createVendor
    case cafePreview(Vendor)
    case editVendor(Vendor)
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
    var vendorManagementPath: [VendorManagementDestination] = []
}

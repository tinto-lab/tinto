import Foundation

// Keeps one LoyaltyCardViewModel and one ReviewViewModel alive per cafe ID so
// navigating back to a previously-visited cafe reuses its existing VM instead of
// creating a fresh instance and re-fetching.
class CafeVMStore {
    private var loyaltyVMs: [UUID: LoyaltyCardViewModel] = [:]
    private var reviewVMs: [UUID: ReviewViewModel] = [:]

    func loyaltyVM(for id: UUID) -> LoyaltyCardViewModel {
        if loyaltyVMs[id] == nil { loyaltyVMs[id] = LoyaltyCardViewModel() }
        return loyaltyVMs[id]!
    }

    func reviewVM(for id: UUID) -> ReviewViewModel {
        if reviewVMs[id] == nil { reviewVMs[id] = ReviewViewModel() }
        return reviewVMs[id]!
    }
}

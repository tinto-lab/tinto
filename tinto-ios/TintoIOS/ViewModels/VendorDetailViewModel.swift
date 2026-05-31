import Observation
import Foundation

@Observable
@MainActor
class VendorDetailViewModel {
    let vendor: Vendor

    var program: LoyaltyProgram?
    var stats: ProgramStats?
    var isLoading = false
    var isSaving = false
    var error: String?

    init(vendor: Vendor) {
        self.vendor = vendor
    }

    func load() async {
        isLoading = true
        error = nil
        defer { isLoading = false }
        await withTaskGroup(of: Void.self) { group in
            group.addTask { await self.fetchProgram() }
            group.addTask { await self.fetchStats() }
        }
    }

    func createOrUpdateProgram(goalCount: Int) async {
        guard let url = URL(string: "\(Config.baseURL)/loyalty/programs") else { return }
        struct Body: Encodable { let vendorId: String; let goalCount: Int }
        guard let json = try? JSONEncoder().encode(Body(vendorId: vendor.id.uuidString, goalCount: goalCount)) else { return }
        isSaving = true
        error = nil
        defer { isSaving = false }
        do {
            let data = try await APIClient.shared.post(url, json: json)
            program = try JSONDecoder.api.decode(LoyaltyProgram.self, from: data)
            await fetchStats()
        } catch {
            self.error = error.localizedDescription
        }
    }

    func setActive(_ isActive: Bool) async {
        guard let program, let url = URL(string: "\(Config.baseURL)/loyalty/programs/\(program.id)") else { return }
        struct Body: Encodable { let active: Bool }
        guard let json = try? JSONEncoder().encode(Body(active: isActive)) else { return }
        isSaving = true
        error = nil
        defer { isSaving = false }
        do {
            let data = try await APIClient.shared.patch(url, json: json)
            self.program = try JSONDecoder.api.decode(LoyaltyProgram.self, from: data)
        } catch {
            self.error = error.localizedDescription
        }
    }

    private func fetchProgram() async {
        guard let url = URL(string: "\(Config.baseURL)/loyalty/programs/\(vendor.id)") else { return }
        do {
            let data = try await APIClient.shared.get(url)
            program = try JSONDecoder.api.decode(LoyaltyProgram.self, from: data)
        } catch let error as APIClient.APIError where error.statusCode == 404 {
            program = nil
        } catch {
            self.error = error.localizedDescription
        }
    }

    private func fetchStats() async {
        guard let url = URL(string: "\(Config.baseURL)/loyalty/programs/\(vendor.id)/stats") else { return }
        do {
            let data = try await APIClient.shared.get(url)
            stats = try JSONDecoder.api.decode(ProgramStats.self, from: data)
        } catch {
            self.error = error.localizedDescription
        }
    }
}

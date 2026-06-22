import Observation
import Foundation

@Observable
@MainActor
class CafeOwnerViewModel {
    var cafe: Cafe

    var programs: [LoyaltyProgram] = []
    var statsMap: [UUID: ProgramStats] = [:]
    var isLoading = false
    var isSaving = false
    var error: String?

    var currentProgram: LoyaltyProgram? { programs.first }

    private let apiClient: APIClientProtocol

    init(cafe: Cafe, apiClient: APIClientProtocol = APIClient.shared) {
        self.cafe = cafe
        self.apiClient = apiClient
    }

    func reloadCafe() async {
        guard let url = URL(string: "\(Config.baseURL)/vendors/\(cafe.id)") else { return }
        do {
            let data = try await apiClient.get(url)
            cafe = try JSONDecoder().decode(Cafe.self, from: data)
        } catch {
            // non-fatal — stale cafe info is acceptable
        }
    }

    func load() async {
        isLoading = true
        error = nil
        defer { isLoading = false }
        await fetchPrograms()
        await fetchAllStats()
    }

    func createProgram(goalCount: Int) async {
        guard let url = URL(string: "\(Config.baseURL)/loyalty/programs") else { return }
        struct Body: Encodable {
            let cafeId: String
            let goalCount: Int
            enum CodingKeys: String, CodingKey {
                case cafeId = "vendorId"
                case goalCount
            }
        }
        guard let json = try? JSONEncoder().encode(Body(cafeId: cafe.id.uuidString, goalCount: goalCount)) else { return }
        isSaving = true
        error = nil
        defer { isSaving = false }
        do {
            _ = try await apiClient.post(url, json: json)
            await fetchPrograms()
            await fetchAllStats()
        } catch {
            self.error = error.localizedDescription
        }
    }

    func setActive(_ isActive: Bool, program: LoyaltyProgram) async {
        guard let url = URL(string: "\(Config.baseURL)/loyalty/programs/\(program.id)") else { return }
        struct Body: Encodable { let active: Bool }
        guard let json = try? JSONEncoder().encode(Body(active: isActive)) else { return }
        isSaving = true
        error = nil
        defer { isSaving = false }
        do {
            let data = try await apiClient.patch(url, json: json)
            let updated = try JSONDecoder.api.decode(LoyaltyProgram.self, from: data)
            if let idx = programs.firstIndex(where: { $0.id == program.id }) {
                programs[idx] = updated
            }
        } catch {
            self.error = error.localizedDescription
        }
    }

    private func fetchPrograms() async {
        guard let url = URL(string: "\(Config.baseURL)/loyalty/programs/\(cafe.id)/all") else { return }
        do {
            let data = try await apiClient.get(url)
            programs = try JSONDecoder.api.decode([LoyaltyProgram].self, from: data)
        } catch {
            self.error = error.localizedDescription
        }
    }

    private func fetchAllStats() async {
        await withTaskGroup(of: Void.self) { group in
            for program in programs {
                group.addTask { await self.fetchStats(for: program) }
            }
        }
    }

    private func fetchStats(for program: LoyaltyProgram) async {
        guard let url = URL(string: "\(Config.baseURL)/loyalty/programs/\(program.id)/stats") else { return }
        do {
            let data = try await apiClient.get(url)
            let stats = try JSONDecoder.api.decode(ProgramStats.self, from: data)
            statsMap[program.id] = stats
        } catch {
            // non-fatal: row shows no stats if this fails
        }
    }
}

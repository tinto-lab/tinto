import SwiftUI
import Observation

@Observable
@MainActor
class ExploreViewModel {
    private let apiClient: APIClientProtocol

    init(apiClient: APIClientProtocol = APIClient.shared) {
        self.apiClient = apiClient
    }

    var cafes: [Cafe] = []
    var isLoadingCafes = false
    var cafesError: String?
    var searchText = "" {
        didSet {
            searchTask?.cancel()
            searchTask = Task {
                try? await Task.sleep(for: .milliseconds(300))
                if !Task.isCancelled { await searchCafes() }
            }
        }
    }

    private var searchTask: Task<Void, Never>?

    func loadCafes() async {
        isLoadingCafes = true
        cafesError = nil
        defer { isLoadingCafes = false }
        guard let url = URL(string: "\(Config.baseURL)/vendors") else { return }
        do {
            let data = try await apiClient.get(url)
            cafes = try JSONDecoder().decode([Cafe].self, from: data)
        } catch {
            cafesError = error.localizedDescription
        }
    }

    func searchCafes() async {
        if searchText.trimmingCharacters(in: .whitespaces).isEmpty {
            await loadCafes()
            return
        }
        isLoadingCafes = true
        cafesError = nil
        defer { isLoadingCafes = false }
        var components = URLComponents(string: "\(Config.baseURL)/vendors")
        components?.queryItems = [URLQueryItem(name: "name", value: searchText)]
        guard let url = components?.url else { return }
        do {
            let data = try await apiClient.get(url)
            cafes = try JSONDecoder().decode([Cafe].self, from: data)
        } catch {
            cafesError = error.localizedDescription
        }
    }
}

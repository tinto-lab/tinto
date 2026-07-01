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
            // Skip no-op writes (e.g. SwiftUI re-setting the same value);
            // otherwise every render could schedule a redundant search.
            guard searchText != oldValue else { return }
            searchTask?.cancel()
            searchTask = Task {
                try? await Task.sleep(for: .milliseconds(300))
                if !Task.isCancelled { await searchCafes() }
            }
        }
    }

    private var searchTask: Task<Void, Never>?

    func loadCafes(showLoadingIndicator: Bool = true) async {
        if showLoadingIndicator { isLoadingCafes = true }
        cafesError = nil
        defer { if showLoadingIndicator { isLoadingCafes = false } }
        guard let url = URL(string: "\(Config.baseURL)/vendors") else { return }
        do {
            let data = try await apiClient.get(url)
            cafes = try JSONDecoder().decode([Cafe].self, from: data)
        } catch {
            // Superseded by a newer search — keep current results.
            if Task.isCancelled { return }
            cafesError = error.localizedDescription
        }
    }

    func searchCafes() async {
        if searchText.trimmingCharacters(in: .whitespaces).isEmpty {
            // Keep previous results on screen while reloading — flipping the
            // loading state mid-typing swaps the whole list out and back,
            // which makes the search field feel janky.
            await loadCafes(showLoadingIndicator: false)
            return
        }
        cafesError = nil
        var components = URLComponents(string: "\(Config.baseURL)/vendors")
        components?.queryItems = [URLQueryItem(name: "name", value: searchText)]
        guard let url = components?.url else { return }
        do {
            let data = try await apiClient.get(url)
            cafes = try JSONDecoder().decode([Cafe].self, from: data)
        } catch {
            // Superseded by a newer search — keep current results.
            if Task.isCancelled { return }
            cafesError = error.localizedDescription
        }
    }
}

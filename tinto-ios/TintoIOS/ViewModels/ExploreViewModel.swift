import SwiftUI
import Observation
//
//  ExploreViewModel.swift
//  TintoIOS
//
//  Created by Wei Wang on 01.03.26.
//

@Observable
@MainActor
class ExploreViewModel {
    var cafes: [Cafe] = []
    var isLoadingCafes = false
    var cafesError: String?
    var searchText = "" {
        didSet {
            searchTask?.cancel()
            searchTask = Task {
                try? await Task.sleep(for: .milliseconds(300))
                if !Task.isCancelled {
                    await searchCafes()
                }
            }
        }
    }
    
    private var searchTask: Task<Void, Never>?
    

    func loadCafes() async {
        isLoadingCafes = true
        cafesError = nil
        
        defer {
            isLoadingCafes = false
        }
        
        guard let url = URL(string: "\(Config.baseURL)/vendors/cafes") else {
            cafesError = "Invalid URL"
            return
        }
        
        do {
            var request = URLRequest(url: url)
            if let token = AuthTokenStore.shared.token {
                request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
            }
            let (data, _) = try await URLSession.shared.data(for: request)
            let decoded = try JSONDecoder().decode([Cafe].self, from: data)
            cafes = decoded
        } catch {
            cafesError = error.localizedDescription
        }
    }

    func searchCafes() async {
        // If search is empty, load all cafes
        if searchText.trimmingCharacters(in: .whitespaces).isEmpty {
            await loadCafes()
            return
        }
        
        isLoadingCafes = true
        cafesError = nil
        
        defer {
            isLoadingCafes = false
        }
        
        // Build URL with query parameters
        var components = URLComponents(string: "\(Config.baseURL)/vendors")
        components?.queryItems = [
            URLQueryItem(name: "q", value: "cafes"),
            URLQueryItem(name: "name", value: searchText)
        ]
        
        guard let url = components?.url else {
            cafesError = "Invalid URL"
            return
        }
        
        do {
            var request = URLRequest(url: url)
            if let token = AuthTokenStore.shared.token {
                request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
            }
            let (data, _) = try await URLSession.shared.data(for: request)
            let decoded = try JSONDecoder().decode([Cafe].self, from: data)
            cafes = decoded
        } catch {
            cafesError = error.localizedDescription
        }
    }
}


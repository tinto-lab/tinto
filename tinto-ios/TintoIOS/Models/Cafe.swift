//
//  Cafe 2.swift
//  TintoIOS
//
//  Created by Wei Wang on 01.03.26.
//

import Foundation

struct Cafe: Identifiable, Codable, Hashable {
    let id: UUID
    let name: String
    let address: String
    let country: String
    let instagramURL: String?
    let email: String?
    let phoneNumber: String?
    let location: Location
    let hasActiveLoyaltyProgram: Bool
    let staticQrEnabled: Bool

    struct Location: Codable, Hashable {
        let latitude: Double
        let longitude: Double
    }

    enum CodingKeys: String, CodingKey {
        case id, name, address, country
        case instagramURL = "instagram_url"
        case email
        case phoneNumber = "phone_number"
        case location
        case hasActiveLoyaltyProgram
        case staticQrEnabled
    }

}

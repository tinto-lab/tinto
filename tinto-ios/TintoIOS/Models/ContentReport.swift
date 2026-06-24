import Foundation

/// The kinds of user-generated content that can be reported.
enum ReportableType: String, Codable {
    case review = "REVIEW"
    case photo = "PHOTO"
}

/// Reasons a user can give when reporting content. Raw values match the backend
/// `ReportReason` enum names.
enum ReportReason: String, CaseIterable, Identifiable, Codable {
    case spam = "SPAM"
    case harassment = "HARASSMENT"
    case hate = "HATE"
    case sexual = "SEXUAL"
    case violence = "VIOLENCE"
    case offTopic = "OFF_TOPIC"
    case other = "OTHER"

    var id: String { rawValue }

    var label: String {
        switch self {
        case .spam: return "Spam or misleading"
        case .harassment: return "Harassment or bullying"
        case .hate: return "Hate speech"
        case .sexual: return "Sexual content"
        case .violence: return "Violence"
        case .offTopic: return "Off-topic"
        case .other: return "Other"
        }
    }
}

import Foundation

extension Error {
    /// A message suitable for surfacing in the UI. For decoding failures this
    /// names the specific field/path that failed instead of the opaque
    /// "The data couldn't be read because it is missing."
    var userFacingMessage: String {
        (self as? DecodingError)?.userFacingMessage ?? localizedDescription
    }
}

extension DecodingError {
    var userFacingMessage: String {
        switch self {
        case let .keyNotFound(key, context):
            return "Server response is missing field \"\(Self.path(context.codingPath + [key]))\"."
        case let .valueNotFound(_, context):
            return "Server response has no value for \"\(Self.path(context.codingPath))\"."
        case let .typeMismatch(_, context):
            return "Server response has an unexpected type for \"\(Self.path(context.codingPath))\"."
        case let .dataCorrupted(context):
            let field = context.codingPath.isEmpty ? "the response" : "\"\(Self.path(context.codingPath))\""
            return "Couldn't read \(field): \(context.debugDescription)"
        @unknown default:
            return localizedDescription
        }
    }

    /// Renders a coding path like `[2].location.latitude`.
    private static func path(_ codingPath: [CodingKey]) -> String {
        guard !codingPath.isEmpty else { return "(root)" }
        return codingPath.reduce(into: "") { result, key in
            if let index = key.intValue {
                result += "[\(index)]"
            } else {
                result += result.isEmpty ? key.stringValue : ".\(key.stringValue)"
            }
        }
    }
}

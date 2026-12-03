import Foundation

public enum TripNameFormatter {
    public static func capitalizeWords(_ input: String) -> String {
        guard !input.isEmpty else { return input }
        var out = ""
        out.reserveCapacity(input.count)
        var prevWasWhitespace = true
        for ch in input {
            if prevWasWhitespace {
                out.append(contentsOf: String(ch).uppercased())
            } else {
                out.append(ch)
            }
            prevWasWhitespace = ch.isWhitespace
        }
        return out
    }
}

public enum TripIconResolver {
    public static func resolveFromName(_ tripName: String) -> IconKey {
        .plane
    }
}

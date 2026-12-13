import Foundation
import OxtopusCore

enum ReviewPromptStore {
    private static let storageKey = "oxtopus_review_prompt_state_v1"

    static let appStoreReviewURL = URL(string: "https://apps.apple.com/app/id6842456560?action=write-review")!

    static func load() -> ReviewPromptState {
        guard let data = UserDefaults.standard.data(forKey: storageKey),
              let decoded = try? JSONDecoder().decode(ReviewPromptState.self, from: data) else {
            return ReviewPromptState()
        }
        return decoded
    }

    static func save(_ state: ReviewPromptState) {
        if let encoded = try? JSONEncoder().encode(state) {
            UserDefaults.standard.set(encoded, forKey: storageKey)
        }
    }
}

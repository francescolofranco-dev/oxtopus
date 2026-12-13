package dev.lofrancolabs.oxtopus.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import dev.lofrancolabs.oxtopus.domain.ReviewPromptState

object ReviewPromptStore {
    private const val PREFS_NAME = "oxtopus_review_prompt"
    private const val KEY_HAS_REVIEWED = "has_reviewed"
    private const val KEY_POSITIVE_ACTIONS = "positive_action_count"
    private const val KEY_SETTLEMENT_COUNT = "settlement_count"
    private const val KEY_PROMPT_COUNT = "prompt_count"
    private const val KEY_LAST_PROMPT_MS = "last_prompt_epoch_ms"
    private const val KEY_LAST_DISMISSED_MS = "last_dismissed_epoch_ms"
    private const val KEY_REVIEWED_AT_MS = "reviewed_at_epoch_ms"

    fun load(context: Context): ReviewPromptState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return ReviewPromptState(
            hasReviewed = prefs.getBoolean(KEY_HAS_REVIEWED, false),
            positiveActionCount = prefs.getInt(KEY_POSITIVE_ACTIONS, 0),
            settlementCount = prefs.getInt(KEY_SETTLEMENT_COUNT, 0),
            promptCount = prefs.getInt(KEY_PROMPT_COUNT, 0),
            lastPromptEpochMs = prefs.getLong(KEY_LAST_PROMPT_MS, 0L),
            lastDismissedEpochMs = prefs.getLong(KEY_LAST_DISMISSED_MS, 0L),
            reviewedAtEpochMs = prefs.getLong(KEY_REVIEWED_AT_MS, 0L)
        )
    }

    fun save(context: Context, state: ReviewPromptState) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HAS_REVIEWED, state.hasReviewed)
            .putInt(KEY_POSITIVE_ACTIONS, state.positiveActionCount)
            .putInt(KEY_SETTLEMENT_COUNT, state.settlementCount)
            .putInt(KEY_PROMPT_COUNT, state.promptCount)
            .putLong(KEY_LAST_PROMPT_MS, state.lastPromptEpochMs)
            .putLong(KEY_LAST_DISMISSED_MS, state.lastDismissedEpochMs)
            .putLong(KEY_REVIEWED_AT_MS, state.reviewedAtEpochMs)
            .apply()
    }

    fun openPlayStoreReviews(context: Context) {
        val packageName = context.packageName.removeSuffix(".debug")
        val marketIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=$packageName")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(marketIntent)
        } catch (_: ActivityNotFoundException) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(webIntent) }
        }
    }
}

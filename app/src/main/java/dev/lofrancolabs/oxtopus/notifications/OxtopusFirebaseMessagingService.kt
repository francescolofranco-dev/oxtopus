package dev.lofrancolabs.oxtopus.notifications

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dev.lofrancolabs.oxtopus.data.ShareMigoDatabase
import dev.lofrancolabs.oxtopus.data.ShareMigoRepository
import dev.lofrancolabs.oxtopus.data.cloud.FirebaseBackendClient
import dev.lofrancolabs.oxtopus.model.NotificationEventType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

class OxtopusFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val backend = FirebaseBackendClient(applicationContext)
        if (!backend.isAvailable) return
        runBlocking(Dispatchers.IO) {
            withTimeoutOrNull(8_000L) {
                val uid = backend.ensureSignedIn() ?: return@withTimeoutOrNull
                backend.registerFcmToken(uid, token)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val title = message.notification?.title ?: data["title"] ?: "Oxtopus"
        val body = message.notification?.body ?: data["body"] ?: "New trip activity"
        val shareToken = data["shareToken"]
        val eventType = data["eventType"]?.let { NotificationEventType.fromKey(it) }

        runBlocking(Dispatchers.IO) {
            val prefEntity = ShareMigoDatabase.getInstance(applicationContext)
                .shareMigoDao()
                .getPreferences()
            val prefs = ShareMigoRepository.mapPreferences(prefEntity)
            if (!prefs.pushNotificationsEnabled) return@runBlocking
            if (eventType != null && !prefs.pushNotificationPreferences.isEnabled(eventType)) {
                return@runBlocking
            }

            OxtopusNotificationHelper.showTripNotification(
                context = applicationContext,
                title = title,
                body = body,
                shareToken = shareToken
            )
        }
    }
}

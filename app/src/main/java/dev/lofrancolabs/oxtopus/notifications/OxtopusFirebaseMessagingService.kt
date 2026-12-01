package dev.lofrancolabs.oxtopus.notifications

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dev.lofrancolabs.oxtopus.data.ShareMigoDatabase
import dev.lofrancolabs.oxtopus.data.cloud.FirebaseBackendClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class OxtopusFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val backend = FirebaseBackendClient(applicationContext)
        if (!backend.isAvailable) return
        serviceScope.launch {
            val uid = backend.ensureSignedIn() ?: return@launch
            backend.registerFcmToken(uid, token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val title = message.notification?.title ?: data["title"] ?: "Oxtopus"
        val body = message.notification?.body ?: data["body"] ?: "New trip activity"
        val shareToken = data["shareToken"]

        serviceScope.launch {
            val prefs = ShareMigoDatabase.getInstance(applicationContext)
                .shareMigoDao()
                .getPreferences()
            if (prefs?.pushNotificationsEnabled == false) return@launch

            OxtopusNotificationHelper.showTripNotification(
                context = applicationContext,
                title = title,
                body = body,
                shareToken = shareToken
            )
        }
    }
}

package dev.lofrancolabs.oxtopus

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.lofrancolabs.oxtopus.data.InstallReferrerHelper
import dev.lofrancolabs.oxtopus.ui.ShareMigoApp

class MainActivity : ComponentActivity() {

    private var pendingInviteUri by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        if (pendingInviteUri.isNullOrBlank()) {
            InstallReferrerHelper.checkOnceForDeferredInvite(this) { deferredUri ->
                runOnUiThread {
                    if (pendingInviteUri.isNullOrBlank()) {
                        pendingInviteUri = deferredUri
                    }
                }
            }
        }
        enableEdgeToEdge()
        setContent {
            ShareMigoApp(
                incomingInviteUri = pendingInviteUri,
                onConsumeInviteUri = { pendingInviteUri = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val dataString = intent?.dataString
        if (!dataString.isNullOrBlank()) {
            pendingInviteUri = dataString
        }
    }
}

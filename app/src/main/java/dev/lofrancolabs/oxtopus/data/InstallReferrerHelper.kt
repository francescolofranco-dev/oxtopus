package dev.lofrancolabs.oxtopus.data

import android.content.Context
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener
import dev.lofrancolabs.oxtopus.domain.InviteDecodeResult
import dev.lofrancolabs.oxtopus.domain.InviteLinkCodec
import java.net.URLDecoder

object InstallReferrerHelper {

    private const val PREFS_NAME = "oxtopus_install"
    private const val KEY_REFERRER_CHECKED = "referrer_checked"

    fun checkOnceForDeferredInvite(
        context: Context,
        onInviteFound: (String) -> Unit
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_REFERRER_CHECKED, false)) return

        val client = try {
            InstallReferrerClient.newBuilder(context.applicationContext).build()
        } catch (_: Exception) {
            return
        }

        try {
            client.startConnection(object : InstallReferrerStateListener {
                override fun onInstallReferrerSetupFinished(responseCode: Int) {
                    when (responseCode) {
                        InstallReferrerClient.InstallReferrerResponse.OK -> {
                            try {
                                val rawReferrer = client.installReferrer?.installReferrer.orEmpty()
                                val decoded = decodeReferrerSafely(rawReferrer)
                                val result = InviteLinkCodec.decodeFromAnyText(decoded)
                                    .let {
                                        if (it is InviteDecodeResult.Error && rawReferrer.isNotBlank()) {
                                            InviteLinkCodec.decodeFromAnyText(rawReferrer)
                                        } else {
                                            it
                                        }
                                    }
                                if (result is InviteDecodeResult.Success) {
                                    onInviteFound("oxtopus://join?d=${InviteLinkCodec.encodeToToken(result.payload)}")
                                }
                            } catch (_: Exception) {
                                // Ignore malformed referrer payloads
                            } finally {
                                prefs.edit().putBoolean(KEY_REFERRER_CHECKED, true).apply()
                                endConnectionSafely(client)
                            }
                        }
                        InstallReferrerClient.InstallReferrerResponse.FEATURE_NOT_SUPPORTED,
                        InstallReferrerClient.InstallReferrerResponse.DEVELOPER_ERROR -> {
                            prefs.edit().putBoolean(KEY_REFERRER_CHECKED, true).apply()
                            endConnectionSafely(client)
                        }
                        else -> {
                            endConnectionSafely(client)
                        }
                    }
                }

                override fun onInstallReferrerServiceDisconnected() {
                    endConnectionSafely(client)
                }
            })
        } catch (_: Exception) {
            endConnectionSafely(client)
        }
    }

    private fun decodeReferrerSafely(raw: String): String {
        return try {
            URLDecoder.decode(raw, "UTF-8")
        } catch (_: Exception) {
            raw
        }
    }

    private fun endConnectionSafely(client: InstallReferrerClient) {
        try {
            client.endConnection()
        } catch (_: Exception) {
            // Ignore shutdown errors
        }
    }
}

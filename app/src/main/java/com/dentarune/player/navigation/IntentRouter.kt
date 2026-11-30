package com.dentarune.player.navigation

import android.content.Context
import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NfcAdapter
import com.dentarune.player.MainActivity
import com.dentarune.player.ui.components.extractUriFromNdefMessage
import java.util.Locale

enum class SettingsScrollTarget {
    LYRICS_DOWNLOAD,
    LISTEN_TOGETHER
}

sealed interface ExternalNavigationEvent {
    data object OpenLyricsDownloadSettings : ExternalNavigationEvent
    data object OpenFullscreenPlayer : ExternalNavigationEvent
    data class OpenAlbum(val albumId: Long) : ExternalNavigationEvent
    data object OpenListeningStats : ExternalNavigationEvent
    data object OpenLanSheet : ExternalNavigationEvent
    data class QuickConnectUri(
        val rawUri: String
    ) : ExternalNavigationEvent
}

object IntentRouter {
    const val ACTION_OPEN_LYRICS_DOWNLOAD = "com.dentarune.player.action.OPEN_LYRICS_DOWNLOAD"
    const val ACTION_OPEN_PLAYER = "com.dentarune.player.action.OPEN_PLAYER"
    const val ACTION_OPEN_STATS = "com.dentarune.player.action.OPEN_STATS"
    const val ACTION_OPEN_LAN_SHEET = "open_lan_sheet"
    const val PREFIX_OPEN_ALBUM = "open_album:"
    const val APP_URI_SCHEME = "com.dentarune.player"
    const val QUICK_CONNECT_SCHEME = "dentarune"
    const val EXTRA_NAVIGATION_CONSUMED = "com.dentarune.player.extra.NAVIGATION_CONSUMED"

    fun createOpenLyricsDownloadIntent(context: Context): Intent {
        return Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_LYRICS_DOWNLOAD
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
    }

    fun createOpenPlayerIntent(context: Context): Intent {
        return Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_PLAYER
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
    }

    fun createOpenAlbumIntent(context: Context, albumId: Long): Intent {
        return Intent(context, MainActivity::class.java).apply {
            action = "$PREFIX_OPEN_ALBUM$albumId"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
    }

    fun createOpenStatsIntent(context: Context): Intent {
        return Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_STATS
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
    }

    fun createOpenLanSheetIntent(context: Context): Intent {
        return Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_LAN_SHEET
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
    }

    fun parseAndConsumeIntent(intent: Intent?): ExternalNavigationEvent? {
        if (intent == null) return null
        if (intent.getBooleanExtra(EXTRA_NAVIGATION_CONSUMED, false)) return null
        val actionStr = intent.action ?: ""
        val data = intent.data

        if (data != null) {
            val scheme = data.scheme?.lowercase(Locale.ROOT).orEmpty()
            val host = data.host?.lowercase(Locale.ROOT).orEmpty()
            val path = data.path?.lowercase(Locale.ROOT).orEmpty()
            val isDirectConnectScheme = (scheme == QUICK_CONNECT_SCHEME ||
                scheme == APP_URI_SCHEME ||
                scheme == "intent") &&
                host == "connect"
            val isHttpQrConnect = (scheme == "http" || scheme == "https") &&
                (path == "/qr-connect" || path.startsWith("/qr-connect/") || path == "/connect" || path.startsWith("/connect/") || host == "connect")
            if (isDirectConnectScheme || isHttpQrConnect) {
                intent.putExtra(EXTRA_NAVIGATION_CONSUMED, true)
                return ExternalNavigationEvent.QuickConnectUri(data.toString())
            }
        }

        if (actionStr == NfcAdapter.ACTION_NDEF_DISCOVERED ||
            actionStr == NfcAdapter.ACTION_TECH_DISCOVERED ||
            actionStr == NfcAdapter.ACTION_TAG_DISCOVERED
        ) {
            @Suppress("DEPRECATION")
            val rawMsgs = intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES)
            if (rawMsgs != null) {
                for (parcelable in rawMsgs) {
                    val ndefMsg = parcelable as? NdefMessage ?: continue
                    val extracted = extractUriFromNdefMessage(ndefMsg)
                    if (!extracted.isNullOrBlank()) {
                        intent.putExtra(EXTRA_NAVIGATION_CONSUMED, true)
                        return ExternalNavigationEvent.QuickConnectUri(extracted)
                    }
                }
            }
        }

        if (actionStr.isBlank()) return null
        return when {
            actionStr == ACTION_OPEN_LYRICS_DOWNLOAD -> {
                intent.putExtra(EXTRA_NAVIGATION_CONSUMED, true)
                ExternalNavigationEvent.OpenLyricsDownloadSettings
            }
            actionStr == ACTION_OPEN_PLAYER -> {
                intent.putExtra(EXTRA_NAVIGATION_CONSUMED, true)
                ExternalNavigationEvent.OpenFullscreenPlayer
            }
            actionStr == ACTION_OPEN_STATS -> {
                intent.putExtra(EXTRA_NAVIGATION_CONSUMED, true)
                ExternalNavigationEvent.OpenListeningStats
            }
            actionStr == ACTION_OPEN_LAN_SHEET -> {
                intent.putExtra(EXTRA_NAVIGATION_CONSUMED, true)
                ExternalNavigationEvent.OpenLanSheet
            }
            actionStr.startsWith(PREFIX_OPEN_ALBUM) -> {
                val idPart = actionStr.removePrefix(PREFIX_OPEN_ALBUM).trim()
                val albumId = idPart.toLongOrNull() ?: return null
                intent.putExtra(EXTRA_NAVIGATION_CONSUMED, true)
                ExternalNavigationEvent.OpenAlbum(albumId)
            }
            else -> null
        }
    }
}


package com.dentarune.player.data.metadata

import android.Manifest
import android.app.RecoverableSecurityException
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow

sealed class WriteAccessResolution {

    data object Granted : WriteAccessResolution()

    data class NeedsRuntimePermission(
        val permission: String = Manifest.permission.WRITE_EXTERNAL_STORAGE,
        val pendingUris: List<Uri>
    ) : WriteAccessResolution()

    data class NeedsSystemWriteDialog(
        val intentSender: IntentSender,
        val pendingUris: List<Uri>
    ) : WriteAccessResolution()

    data class Denied(
        val pendingUris: List<Uri>,
        val canRetry: Boolean = true
    ) : WriteAccessResolution()
}

data class PendingWriteSession(
    val sessionId: Long = System.nanoTime(),
    val requests: List<BatchWriteRequest>,
    val remainingUrisForPrompt: List<Uri> = emptyList()
)

class WriteAccessCoordinator(
    private val context: Context,
    private val sdkIntProvider: () -> Int = { Build.VERSION.SDK_INT }
) {
    private val _pendingSession = MutableStateFlow<PendingWriteSession?>(null)
    private val _lastResolution = MutableStateFlow<WriteAccessResolution?>(null)

    fun prepareWriteAccess(requests: List<BatchWriteRequest>): WriteAccessResolution {
        val uris = requests.map { it.uri }.distinct()
        _pendingSession.value = PendingWriteSession(requests = requests, remainingUrisForPrompt = uris)
        val resolution = evaluateUrisWriteAccess(uris)
        _lastResolution.value = resolution
        return resolution
    }

    fun evaluateUrisWriteAccess(uris: List<Uri>): WriteAccessResolution {
        if (uris.isEmpty()) return WriteAccessResolution.Granted

        if (uris.all { it.scheme == "file" }) {
            return WriteAccessResolution.Granted
        }

        val sdk = sdkIntProvider()
        if (sdk <= Build.VERSION_CODES.P) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            return if (granted) {
                WriteAccessResolution.Granted
            } else {
                WriteAccessResolution.NeedsRuntimePermission(
                    permission = Manifest.permission.WRITE_EXTERNAL_STORAGE,
                    pendingUris = uris
                )
            }
        }

        if (sdk >= Build.VERSION_CODES.R) {
            val pid = Process.myPid()
            val uid = Process.myUid()
            val needsWriteUris = uris.filter { uri ->
                uri.scheme == "content" &&
                    context.checkUriPermission(uri, pid, uid, android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION) !=
                    PackageManager.PERMISSION_GRANTED &&
                    !canOpenReadWriteDescriptor(uri)
            }
            if (needsWriteUris.isEmpty()) {
                return WriteAccessResolution.Granted
            }
            return try {
                val pendingIntent = MediaStore.createWriteRequest(context.contentResolver, needsWriteUris)
                WriteAccessResolution.NeedsSystemWriteDialog(
                    intentSender = pendingIntent.intentSender,
                    pendingUris = needsWriteUris
                )
            } catch (_: Throwable) {
                WriteAccessResolution.Denied(pendingUris = needsWriteUris, canRetry = true)
            }
        }

        if (sdk == Build.VERSION_CODES.Q) {
            val remaining = ArrayList<Uri>()
            var firstSender: IntentSender? = null
            for (uri in uris) {
                if (uri.scheme != "content") continue
                try {
                    context.contentResolver.openFileDescriptor(uri, "rw")?.close()
                } catch (rse: RecoverableSecurityException) {
                    remaining.add(uri)
                    if (firstSender == null) {
                        firstSender = rse.userAction.actionIntent.intentSender
                    }
                } catch (_: SecurityException) {
                    remaining.add(uri)
                } catch (_: Throwable) {
                }
            }
            if (firstSender != null) {
                _pendingSession.value = _pendingSession.value?.copy(remainingUrisForPrompt = remaining)
                return WriteAccessResolution.NeedsSystemWriteDialog(
                    intentSender = firstSender,
                    pendingUris = remaining
                )
            }
            return if (remaining.isEmpty()) {
                WriteAccessResolution.Granted
            } else {
                WriteAccessResolution.Denied(pendingUris = remaining, canRetry = true)
            }
        }

        return WriteAccessResolution.Granted
    }

    fun onPermissionResult(granted: Boolean): WriteAccessResolution {
        val session = _pendingSession.value
        val uris = session?.remainingUrisForPrompt.orEmpty()
        if (!granted) {
            val denied = WriteAccessResolution.Denied(pendingUris = uris, canRetry = true)
            _lastResolution.value = denied
            return denied
        }
        val nextResolution = if (sdkIntProvider() == Build.VERSION_CODES.Q && uris.size > 1) {
            evaluateUrisWriteAccess(uris.drop(1))
        } else {
            WriteAccessResolution.Granted
        }
        _lastResolution.value = nextResolution
        return nextResolution
    }

    fun clearPendingSession() {
        _pendingSession.value = null
        _lastResolution.value = null
    }

    private fun canOpenReadWriteDescriptor(uri: Uri): Boolean {
        return try {
            context.contentResolver.openFileDescriptor(uri, "rw")?.use { true } ?: false
        } catch (_: Throwable) {
            false
        }
    }
}

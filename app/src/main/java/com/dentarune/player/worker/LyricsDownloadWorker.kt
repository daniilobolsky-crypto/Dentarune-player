package com.dentarune.player.worker

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.dentarune.player.R
import com.dentarune.player.data.repository.AudioRepository
import com.dentarune.player.navigation.IntentRouter
import com.dentarune.player.ui.i18n.AppStrings
import com.dentarune.player.ui.i18n.stringsForLanguage
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

class LyricsDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private var lastForegroundUpdateElapsedMs: Long = 0L

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val repository = AudioRepository.getInstance(applicationContext)
        val strings = stringsForLanguage(repository.getAppLanguage())
        ensureNotificationChannel(applicationContext, strings)
        return createForegroundInfo(0, 0, strings)
    }

    override suspend fun doWork(): Result {
        val repository = AudioRepository.getInstance(applicationContext)
        val strings = stringsForLanguage(repository.getAppLanguage())
        val mode = inputData.getString(KEY_WORK_MODE) ?: MODE_PRELOAD_CHECK
        val onlyFailedTracks = inputData.getBoolean(KEY_ONLY_FAILED_TRACKS, false)
        val canNotify = canPostNotifications(applicationContext)
        var keepWaitingNotificationActive = false

        if (canNotify) {
            ensureNotificationChannel(applicationContext, strings)
        }

        return try {

            val minDurationSec = repository.getMinTrackDurationSec()
            val filteredTracks = repository.getLightweightTracksForLyricsWorker(minDurationSec)
            Log.i(
                TAG,
                "doWork start: mode=$mode onlyFailed=$onlyFailedTracks attempt=$runAttemptCount filteredTracks=${filteredTracks.size}"
            )

            when (mode) {
                MODE_AUTO_DOWNLOAD -> {
                    val nowMs = System.currentTimeMillis()
                    val missingCandidatesCount = filteredTracks.count { track ->
                        !repository.hasOfflineCachedLyrics(track.id) && !repository.shouldSkipTrackInAutoPass(track, nowMs)
                    }
                    Log.i(TAG, "doWork auto_download: missingCandidatesCount=$missingCandidatesCount")
                    if (missingCandidatesCount == 0) {
                        return Result.success(
                            workDataOf(
                                KEY_WORK_MODE to mode,
                                KEY_RESULT_FOUND to 0,
                                KEY_RESULT_NOT_FOUND to 0,
                                KEY_RESULT_FAILED to 0,
                                KEY_RESULT_TOTAL to 0
                            )
                        )
                    }

                    if (repository.getAutoDownloadLyricsWifiOnly() && !repository.isWifiConnected()) {
                        Log.i(TAG, "doWork auto_download: Wi-Fi required but disconnected, returning retry silently")
                        return Result.retry()
                    }

                    if (!repository.isNetworkConnected()) {
                        Log.i(TAG, "doWork auto_download: network disconnected, returning retry silently")
                        return Result.retry()
                    }

                    setProgressAsync(
                        workDataOf(
                            KEY_PROGRESS_CURRENT to 0,
                            KEY_PROGRESS_TOTAL to minOf(missingCandidatesCount, AUTO_MAX_TRACKS_PER_RUN),
                            KEY_PROGRESS_SAVED to 0,
                            KEY_PROGRESS_NOT_FOUND to 0,
                            KEY_PROGRESS_FAILED to 0,
                            KEY_WORK_MODE to mode
                        )
                    )

                    val autoSummary = repository.autoDownloadMissingLyricsIfNeeded(
                        allTracks = filteredTracks,
                        maxTracksPerRun = AUTO_MAX_TRACKS_PER_RUN,
                        maxRunDurationMs = AUTO_MAX_DURATION_MS,
                        isStoppedCheck = { isStopped },
                        onDetailedProgress = { progress ->
                            setProgressAsync(
                                workDataOf(
                                    KEY_PROGRESS_CURRENT to progress.checkedCount,
                                    KEY_PROGRESS_TOTAL to progress.totalCount,
                                    KEY_PROGRESS_SAVED to progress.savedCount,
                                    KEY_PROGRESS_NOT_FOUND to progress.notFoundCount,
                                    KEY_PROGRESS_FAILED to progress.failedCount,
                                    KEY_WORK_MODE to mode
                                )
                            )
                        }
                    )

                    if (isStopped || autoSummary.stopReason == "STOPPED") {
                        Log.i(TAG, "doWork auto_download: stopped by system, saving progress and exiting cleanly")
                        if (canNotify && autoSummary.downloadedCount >= AUTO_MIN_FOUND_FOR_NOTIFICATION) {
                            showCompletionNotification(
                                loadedCount = autoSummary.downloadedCount,
                                notFoundCount = autoSummary.notFoundCount,
                                failedCount = autoSummary.failedCount,
                                strings = strings
                            )
                        }
                        return Result.success(
                            workDataOf(
                                KEY_WORK_MODE to mode,
                                KEY_RESULT_FOUND to autoSummary.downloadedCount,
                                KEY_RESULT_NOT_FOUND to autoSummary.notFoundCount,
                                KEY_RESULT_FAILED to autoSummary.failedCount,
                                KEY_RESULT_TOTAL to autoSummary.totalCandidates
                            )
                        )
                    }

                    if (autoSummary.waitingForWifi || autoSummary.interruptedByNetworkOrWifi ||
                        (!repository.isNetworkConnected() && autoSummary.failedCount > 0)
                    ) {
                        Log.i(TAG, "doWork auto_download: network/Wi-Fi interrupted, returning retry with exponential backoff")
                        return Result.retry()
                    }

                    if (canNotify && autoSummary.downloadedCount >= AUTO_MIN_FOUND_FOR_NOTIFICATION) {
                        showCompletionNotification(
                            loadedCount = autoSummary.downloadedCount,
                            notFoundCount = autoSummary.notFoundCount,
                            failedCount = autoSummary.failedCount,
                            strings = strings
                        )
                    }

                    Result.success(
                        workDataOf(
                            KEY_WORK_MODE to mode,
                            KEY_RESULT_FOUND to autoSummary.downloadedCount,
                            KEY_RESULT_NOT_FOUND to autoSummary.notFoundCount,
                            KEY_RESULT_FAILED to autoSummary.failedCount,
                            KEY_RESULT_TOTAL to autoSummary.totalCandidates
                        )
                    )
                }

                else -> {
                    if (!repository.isNetworkConnected()) {
                        Log.w(TAG, "doWork preload_check: no network connection")
                        return Result.success(
                            workDataOf(
                                KEY_WORK_MODE to mode,
                                KEY_EMPTY_REASON to REASON_NO_NETWORK
                            )
                        )
                    }

                    if (filteredTracks.isEmpty()) {
                        Log.w(TAG, "doWork preload_check: filteredTracks is empty")
                        return Result.success(
                            workDataOf(
                                KEY_WORK_MODE to mode,
                                KEY_EMPTY_REASON to REASON_NO_TRACKS
                            )
                        )
                    }

                    val recordedFailedIds = repository.getFailedLyricsTrackIds()
                    val missingTracksCount = if (onlyFailedTracks && recordedFailedIds.isNotEmpty()) {
                        filteredTracks.count { !repository.hasOfflineCachedLyrics(it.id) && it.id in recordedFailedIds }
                    } else {
                        filteredTracks.count { !repository.hasOfflineCachedLyrics(it.id) }
                    }
                    Log.i(TAG, "doWork preload_check: missingTracksCount=$missingTracksCount onlyFailed=$onlyFailedTracks")
                    if (missingTracksCount == 0) {
                        return Result.success(
                            workDataOf(
                                KEY_WORK_MODE to mode,
                                KEY_EMPTY_REASON to REASON_ALL_LOADED
                            )
                        )
                    }

                    setProgressAsync(
                        workDataOf(
                            KEY_PROGRESS_CURRENT to 0,
                            KEY_PROGRESS_TOTAL to missingTracksCount,
                            KEY_PROGRESS_SAVED to 0,
                            KEY_PROGRESS_NOT_FOUND to 0,
                            KEY_PROGRESS_FAILED to 0,
                            KEY_WORK_MODE to mode
                        )
                    )
                    if (canNotify) {
                        updateForegroundProgress(0, missingTracksCount, strings, force = true)
                    }

                    val summary = repository.downloadMissingLyrics(
                        tracks = filteredTracks,
                        onlyFailedTracks = onlyFailedTracks,
                        skipNegativeCached = false,
                        abortCondition = { isStopped || !repository.isNetworkConnected() },
                        onProgress = { progress ->
                            setProgressAsync(
                                workDataOf(
                                    KEY_PROGRESS_CURRENT to progress.checkedCount,
                                    KEY_PROGRESS_TOTAL to progress.totalCount,
                                    KEY_PROGRESS_SAVED to progress.savedCount,
                                    KEY_PROGRESS_NOT_FOUND to progress.notFoundCount,
                                    KEY_PROGRESS_FAILED to progress.failedCount,
                                    KEY_WORK_MODE to mode
                                )
                            )
                            if (canNotify && progress.totalCount > 0) {
                                updateForegroundProgress(
                                    current = progress.checkedCount,
                                    total = progress.totalCount,
                                    strings = strings,
                                    force = progress.checkedCount >= progress.totalCount
                                )
                            }
                        }
                    )

                    if (summary.interruptedByNetworkOrWifi && runAttemptCount < 4) {
                        keepWaitingNotificationActive = true
                        if (canNotify) {
                            showWaitingForNetworkNotification(strings)
                        }
                        return Result.retry()
                    }

                    if (canNotify && summary.totalTracksToSearch > 0) {
                        showCompletionNotification(
                            loadedCount = summary.foundCount,
                            notFoundCount = summary.notFoundCount,
                            failedCount = summary.failedCount,
                            strings = strings
                        )
                    }

                    Result.success(
                        workDataOf(
                            KEY_WORK_MODE to mode,
                            KEY_RESULT_FOUND to summary.foundCount,
                            KEY_RESULT_NOT_FOUND to summary.notFoundCount,
                            KEY_RESULT_FAILED to summary.failedCount,
                            KEY_RESULT_TOTAL to summary.totalTracksToSearch
                        )
                    )
                }
            }
        } catch (e: CancellationException) {
            val manualCancelFlag = if (mode == MODE_PRELOAD_CHECK && isExplicitUserCancel) {
                isExplicitUserCancel = false
                true
            } else {
                false
            }
            val cancelledByUser = manualCancelFlag || if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                stopReason == WorkInfo.STOP_REASON_CANCELLED_BY_APP ||
                    stopReason == WorkInfo.STOP_REASON_USER
            } else {
                false
            }
            Log.w(
                TAG,
                "doWork cancelled: mode=$mode attempt=$runAttemptCount cancelledByUser=$cancelledByUser isStopped=$isStopped",
                e
            )

            if (cancelledByUser) {

                Result.failure()
            } else if (mode == MODE_AUTO_DOWNLOAD) {

                Result.success()
            } else if (isStopped && runAttemptCount < 4 && !repository.isNetworkConnected()) {
                keepWaitingNotificationActive = true
                if (canNotify) {
                    showWaitingForNetworkNotification(strings)
                }
                Result.retry()
            } else {
                if (canNotify && mode == MODE_PRELOAD_CHECK) {
                    showErrorNotification(strings)
                }
                Result.failure()
            }
        } catch (e: Exception) {
            Log.e(TAG, "doWork failed: mode=$mode attempt=$runAttemptCount", e)
            if (runAttemptCount < 2) {
                Result.retry()
            } else {
                if (canNotify && mode == MODE_PRELOAD_CHECK) {
                    showErrorNotification(strings)
                }
                Result.failure()
            }
        } finally {
            if (!keepWaitingNotificationActive) {
                runCatching {
                    NotificationManagerCompat.from(applicationContext).cancel(NOTIFICATION_ID_PROGRESS)
                }
            }
        }
    }

    private suspend fun updateForegroundProgress(
        current: Int,
        total: Int,
        strings: AppStrings,
        force: Boolean = false
    ) {
        if (!canPostNotifications(applicationContext) || total <= 0) return
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastForegroundUpdateElapsedMs < PROGRESS_THROTTLE_MS) return
        lastForegroundUpdateElapsedMs = now
        runCatching {
            setForeground(createForegroundInfo(current, total, strings))
        }.onFailure { err ->
            Log.w(TAG, "setForeground($current/$total) failed", err)
        }
    }

    private fun createForegroundInfo(current: Int, total: Int, strings: AppStrings): ForegroundInfo {
        val notification = buildProgressNotification(applicationContext, current, total, strings, id)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID_PROGRESS,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID_PROGRESS, notification)
        }
    }

    private fun showWaitingForNetworkNotification(strings: AppStrings) {
        if (!canPostNotifications(applicationContext)) return
        runCatching {
            val nm = NotificationManagerCompat.from(applicationContext)
            nm.notify(
                NOTIFICATION_ID_PROGRESS,
                buildWaitingForNetworkNotification(applicationContext, strings, id)
            )
        }.onFailure { err ->
            Log.w(TAG, "showWaitingForNetworkNotification failed", err)
        }
    }

    private fun showCompletionNotification(
        loadedCount: Int,
        notFoundCount: Int,
        failedCount: Int,
        strings: AppStrings
    ) {
        if (!canPostNotifications(applicationContext)) return
        runCatching {
            val nm = NotificationManagerCompat.from(applicationContext)
            nm.cancel(NOTIFICATION_ID_PROGRESS)
            val notification = buildCompletionNotification(
                context = applicationContext,
                loadedCount = loadedCount,
                notFoundCount = notFoundCount,
                failedCount = failedCount,
                strings = strings
            )
            nm.notify(NOTIFICATION_ID_COMPLETE, notification)
        }.onFailure { err ->
            Log.w(TAG, "showCompletionNotification failed", err)
        }
    }

    private fun showErrorNotification(strings: AppStrings) {
        if (!canPostNotifications(applicationContext)) return
        runCatching {
            val nm = NotificationManagerCompat.from(applicationContext)
            nm.cancel(NOTIFICATION_ID_PROGRESS)
            val notification = buildErrorNotification(applicationContext, strings)
            nm.notify(NOTIFICATION_ID_COMPLETE, notification)
        }.onFailure { err ->
            Log.w(TAG, "showErrorNotification failed", err)
        }
    }

    companion object {
        private const val TAG = "LyricsDownloadWorker"
        private const val PROGRESS_THROTTLE_MS = 1_000L
        private const val REQUEST_CODE_OPEN_LYRICS_SETTINGS = 4110

        const val ACTION_OPEN_LYRICS_DOWNLOAD = IntentRouter.ACTION_OPEN_LYRICS_DOWNLOAD

        const val UNIQUE_WORK_NAME = "offline_lyrics_preload_work"
        const val UNIQUE_AUTO_WORK_NAME = "lyrics_auto"
        const val CHANNEL_ID = "lyrics_download_channel"
        const val NOTIFICATION_ID_PROGRESS = 4101
        const val NOTIFICATION_ID_COMPLETE = 4102

        const val AUTO_MAX_TRACKS_PER_RUN = 150
        const val AUTO_MAX_DURATION_MS = 8L * 60L * 1000L
        const val AUTO_MIN_FOUND_FOR_NOTIFICATION = 5

        const val KEY_WORK_MODE = "work_mode"
        const val MODE_PRELOAD_CHECK = "preload_check"
        const val MODE_AUTO_DOWNLOAD = "auto_download"
        const val KEY_ONLY_FAILED_TRACKS = "only_failed_tracks"

        const val KEY_PROGRESS_CURRENT = "progress_current"
        const val KEY_PROGRESS_TOTAL = "progress_total"
        const val KEY_PROGRESS_SAVED = "progress_saved"
        const val KEY_PROGRESS_NOT_FOUND = "progress_not_found"
        const val KEY_PROGRESS_FAILED = "progress_failed"

        const val KEY_RESULT_FOUND = "result_found"
        const val KEY_RESULT_NOT_FOUND = "result_not_found"
        const val KEY_RESULT_FAILED = "result_failed"
        const val KEY_RESULT_TOTAL = "result_total"

        const val KEY_EMPTY_REASON = "empty_reason"
        const val REASON_NO_NETWORK = "no_network"
        const val REASON_NO_TRACKS = "no_tracks"
        const val REASON_ALL_LOADED = "all_loaded"

        @Volatile
        private var isExplicitUserCancel: Boolean = false

        fun createOpenLyricsSettingsPendingIntent(context: Context): PendingIntent {
            val intent = IntentRouter.createOpenLyricsDownloadIntent(context)
            return PendingIntent.getActivity(
                context,
                REQUEST_CODE_OPEN_LYRICS_SETTINGS,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }

        internal fun buildProgressNotification(
            context: Context,
            current: Int,
            total: Int,
            strings: AppStrings,
            workId: java.util.UUID? = null
        ): Notification {
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_music)
                .setContentTitle(strings.lyricsDownloadChannelName)
                .setContentText(
                    if (total > 0) strings.lyricsDownloadProgressNotifText(current, total)
                    else strings.lyricsPreloadWaitingNetwork
                )
                .setContentIntent(createOpenLyricsSettingsPendingIntent(context))
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .setAutoCancel(false)
                .setProgress(total.coerceAtLeast(1), current.coerceIn(0, total.coerceAtLeast(1)), total <= 0)
                .setPriority(NotificationCompat.PRIORITY_LOW)

            if (workId != null) {
                runCatching {
                    builder.addAction(
                        android.R.drawable.ic_menu_close_clear_cancel,
                        strings.stopAction,
                        WorkManager.getInstance(context).createCancelPendingIntent(workId)
                    )
                }
            }
            return builder.build()
        }

        internal fun buildWaitingForNetworkNotification(
            context: Context,
            strings: AppStrings,
            workId: java.util.UUID? = null
        ): Notification = buildProgressNotification(
            context = context,
            current = 0,
            total = 0,
            strings = strings,
            workId = workId
        )

        internal fun buildCompletionNotification(
            context: Context,
            loadedCount: Int,
            notFoundCount: Int,
            failedCount: Int,
            strings: AppStrings
        ): Notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_music)
            .setContentTitle(strings.lyricsDownloadCompleteNotifTitle)
            .setContentText(strings.lyricsDownloadCompleteNotifText(loadedCount, notFoundCount, failedCount))
            .setContentIntent(createOpenLyricsSettingsPendingIntent(context))
            .setAutoCancel(true)
            .setOngoing(false)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        internal fun buildErrorNotification(
            context: Context,
            strings: AppStrings
        ): Notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_music)
            .setContentTitle(strings.lyricsDownloadErrorNotifTitle)
            .setContentText(strings.lyricsDownloadErrorNotifText)
            .setContentIntent(createOpenLyricsSettingsPendingIntent(context))
            .setAutoCancel(true)
            .setOngoing(false)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        fun canPostNotifications(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return false
            }
            return runCatching {
                NotificationManagerCompat.from(context).areNotificationsEnabled()
            }.getOrDefault(false)
        }

        internal fun ensureNotificationChannel(context: Context, strings: AppStrings) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    strings.lyricsDownloadChannelName,
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = strings.lyricsDownloadChannelDesc
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }

        fun enqueuePreloadCheck(
            context: Context,
            wifiOnly: Boolean = false,
            onlyFailedTracks: Boolean = false
        ) {
            isExplicitUserCancel = false
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()

            val requestBuilder = OneTimeWorkRequestBuilder<LyricsDownloadWorker>()
                .setConstraints(constraints)
                .setInputData(
                    workDataOf(
                        KEY_WORK_MODE to MODE_PRELOAD_CHECK,
                        KEY_ONLY_FAILED_TRACKS to onlyFailedTracks
                    )
                )
                .addTag(UNIQUE_WORK_NAME)

            runCatching {
                requestBuilder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            }.onFailure { err ->
                Log.w(TAG, "setExpedited not supported, falling back to regular work request", err)
            }

            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                requestBuilder.build()
            )
        }

        fun buildAutoDownloadConstraints(
            wifiOnly: Boolean,
            chargingAndIdleOnly: Boolean = true
        ): Constraints {
            val builder = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
            if (chargingAndIdleOnly) {
                builder.setRequiresCharging(true)
                builder.setRequiresStorageNotLow(true)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    builder.setRequiresDeviceIdle(true)
                }
            }
            return builder.build()
        }

        fun buildPeriodicAutoDownloadRequest(
            wifiOnly: Boolean,
            chargingAndIdleOnly: Boolean = true
        ): PeriodicWorkRequest {
            val constraints = buildAutoDownloadConstraints(wifiOnly, chargingAndIdleOnly)
            return PeriodicWorkRequestBuilder<LyricsDownloadWorker>(
                24, TimeUnit.HOURS,
                6, TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
                .setInputData(workDataOf(KEY_WORK_MODE to MODE_AUTO_DOWNLOAD))
                .addTag(UNIQUE_AUTO_WORK_NAME)
                .build()
        }

        fun ensureLyricsAutoWork(
            context: Context,
            enabled: Boolean,
            wifiOnly: Boolean,
            chargingAndIdleOnly: Boolean = true,
            updatePolicy: Boolean = false
        ) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                runCatching { wm.cancelUniqueWork(UNIQUE_AUTO_WORK_NAME) }
                return
            }
            val request = buildPeriodicAutoDownloadRequest(
                wifiOnly = wifiOnly,
                chargingAndIdleOnly = chargingAndIdleOnly
            )
            wm.enqueueUniquePeriodicWork(
                UNIQUE_AUTO_WORK_NAME,
                if (updatePolicy) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun cancelWork(context: Context) {
            isExplicitUserCancel = true
            runCatching {
                WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
            }
            runCatching {
                NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_PROGRESS)
            }
        }
    }
}

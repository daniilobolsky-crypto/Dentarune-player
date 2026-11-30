package com.dentarune.player.data.cloud

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.dentarune.player.data.model.Album
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.data.model.computeCanonicalAlbumId
import com.dentarune.player.data.model.displayTitleWithoutTypeSuffix
import com.dentarune.player.data.model.extractReleaseTypeBadge
import com.dentarune.player.data.model.normalizeForSingleComparison
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

data class GoogleDriveAccountState(
    val isConnected: Boolean = false,
    val email: String? = null,
    val displayName: String? = null,
    val avatarUrl: String? = null,
    val hasRefreshToken: Boolean = false
)

data class GoogleDriveRemoteFile(
    val id: String,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String,
    val folderId: String,
    val folderName: String,
    val modifiedTime: String = "",
    val artistName: String = ""
)

data class GoogleDriveRemoteFolder(
    val id: String,
    val name: String,
    val files: List<GoogleDriveRemoteFile> = emptyList(),
    val artistName: String = "",
    val isSingle: Boolean = false
)

data class DriveSyncResult(
    val uploadedCount: Int,
    val skippedCount: Int,
    val failedCount: Int,
    val syncedFoldersCount: Int
)

data class GoogleDriveSyncProgress(
    val isSyncing: Boolean = false,
    val uploadedCount: Int = 0,
    val totalToUpload: Int = 0,
    val skippedCount: Int = 0,
    val currentFolderName: String = "",
    val currentFileName: String = "",
    val lastCompletedSummary: DriveSyncResult? = null
)

data class DriveDownloadProgress(
    val isDownloading: Boolean = false,
    val downloadedCount: Int = 0,
    val totalCount: Int = 0,
    val currentFileName: String = ""
)

data class DownloadedDriveFileResult(
    val filePath: String?,
    val contentUri: String?,
    val folderPath: String?,
    val displayName: String,
    val mimeType: String
)

class GoogleDriveSyncManager(
    context: Context,
    private val httpClient: OkHttpClient = defaultOkHttpClient(),
    private val driveApiBaseUrl: String = DEFAULT_DRIVE_API_BASE_URL,
    private val driveUploadBaseUrl: String = DEFAULT_DRIVE_UPLOAD_BASE_URL,
    private val oauthUserInfoUrl: String = DEFAULT_OAUTH_USERINFO_URL
) {
    private val appContext = context.applicationContext
    private val authPrefs = appContext.getSharedPreferences(PREFS_DRIVE_AUTH, Context.MODE_PRIVATE)
    private val selectedAlbumsPrefs =
        appContext.getSharedPreferences(PREFS_DRIVE_SELECTED_ALBUMS, Context.MODE_PRIVATE)

    private val _accountState = MutableStateFlow(loadAccountStateFromPrefs())
    val accountState: StateFlow<GoogleDriveAccountState> = _accountState.asStateFlow()

    private val _selectedAlbumIds = MutableStateFlow(loadSelectedAlbumsFromPrefs())
    val selectedAlbumIds: StateFlow<Set<Long>> = _selectedAlbumIds.asStateFlow()

    private val driveFolderIdCache = ConcurrentHashMap<String, String>()

    private val isSyncRunning = AtomicBoolean(false)
    private val _syncProgress = MutableStateFlow(GoogleDriveSyncProgress())
    val syncProgress: StateFlow<GoogleDriveSyncProgress> = _syncProgress.asStateFlow()

    private val _cloudFolders = MutableStateFlow<List<GoogleDriveRemoteFolder>>(emptyList())
    val cloudFolders: StateFlow<List<GoogleDriveRemoteFolder>> = _cloudFolders.asStateFlow()

    private val _downloadProgress = MutableStateFlow(DriveDownloadProgress())
    val downloadProgress: StateFlow<DriveDownloadProgress> = _downloadProgress.asStateFlow()

    private val _isRefreshingCloud = MutableStateFlow(false)
    val isRefreshingCloud: StateFlow<Boolean> = _isRefreshingCloud.asStateFlow()

    private fun loadAccountStateFromPrefs(): GoogleDriveAccountState {
        val token = authPrefs.getString(KEY_ACCESS_TOKEN, null)?.trim().orEmpty()
        val refreshToken = authPrefs.getString(KEY_REFRESH_TOKEN, null)?.trim().orEmpty()
        val email = authPrefs.getString(KEY_EMAIL, null)?.takeIf { it.isNotBlank() }
        val displayName = authPrefs.getString(KEY_DISPLAY_NAME, null)?.takeIf { it.isNotBlank() }
        val avatarUrl = authPrefs.getString(KEY_AVATAR_URL, null)?.takeIf { it.isNotBlank() }
        return GoogleDriveAccountState(
            isConnected = token.isNotEmpty() || refreshToken.isNotEmpty(),
            email = email,
            displayName = displayName,
            avatarUrl = avatarUrl,
            hasRefreshToken = refreshToken.isNotEmpty()
        )
    }

    private fun loadSelectedAlbumsFromPrefs(): Set<Long> {
        return selectedAlbumsPrefs.getStringSet(KEY_SELECTED_ALBUM_IDS, emptySet())
            ?.mapNotNullTo(HashSet()) { it.toLongOrNull() }
            ?: emptySet()
    }

    fun setAlbumSelectedForSync(albumId: Long, selected: Boolean) {
        val next = _selectedAlbumIds.value.toMutableSet()
        if (selected) {
            next.add(albumId)
        } else {
            next.remove(albumId)
        }
        persistSelectedAlbums(next)
    }

    fun toggleAlbumSelectedForSync(albumId: Long) {
        setAlbumSelectedForSync(albumId, albumId !in _selectedAlbumIds.value)
    }

    fun setAllAlbumsSelectedForSync(albumIds: Collection<Long>, selected: Boolean) {
        val next = _selectedAlbumIds.value.toMutableSet()
        if (selected) {
            next.addAll(albumIds)
        } else {
            next.removeAll(albumIds.toSet())
        }
        persistSelectedAlbums(next)
    }

    private fun persistSelectedAlbums(ids: Set<Long>) {
        val immutable = ids.toSet()
        val asStrings = immutable.mapTo(HashSet(immutable.size)) { it.toString() }
        selectedAlbumsPrefs.edit()
            .putStringSet(KEY_SELECTED_ALBUM_IDS, asStrings)
            .apply()
        _selectedAlbumIds.value = immutable
    }

    suspend fun signInWithTokenOrCodeInput(rawInput: String): Result<GoogleDriveAccountState> {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Empty token"))
        }

        if (trimmed.contains("access_token=")) {
            val fragmentPart = trimmed.substringAfter("#", "")
            val queryPart = if (fragmentPart.contains("access_token=")) {
                fragmentPart
            } else {
                trimmed.substringBefore("#").substringAfter("?", trimmed)
            }
            val params = parseQueryParams(queryPart)
            val err = params["error"]
            if (!err.isNullOrBlank()) {
                return Result.failure(IllegalStateException("OAuth error: $err"))
            }
            val urlAccessToken = params["access_token"]
            if (!urlAccessToken.isNullOrBlank()) {
                return signInWithAccessToken(urlAccessToken)
            }
        }

        val cleanToken = trimmed
            .removePrefix("Bearer ")
            .removePrefix("bearer ")
            .trim()
        return signInWithAccessToken(cleanToken)
    }

    suspend fun signInWithAccessToken(accessToken: String): Result<GoogleDriveAccountState> =
        withContext(Dispatchers.IO) {
            val clean = accessToken.trim()
            if (clean.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Access token is empty"))
            }
            fetchUserInfoAndSaveTokens(
                accessToken = clean,
                refreshToken = null,
                expiresInSec = 3600L
            )
        }

    private suspend fun fetchUserInfoAndSaveTokens(
        accessToken: String,
        refreshToken: String?,
        expiresInSec: Long
    ): Result<GoogleDriveAccountState> = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(oauthUserInfoUrl)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        runCatching {
            httpClient.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("Google userinfo failed: HTTP ${resp.code}")
                }
                val json = JSONObject(bodyStr)
                val email = json.optString("email", "").trim().ifBlank { null }
                val name = json.optString("name", "").trim().ifBlank {
                    email?.substringBefore("@")
                }
                val picture = json.optString("picture", "").trim().ifBlank { null }
                val expiresAtMs = System.currentTimeMillis() + (expiresInSec.coerceAtLeast(60L) * 1000L)

                authPrefs.edit()
                    .putString(KEY_ACCESS_TOKEN, accessToken)
                    .putString(KEY_REFRESH_TOKEN, refreshToken)
                    .putLong(KEY_EXPIRES_AT_MS, expiresAtMs)
                    .putString(KEY_EMAIL, email)
                    .putString(KEY_DISPLAY_NAME, name)
                    .putString(KEY_AVATAR_URL, picture)
                    .apply()

                val updated = loadAccountStateFromPrefs()
                _accountState.value = updated
                updated
            }
        }
    }

    suspend fun refreshAccessTokenIfNeeded(force: Boolean = false): String? = withContext(Dispatchers.IO) {
        if (force) return@withContext null
        val token = authPrefs.getString(KEY_ACCESS_TOKEN, null)?.trim().takeIf { !it.isNullOrEmpty() } ?: return@withContext null
        val expiresAtMs = authPrefs.getLong(KEY_EXPIRES_AT_MS, 0L)
        if (expiresAtMs > 0L && System.currentTimeMillis() >= expiresAtMs) {
            return@withContext null
        }
        token
    }

    fun signOut() {
        driveFolderIdCache.clear()
        authPrefs.edit()
            .clear()
            .apply()
        _accountState.value = loadAccountStateFromPrefs()
        _cloudFolders.value = emptyList()
        _syncProgress.value = GoogleDriveSyncProgress()
        _downloadProgress.value = DriveDownloadProgress()
    }

    private suspend fun executeWithAuthRetry(buildRequest: (String) -> Request): okhttp3.Response? {
        val token = refreshAccessTokenIfNeeded() ?: return null
        val firstResp = httpClient.newCall(buildRequest(token)).execute()
        if (firstResp.code != 401) {
            return firstResp
        }
        val refreshed = refreshAccessTokenIfNeeded(force = true)
        if (refreshed.isNullOrBlank() || refreshed == token) {
            return firstResp
        }
        firstResp.close()
        return httpClient.newCall(buildRequest(refreshed)).execute()
    }

    suspend fun findOrCreateRootMusicFolder(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cachedRootId = authPrefs.getString(KEY_ROOT_FOLDER_ID, null)?.trim().orEmpty()
            if (cachedRootId.isNotEmpty() && verifyDriveFolderExists(cachedRootId)) {
                return@runCatching cachedRootId
            }

            val query = "mimeType = 'application/vnd.google-apps.folder' and name = '${escapeDriveQuery(ROOT_DRIVE_FOLDER_NAME)}' and trashed = false"
            val existing = queryDriveFiles(query).firstOrNull()
            val resolvedId = if (existing != null) {
                existing.optString("id")
            } else {
                createDriveFolder(ROOT_DRIVE_FOLDER_NAME, parentId = null)
            }
            if (resolvedId.isBlank()) {
                error("Failed to create or locate root Drive folder")
            }
            authPrefs.edit().putString(KEY_ROOT_FOLDER_ID, resolvedId).apply()
            resolvedId
        }
    }

    private suspend fun verifyDriveFolderExists(folderId: String): Boolean {
        val url = "$driveApiBaseUrl/files/${URLEncoder.encode(folderId, "UTF-8")}?fields=id,trashed"
        val resp = executeWithAuthRetry { token ->
            Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .get()
                .build()
        } ?: return false
        return resp.use { r ->
            if (!r.isSuccessful) {
                false
            } else {
                val json = JSONObject(r.body?.string().orEmpty())
                !json.optBoolean("trashed", false) && json.optString("id").isNotBlank()
            }
        }
    }

    private fun buildFolderCacheKey(parentId: String, folderName: String): String {
        return "$parentId|${folderName.trim().lowercase(Locale.ROOT)}"
    }

    private fun cacheFolderId(parentId: String, folderName: String, folderId: String) {
        val cleanName = folderName.trim()
        val cleanId = folderId.trim()
        if (cleanName.isNotEmpty() && cleanId.isNotEmpty()) {
            driveFolderIdCache[buildFolderCacheKey(parentId, cleanName)] = cleanId
        }
    }

    private suspend fun prefetchSubfoldersToCache(parentId: String): List<JSONObject> {
        val query = "mimeType = '$MIME_DRIVE_FOLDER' and '${escapeDriveQuery(parentId)}' in parents and trashed = false"
        val folders = queryDriveFiles(query).filter { obj ->
            val mime = obj.optString("mimeType", "").trim()
            mime.isEmpty() || mime == MIME_DRIVE_FOLDER
        }
        for (obj in folders) {
            cacheFolderId(parentId, obj.optString("name", ""), obj.optString("id", ""))
        }
        return folders
    }

    private suspend fun findOrCreateCachedSubfolder(parentId: String, folderName: String): String {
        val cleanName = folderName.trim().ifBlank { "Music" }
        val cacheKey = buildFolderCacheKey(parentId, cleanName)
        driveFolderIdCache[cacheKey]?.let { cached ->
            if (cached.isNotBlank()) return cached
        }
        val resolved = findOrCreateSubfolder(parentId, cleanName)
        cacheFolderId(parentId, cleanName, resolved)
        return resolved
    }

    private suspend fun findOrCreateSubfolder(parentId: String, folderName: String): String {
        val cleanName = folderName.trim().ifBlank { "Music" }
        val query = "mimeType = 'application/vnd.google-apps.folder' and name = '${escapeDriveQuery(cleanName)}' and '${escapeDriveQuery(parentId)}' in parents and trashed = false"
        val existing = queryDriveFiles(query).firstOrNull()
        if (existing != null) {
            val existingId = existing.optString("id")
            if (existingId.isNotBlank()) {
                cacheFolderId(parentId, cleanName, existingId)
                return existingId
            }
        }
        val createdId = createDriveFolder(cleanName, parentId = parentId)
        cacheFolderId(parentId, cleanName, createdId)
        return createdId
    }

    private suspend fun createDriveFolder(name: String, parentId: String?): String {
        val payload = JSONObject().apply {
            put("name", name)
            put("mimeType", MIME_DRIVE_FOLDER)
            if (!parentId.isNullOrBlank()) {
                put("parents", JSONArray().put(parentId))
            }
        }.toString().toRequestBody(JSON_MEDIA_TYPE)

        val resp = executeWithAuthRetry { token ->
            Request.Builder()
                .url("$driveApiBaseUrl/files?fields=id,name")
                .header("Authorization", "Bearer $token")
                .post(payload)
                .build()
        } ?: error("Not signed in to Google Drive")

        return resp.use { r ->
            val bodyStr = r.body?.string().orEmpty()
            if (!r.isSuccessful) {
                error("Drive create folder failed: HTTP ${r.code}")
            }
            JSONObject(bodyStr).optString("id")
        }
    }

    private suspend fun queryDriveFiles(query: String): List<JSONObject> {
        val result = ArrayList<JSONObject>()
        var nextPageToken: String? = null
        var pageCount = 0
        do {
            pageCount++
            val url = buildString {
                append(driveApiBaseUrl)
                append("/files?q=").append(URLEncoder.encode(query, "UTF-8"))
                append("&fields=").append(URLEncoder.encode("nextPageToken,files(id,name,size,mimeType,modifiedTime)", "UTF-8"))
                append("&pageSize=200")
                if (!nextPageToken.isNullOrBlank()) {
                    append("&pageToken=").append(URLEncoder.encode(nextPageToken, "UTF-8"))
                }
            }
            val resp = executeWithAuthRetry { token ->
                Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $token")
                    .get()
                    .build()
            } ?: error("Not signed in to Google Drive")

            resp.use { r ->
                val bodyStr = r.body?.string().orEmpty()
                if (!r.isSuccessful) {
                    error("Drive files query failed: HTTP ${r.code}")
                }
                val json = JSONObject(bodyStr)
                val filesArr = json.optJSONArray("files") ?: JSONArray()
                for (i in 0 until filesArr.length()) {
                    filesArr.optJSONObject(i)?.let { result.add(it) }
                }
                nextPageToken = json.optString("nextPageToken", "").trim().ifBlank { null }
            }
        } while (!nextPageToken.isNullOrBlank() && pageCount < 50)
        return result
    }

    private suspend fun listFilesInRemoteFolder(
        folderId: String,
        folderName: String,
        artistName: String = ""
    ): List<GoogleDriveRemoteFile> {
        val query = "'${escapeDriveQuery(folderId)}' in parents and mimeType != '$MIME_DRIVE_FOLDER' and trashed = false"
        return queryDriveFiles(query).mapNotNull { obj ->
            val id = obj.optString("id", "").trim()
            val name = obj.optString("name", "").trim()
            val mimeType = obj.optString("mimeType", "").trim()
            if (id.isBlank() || name.isBlank() || mimeType == MIME_DRIVE_FOLDER) return@mapNotNull null
            val sizeBytes = obj.optString("size", "0").toLongOrNull() ?: obj.optLong("size", 0L)
            val modifiedTime = obj.optString("modifiedTime", "")
            GoogleDriveRemoteFile(
                id = id,
                name = name,
                sizeBytes = sizeBytes,
                mimeType = mimeType,
                folderId = folderId,
                folderName = folderName,
                modifiedTime = modifiedTime,
                artistName = artistName
            )
        }.sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    suspend fun syncSelectedAlbums(
        selectedAlbums: List<Album>,
        allTracks: List<AudioTrack>
    ): Result<DriveSyncResult> = withContext(Dispatchers.IO) {
        if (selectedAlbums.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("No releases selected for sync"))
        }
        if (!isSyncRunning.compareAndSet(false, true)) {
            return@withContext Result.failure(IllegalStateException("Sync already in progress"))
        }
        try {

        val selectedById = selectedAlbums.associateBy { it.id }
        val selectedByCanonicalTitle = selectedAlbums.associateBy { computeCanonicalAlbumId(it.title) }

        val grouped = LinkedHashMap<String, LinkedHashMap<String, MutableList<AudioTrack>>>()
        for (track in allTracks) {
            val matchedAlbum = selectedById[track.albumId]
                ?: selectedById[computeCanonicalAlbumId(track.album)]
                ?: selectedByCanonicalTitle[computeCanonicalAlbumId(track.album)]
                ?: continue
            val (artistFolder, releaseFolder) = resolveDriveArtistAndReleaseFolderNames(matchedAlbum, track)
            val artistReleases = grouped.getOrPut(artistFolder) { LinkedHashMap() }
            artistReleases.getOrPut(releaseFolder) { ArrayList() }.add(track)
        }

        val firstDisplayLabel = grouped.entries.firstOrNull()?.let { (artist, releases) ->
            val release = releases.keys.firstOrNull().orEmpty()
            if (release.isNotBlank()) "$artist / $release" else artist
        } ?: selectedAlbums.first().cleanDisplayTitle

        _syncProgress.value = GoogleDriveSyncProgress(
            isSyncing = true,
            uploadedCount = 0,
            totalToUpload = 0,
            skippedCount = 0,
            currentFolderName = firstDisplayLabel,
            currentFileName = ""
        )

        val result = runCatching {
            val rootFolderId = findOrCreateRootMusicFolder().getOrThrow()
            prefetchSubfoldersToCache(rootFolderId)

            data class PendingTrackUpload(
                val displayFolderLabel: String,
                val subfolderId: String,
                val fileName: String,
                val mimeType: String,
                val byteSize: Long,
                val track: AudioTrack
            )

            val pendingUploads = ArrayList<PendingTrackUpload>()
            var skippedCount = 0
            var syncedReleasesCount = 0
            val prefetchedArtistIds = HashSet<String>()

            for ((artistFolder, releasesMap) in grouped) {
                val artistFolderId = findOrCreateCachedSubfolder(rootFolderId, artistFolder)
                if (prefetchedArtistIds.add(artistFolderId)) {
                    prefetchSubfoldersToCache(artistFolderId)
                }

                for ((releaseFolder, tracks) in releasesMap) {
                    syncedReleasesCount++
                    val releaseFolderId = findOrCreateCachedSubfolder(artistFolderId, releaseFolder)
                    val remoteFiles = listFilesInRemoteFolder(releaseFolderId, releaseFolder, artistFolder)
                    val existingSignatures = remoteFiles.mapTo(HashSet()) { rf ->
                        "${rf.name.lowercase(Locale.ROOT)}|${rf.sizeBytes}"
                    }
                    val existingNamesOnly = remoteFiles.mapTo(HashSet()) { rf ->
                        rf.name.lowercase(Locale.ROOT)
                    }

                    for (track in tracks) {
                        val resolvedInfo = resolveLocalTrackSourceInfo(track) ?: continue
                        val sig = "${resolvedInfo.fileName.lowercase(Locale.ROOT)}|${resolvedInfo.sizeBytes}"
                        val alreadyExists = if (resolvedInfo.sizeBytes > 0L) {
                            sig in existingSignatures
                        } else {
                            resolvedInfo.fileName.lowercase(Locale.ROOT) in existingNamesOnly
                        }
                        if (alreadyExists) {
                            skippedCount++
                        } else {
                            pendingUploads.add(
                                PendingTrackUpload(
                                    displayFolderLabel = "$artistFolder / $releaseFolder",
                                    subfolderId = releaseFolderId,
                                    fileName = resolvedInfo.fileName,
                                    mimeType = resolvedInfo.mimeType,
                                    byteSize = resolvedInfo.sizeBytes,
                                    track = track
                                )
                            )
                        }
                    }
                }
            }

            val totalToUpload = pendingUploads.size
            var uploadedCount = 0
            var failedCount = 0

            _syncProgress.value = GoogleDriveSyncProgress(
                isSyncing = true,
                uploadedCount = 0,
                totalToUpload = totalToUpload,
                skippedCount = skippedCount,
                currentFolderName = pendingUploads.firstOrNull()?.displayFolderLabel.orEmpty(),
                currentFileName = pendingUploads.firstOrNull()?.fileName.orEmpty()
            )

            for (item in pendingUploads) {
                _syncProgress.value = GoogleDriveSyncProgress(
                    isSyncing = true,
                    uploadedCount = uploadedCount,
                    totalToUpload = totalToUpload,
                    skippedCount = skippedCount,
                    currentFolderName = item.displayFolderLabel,
                    currentFileName = item.fileName
                )
                val ok = uploadTrackMultipart(
                    subfolderId = item.subfolderId,
                    fileName = item.fileName,
                    mimeType = item.mimeType,
                    byteSize = item.byteSize,
                    openStream = { openLocalTrackInputStream(item.track) }
                )
                if (ok) {
                    uploadedCount++
                } else {
                    failedCount++
                }
                _syncProgress.value = GoogleDriveSyncProgress(
                    isSyncing = true,
                    uploadedCount = uploadedCount,
                    totalToUpload = totalToUpload,
                    skippedCount = skippedCount,
                    currentFolderName = item.displayFolderLabel,
                    currentFileName = item.fileName
                )
            }

            DriveSyncResult(
                uploadedCount = uploadedCount,
                skippedCount = skippedCount,
                failedCount = failedCount,
                syncedFoldersCount = syncedReleasesCount.coerceAtLeast(selectedAlbums.size)
            )
        }

        val completedSummary = result.getOrNull()
        _syncProgress.value = GoogleDriveSyncProgress(
            isSyncing = false,
            uploadedCount = completedSummary?.uploadedCount ?: 0,
            totalToUpload = (completedSummary?.uploadedCount ?: 0) + (completedSummary?.failedCount ?: 0),
            skippedCount = completedSummary?.skippedCount ?: 0,
            currentFolderName = "",
            currentFileName = "",
            lastCompletedSummary = completedSummary
        )
        result
        } finally {
            isSyncRunning.set(false)
        }
    }

    private suspend fun uploadTrackMultipart(
        subfolderId: String,
        fileName: String,
        mimeType: String,
        byteSize: Long,
        openStream: () -> InputStream?
    ): Boolean {
        val metadataJson = JSONObject().apply {
            put("name", fileName)
            put("parents", JSONArray().put(subfolderId))
        }.toString()

        val mediaType = runCatching { mimeType.toMediaType() }.getOrElse { "audio/mpeg".toMediaType() }
        val fileBody = object : RequestBody() {
            override fun contentType() = mediaType
            override fun contentLength(): Long = if (byteSize > 0L) byteSize else -1L
            override fun writeTo(sink: BufferedSink) {
                val input = openStream() ?: error("Cannot open audio track stream for $fileName")
                input.use { stream ->
                    sink.writeAll(stream.source())
                }
            }
        }

        val multipartBody = MultipartBody.Builder()
            .setType("multipart/related".toMediaType())
            .addPart(metadataJson.toRequestBody(JSON_MEDIA_TYPE))
            .addPart(fileBody)
            .build()

        val resp = executeWithAuthRetry { token ->
            Request.Builder()
                .url("$driveUploadBaseUrl/files?uploadType=multipart&fields=id,name,size")
                .header("Authorization", "Bearer $token")
                .post(multipartBody)
                .build()
        } ?: return false

        return resp.use { it.isSuccessful }
    }

    suspend fun refreshCloudLibrary(): Result<List<GoogleDriveRemoteFolder>> = withContext(Dispatchers.IO) {
        _isRefreshingCloud.value = true
        try {
            runCatching {
                val rootId = findOrCreateRootMusicFolder().getOrThrow()
                val level1Objs = prefetchSubfoldersToCache(rootId)
                val releases = ArrayList<GoogleDriveRemoteFolder>()

                for (artistObj in level1Objs) {
                    val level1Id = artistObj.optString("id", "").trim()
                    val level1Name = artistObj.optString("name", "").trim()
                    if (level1Id.isBlank() || level1Name.isBlank()) continue

                    val level2Objs = prefetchSubfoldersToCache(level1Id)
                    var addedSubfolderRelease = false

                    for (relObj in level2Objs) {
                        val relId = relObj.optString("id", "").trim()
                        val relName = relObj.optString("name", "").trim()
                        if (relId.isBlank() || relName.isBlank()) continue
                        addedSubfolderRelease = true
                        val files = listFilesInRemoteFolder(relId, relName, level1Name).filter { rf ->
                            rf.mimeType.startsWith("audio/", ignoreCase = true) ||
                                hasAudioFileExtension(rf.name)
                        }
                        val isSingle = relName.trim().endsWith(" - Single", ignoreCase = true) ||
                            relName.extractReleaseTypeBadge() == "S"
                        releases.add(
                            GoogleDriveRemoteFolder(
                                id = relId,
                                name = relName,
                                files = files,
                                artistName = level1Name,
                                isSingle = isSingle
                            )
                        )
                    }

                    val directFiles = listFilesInRemoteFolder(level1Id, level1Name, "").filter { rf ->
                        rf.mimeType.startsWith("audio/", ignoreCase = true) ||
                            hasAudioFileExtension(rf.name)
                    }
                    if (!addedSubfolderRelease || directFiles.isNotEmpty()) {
                        releases.add(
                            GoogleDriveRemoteFolder(
                                id = level1Id,
                                name = level1Name,
                                files = directFiles,
                                artistName = "",
                                isSingle = level1Name.extractReleaseTypeBadge() == "S"
                            )
                        )
                    }
                }

                val sorted = releases.sortedWith(
                    compareBy<GoogleDriveRemoteFolder>(
                        { it.artistName.lowercase(Locale.ROOT) },
                        { it.name.lowercase(Locale.ROOT) }
                    )
                )
                _cloudFolders.value = sorted
                sorted
            }
        } finally {
            _isRefreshingCloud.value = false
        }
    }

    suspend fun downloadRemoteFiles(
        files: List<GoogleDriveRemoteFile>,
        preferredSafTreeUri: String?
    ): Result<List<DownloadedDriveFileResult>> = withContext(Dispatchers.IO) {
        if (files.isEmpty()) return@withContext Result.success(emptyList())
        _downloadProgress.value = DriveDownloadProgress(
            isDownloading = true,
            downloadedCount = 0,
            totalCount = files.size,
            currentFileName = files.first().name
        )
        try {
            val savedResults = ArrayList<DownloadedDriveFileResult>(files.size)
            for ((idx, rf) in files.withIndex()) {
                _downloadProgress.value = DriveDownloadProgress(
                    isDownloading = true,
                    downloadedCount = idx,
                    totalCount = files.size,
                    currentFileName = rf.name
                )
                val singleResult = downloadSingleRemoteFileInternal(rf, preferredSafTreeUri).getOrNull()
                if (singleResult != null) {
                    savedResults.add(singleResult)
                }
            }
            if (savedResults.isEmpty()) {
                Result.failure(IllegalStateException("Failed to download files from Google Drive"))
            } else {
                Result.success(savedResults)
            }
        } finally {
            _downloadProgress.value = DriveDownloadProgress()
        }
    }

    private suspend fun downloadSingleRemoteFileInternal(
        remoteFile: GoogleDriveRemoteFile,
        preferredSafTreeUri: String?
    ): Result<DownloadedDriveFileResult> = runCatching {
        val downloadUrl = "$driveApiBaseUrl/files/${URLEncoder.encode(remoteFile.id, "UTF-8")}?alt=media"
        val resp = executeWithAuthRetry { token ->
            Request.Builder()
                .url(downloadUrl)
                .header("Authorization", "Bearer $token")
                .get()
                .build()
        } ?: error("Not signed in to Google Drive")

        resp.use { r ->
            if (!r.isSuccessful) {
                error("Download failed for ${remoteFile.name}: HTTP ${r.code}")
            }
            val bodyStream = r.body?.byteStream() ?: error("Empty response stream")
            val safeFileName = sanitizeFileName(remoteFile.name)
            val resolvedMime = remoteFile.mimeType.takeIf { it.startsWith("audio/") }
                ?: guessAudioMimeType(safeFileName)
            val safeArtistName = remoteFile.artistName.trim()
                .takeIf { it.isNotBlank() }
                ?.let { sanitizeDriveFolderName(it, "Unknown Artist") }
            val safeFolderName = sanitizeDriveFolderName(remoteFile.folderName, "Music")

            val tempFile = java.io.File.createTempFile("gdrive_dl_", ".tmp", appContext.cacheDir)
            try {
                tempFile.outputStream().use { out ->
                    bodyStream.copyTo(out)
                }
                val safTree = preferredSafTreeUri?.takeIf { hasValidPersistedSafTreePermission(it) }
                if (safTree != null) {
                    val savedSaf = tempFile.inputStream().use { fis ->
                        saveStreamToSafTree(
                            treeUriString = safTree,
                            artistSubfolderName = safeArtistName,
                            releaseSubfolderName = safeFolderName,
                            fileName = safeFileName,
                            mimeType = resolvedMime,
                            inputStream = fis
                        )
                    }
                    if (savedSaf != null) {
                        return@runCatching savedSaf
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val mediaStoreSaved = tempFile.inputStream().use { fis ->
                        saveStreamViaMediaStore(
                            artistSubfolderName = safeArtistName,
                            releaseSubfolderName = safeFolderName,
                            fileName = safeFileName,
                            mimeType = resolvedMime,
                            inputStream = fis
                        )
                    }
                    if (mediaStoreSaved != null) {
                        return@runCatching mediaStoreSaved
                    }
                }
                tempFile.inputStream().use { fis ->
                    saveStreamToPublicMusicFile(
                        artistSubfolderName = safeArtistName,
                        releaseSubfolderName = safeFolderName,
                        fileName = safeFileName,
                        mimeType = resolvedMime,
                        inputStream = fis
                    )
                }
            } finally {
                runCatching { tempFile.delete() }
            }
        }
    }

    private fun hasValidPersistedSafTreePermission(treeUriString: String?): Boolean {
        if (treeUriString.isNullOrBlank()) return false
        val targetUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return false
        return appContext.contentResolver.persistedUriPermissions.any { perm ->
            perm.uri == targetUri && perm.isWritePermission
        }
    }

    private fun saveStreamToSafTree(
        treeUriString: String,
        artistSubfolderName: String?,
        releaseSubfolderName: String,
        fileName: String,
        mimeType: String,
        inputStream: InputStream
    ): DownloadedDriveFileResult? {
        return runCatching {
            val treeUri = Uri.parse(treeUriString)
            val rootDoc = DocumentFile.fromTreeUri(appContext, treeUri) ?: return null
            if (!rootDoc.canWrite()) return null

            val parentDoc = if (!artistSubfolderName.isNullOrBlank()) {
                rootDoc.findFile(artistSubfolderName)?.takeIf { it.isDirectory }
                    ?: rootDoc.createDirectory(artistSubfolderName)
                    ?: rootDoc
            } else {
                rootDoc
            }

            val folderDoc = parentDoc.findFile(releaseSubfolderName)?.takeIf { it.isDirectory }
                ?: parentDoc.createDirectory(releaseSubfolderName)
                ?: parentDoc

            folderDoc.findFile(fileName)?.delete()
            val targetDoc = folderDoc.createFile(mimeType, fileName) ?: return null
            try {
                appContext.contentResolver.openOutputStream(targetDoc.uri)?.use { out ->
                    inputStream.copyTo(out)
                } ?: run {
                    runCatching { targetDoc.delete() }
                    return null
                }
            } catch (t: Throwable) {
                runCatching { targetDoc.delete() }
                throw t
            }

            DownloadedDriveFileResult(
                filePath = null,
                contentUri = targetDoc.uri.toString(),
                folderPath = null,
                displayName = fileName,
                mimeType = mimeType
            )
        }.getOrNull()
    }

    private fun saveStreamViaMediaStore(
        artistSubfolderName: String?,
        releaseSubfolderName: String,
        fileName: String,
        mimeType: String,
        inputStream: InputStream
    ): DownloadedDriveFileResult? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val resolver = appContext.contentResolver
            val relativePath = if (!artistSubfolderName.isNullOrBlank()) {
                "${Environment.DIRECTORY_MUSIC}/$LOCAL_SYNC_SUBDIR/$artistSubfolderName/$releaseSubfolderName"
            } else {
                "${Environment.DIRECTORY_MUSIC}/$LOCAL_SYNC_SUBDIR/$releaseSubfolderName"
            }
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
                put(MediaStore.Audio.Media.RELATIVE_PATH, relativePath)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: return null
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    inputStream.copyTo(out)
                } ?: run {
                    resolver.delete(uri, null, null)
                    return null
                }
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
            val publishValues = ContentValues().apply {
                put(MediaStore.Audio.Media.IS_PENDING, 0)
            }
            resolver.update(uri, publishValues, null, null)

            var resolvedDataPath: String? = null
            runCatching {
                resolver.query(uri, arrayOf(MediaStore.Audio.Media.DATA), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                        if (idx >= 0) resolvedDataPath = cursor.getString(idx)
                    }
                }
            }
            val folderPath = resolvedDataPath?.let { File(it).parent }
            DownloadedDriveFileResult(
                filePath = resolvedDataPath,
                contentUri = uri.toString(),
                folderPath = folderPath,
                displayName = fileName,
                mimeType = mimeType
            )
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun saveStreamToPublicMusicFile(
        artistSubfolderName: String?,
        releaseSubfolderName: String,
        fileName: String,
        mimeType: String,
        inputStream: InputStream
    ): DownloadedDriveFileResult {
        val baseMusic = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
            ?: File(appContext.filesDir, Environment.DIRECTORY_MUSIC)
        val syncRoot = File(baseMusic, LOCAL_SYNC_SUBDIR)
        val targetDir = if (!artistSubfolderName.isNullOrBlank()) {
            File(File(syncRoot, artistSubfolderName), releaseSubfolderName)
        } else {
            File(syncRoot, releaseSubfolderName)
        }
        if (!targetDir.exists()) {
            targetDir.mkdirs()
        }
        val destFile = File(targetDir, fileName)
        try {
            destFile.outputStream().use { out ->
                inputStream.copyTo(out)
            }
        } catch (t: Throwable) {
            runCatching { destFile.delete() }
            throw t
        }
        return DownloadedDriveFileResult(
            filePath = destFile.absolutePath,
            contentUri = Uri.fromFile(destFile).toString(),
            folderPath = targetDir.absolutePath,
            displayName = fileName,
            mimeType = mimeType
        )
    }

    private data class LocalTrackSourceInfo(
        val fileName: String,
        val sizeBytes: Long,
        val mimeType: String
    )

    private fun resolveLocalTrackSourceInfo(track: AudioTrack): LocalTrackSourceInfo? {
        if (track.filePath.isNotBlank()) {
            val f = File(track.filePath)
            if (f.exists() && f.isFile && f.canRead()) {
                return LocalTrackSourceInfo(
                    fileName = f.name,
                    sizeBytes = f.length(),
                    mimeType = guessAudioMimeType(f.name)
                )
            }
        }
        if (track.contentUri.isNotBlank()) {
            val uri = runCatching { Uri.parse(track.contentUri) }.getOrNull() ?: return null
            var name: String? = null
            var size = 0L
            runCatching {
                appContext.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { c ->
                    if (c.moveToFirst()) {
                        val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                        if (nIdx >= 0) name = c.getString(nIdx)
                        if (sIdx >= 0) size = c.getLong(sIdx)
                    }
                }
            }
            val fallbackName = name?.takeIf { it.isNotBlank() }
                ?: "${sanitizeFileName(track.displayTitle.ifBlank { "track_${track.id}" })}.mp3"
            val mime = appContext.contentResolver.getType(uri)?.takeIf { it.startsWith("audio/") }
                ?: guessAudioMimeType(fallbackName)
            return LocalTrackSourceInfo(
                fileName = fallbackName,
                sizeBytes = size,
                mimeType = mime
            )
        }
        return null
    }

    private fun openLocalTrackInputStream(track: AudioTrack): InputStream? {
        if (track.filePath.isNotBlank()) {
            val f = File(track.filePath)
            if (f.exists() && f.isFile && f.canRead()) {
                return runCatching { FileInputStream(f) }.getOrNull()
            }
        }
        if (track.contentUri.isNotBlank()) {
            val uri = runCatching { Uri.parse(track.contentUri) }.getOrNull() ?: return null
            return runCatching { appContext.contentResolver.openInputStream(uri) }.getOrNull()
        }
        return null
    }

    private fun escapeDriveQuery(raw: String): String {
        return raw.replace("\\", "\\\\").replace("'", "\\'")
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[\\\\/:*?\"<>|]+"), "_")
        return cleaned.ifBlank { "audio_track" }
    }

    private fun hasAudioFileExtension(fileName: String): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return ext in AUDIO_EXTENSIONS
    }

    private fun guessAudioMimeType(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
            "mp3" -> "audio/mpeg"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "ogg", "opus" -> "audio/ogg"
            "m4a", "aac" -> "audio/mp4"
            "wma" -> "audio/x-ms-wma"
            "alac" -> "audio/alac"
            else -> "audio/mpeg"
        }
    }

    private fun parseQueryParams(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        query.split('&').forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val key = runCatching { URLDecoder.decode(pair.substring(0, idx), "UTF-8") }
                    .getOrElse { pair.substring(0, idx) }
                val value = runCatching { URLDecoder.decode(pair.substring(idx + 1), "UTF-8") }
                    .getOrElse { pair.substring(idx + 1) }
                out[key] = value
            }
        }
        return out
    }

    companion object {
        const val PREFS_DRIVE_AUTH = "google_drive_auth_v1"
        const val PREFS_DRIVE_SELECTED_ALBUMS = "drive_sync_selected_albums_v1"
        const val ROOT_DRIVE_FOLDER_NAME = "Dentarune Music"
        const val LOCAL_SYNC_SUBDIR = "DentaruneSync"

        private const val DEFAULT_DRIVE_API_BASE_URL = "https://www.googleapis.com/drive/v3"
        private const val DEFAULT_DRIVE_UPLOAD_BASE_URL = "https://www.googleapis.com/upload/drive/v3"
        private const val DEFAULT_OAUTH_USERINFO_URL = "https://www.googleapis.com/oauth2/v3/userinfo"
        private const val MIME_DRIVE_FOLDER = "application/vnd.google-apps.folder"

        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_EXPIRES_AT_MS = "expires_at_ms"
        private const val KEY_EMAIL = "email"
        private const val KEY_DISPLAY_NAME = "display_name"
        private const val KEY_AVATAR_URL = "avatar_url"
        private const val KEY_ROOT_FOLDER_ID = "root_folder_id"
        private const val KEY_SELECTED_ALBUM_IDS = "selected_album_ids"

        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val AUDIO_EXTENSIONS = setOf(
            "mp3", "flac", "wav", "ogg", "opus", "m4a", "aac", "wma", "alac", "aiff", "mid"
        )
        private val ARTIST_FOLDER_SPLIT_REGEX = Regex(
            """(?:\s+(?:feat\.?|ft\.?|featuring|with|vs\.?)\s+|[,;/&×、])""",
            RegexOption.IGNORE_CASE
        )
        private val TITLE_FEAT_EXTRACT_REGEX = Regex(
            """[\(\[]\s*(?:feat\.?|ft\.?|featuring)\s+([^\)\]]+)[\)\]]""",
            RegexOption.IGNORE_CASE
        )
        private val SINGLE_SUFFIX_STRIP_REGEX = Regex(
            """(?:\s*[-–—]\s*Single|\s*\(Single\))\s*$""",
            RegexOption.IGNORE_CASE
        )

        fun extractAllArtists(rawArtist: String, rawTitle: String = ""): List<String> {
            val out = LinkedHashMap<String, String>()
            fun addCandidate(token: String) {
                val trimmed = token.trim()
                if (trimmed.isEmpty()) return
                val lower = trimmed.lowercase(Locale.ROOT)
                if (lower == "<unknown>" || lower == "unknown" || lower == "unknown artist") return
                if (!out.containsKey(lower)) {
                    out[lower] = trimmed
                }
            }
            if (rawArtist.isNotBlank()) {
                rawArtist.split(ARTIST_FOLDER_SPLIT_REGEX).forEach(::addCandidate)
            }
            if (rawTitle.isNotBlank()) {
                TITLE_FEAT_EXTRACT_REGEX.findAll(rawTitle).forEach { match ->
                    match.groupValues.getOrNull(1)?.split(ARTIST_FOLDER_SPLIT_REGEX)?.forEach(::addCandidate)
                }
            }
            return out.values.toList()
        }

        fun sanitizeDriveFolderName(raw: String, fallback: String): String {
            val cleaned = raw.trim()
                .replace(Regex("[\\\\/:*?\"<>|]+"), "_")
                .replace(Regex("\\s+"), " ")
                .trim()
                .trim('.')
            return cleaned.ifBlank { fallback }
        }

        fun resolveDriveArtistAndReleaseFolderNames(album: Album?, track: AudioTrack): Pair<String, String> {
            val albumArtistCandidate = album?.artist?.trim()
                ?.takeIf {
                    it.isNotEmpty() &&
                        !it.equals("<unknown>", ignoreCase = true) &&
                        !it.equals("Unknown Artist", ignoreCase = true)
                }
            val trackArtistCandidate = track.displayArtist.trim()
                .takeIf {
                    it.isNotEmpty() &&
                        !it.equals("<unknown>", ignoreCase = true) &&
                        !it.equals("Unknown Artist", ignoreCase = true)
                }
            val rawArtistSource = albumArtistCandidate ?: trackArtistCandidate.orEmpty()
            val firstArtist = extractAllArtists(rawArtistSource, track.displayTitle).firstOrNull()
                ?: rawArtistSource
                    .split(',', ';', '/', '&')
                    .firstOrNull()
                    ?.trim()
                    ?.takeIf {
                        it.isNotEmpty() &&
                            !it.equals("<unknown>", ignoreCase = true) &&
                            !it.equals("Unknown Artist", ignoreCase = true)
                    }
                ?: "Unknown Artist"
            val artistFolderName = sanitizeDriveFolderName(firstArtist, "Unknown Artist")

            val expectedSingleTitle = "${normalizeForSingleComparison(track.title)} - single"
            val isSingleRelease = (album?.isSingle == true) ||
                track.album.extractReleaseTypeBadge() == "S" ||
                (track.album.isNotBlank() && normalizeForSingleComparison(track.album) == expectedSingleTitle) ||
                (track.album.isNotBlank() &&
                    normalizeForSingleComparison(track.album) == normalizeForSingleComparison(track.title) &&
                    track.tagTrackNumber == 1 &&
                    track.tagTrackTotal == 1)

            val releaseFolderName = if (isSingleRelease) {
                val baseSongSource = track.title.trim()
                    .takeIf { it.isNotEmpty() && !it.equals("Unknown Track", ignoreCase = true) }
                    ?: album?.cleanDisplayTitle?.takeIf {
                        it.isNotBlank() && !it.equals("Unknown Album", ignoreCase = true)
                    }
                    ?: track.displayTitle
                val cleanSongName = baseSongSource
                    .displayTitleWithoutTypeSuffix()
                    .replace(SINGLE_SUFFIX_STRIP_REGEX, "")
                    .trim()
                    .ifBlank { "Unknown Track" }
                sanitizeDriveFolderName("$cleanSongName - Single", "Unknown Track - Single")
            } else {
                val albumTitleSource = album?.cleanDisplayTitle
                    ?.takeIf { it.isNotBlank() && !it.equals("Unknown Album", ignoreCase = true) }
                    ?: track.album.trim()
                        .takeIf { it.isNotEmpty() && !it.equals("<unknown>", ignoreCase = true) }
                        ?.displayTitleWithoutTypeSuffix()
                    ?: track.displayAlbum.displayTitleWithoutTypeSuffix()
                sanitizeDriveFolderName(albumTitleSource, "Unknown Album")
            }

            return artistFolderName to releaseFolderName
        }

        private fun defaultOkHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .build()
        }
    }
}

package com.dentarune.player.ui.components

import android.app.Activity
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forward5
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay5
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.data.model.MIN_LYRIC_GAP_DURATION_MS
import com.dentarune.player.data.model.TimedLyric
import com.dentarune.player.ui.i18n.LocalAppStrings
import com.dentarune.player.ui.theme.AppTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private val SyncDraftLineListSaver: Saver<List<SyncDraftLine>, String> = Saver(
    save = { list ->
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("text", item.text)
                if (item.timeMs != null) put("timeMs", item.timeMs)
                if (item.explicitEndMs != null) put("explicitEndMs", item.explicitEndMs)
                val words = item.words
                if (!words.isNullOrEmpty()) {
                    val wArr = JSONArray()
                    words.forEach { w ->
                        wArr.put(JSONObject().apply {
                            put("startMs", w.startMs)
                            put("endMs", w.endMs)
                            put("text", w.text)
                        })
                    }
                    put("words", wArr)
                }
            })
        }
        arr.toString()
    },
    restore = { jsonStr ->
        runCatching {
            val arr = JSONArray(jsonStr)
            val list = ArrayList<SyncDraftLine>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val wArr = obj.optJSONArray("words")
                val words = if (wArr != null && wArr.length() > 0) {
                    val wl = ArrayList<com.dentarune.player.data.model.TimedWord>(wArr.length())
                    for (j in 0 until wArr.length()) {
                        val wObj = wArr.getJSONObject(j)
                        wl.add(
                            com.dentarune.player.data.model.TimedWord(
                                startMs = wObj.optLong("startMs", 0L),
                                endMs = wObj.optLong("endMs", 0L),
                                text = wObj.optString("text", "")
                            )
                        )
                    }
                    wl
                } else null
                list.add(
                    SyncDraftLine(
                        id = obj.optString("id", "sync_$i"),
                        text = obj.optString("text", ""),
                        timeMs = if (obj.has("timeMs")) obj.optLong("timeMs") else null,
                        explicitEndMs = if (obj.has("explicitEndMs")) obj.optLong("explicitEndMs") else null,
                        words = words
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LyricsSyncEditorScreen(
    track: AudioTrack,
    initialLyrics: List<TimedLyric>,
    initialIsSynced: Boolean,
    initialMode: LyricsSyncEditorMode,
    isPlaying: Boolean,
    positionMsProvider: () -> Long,
    glowColor: Color,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onSaveSync: (List<TimedLyric>) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val context = LocalContext.current
    val readableGlow = palette.readableAccent(glowColor)
    val onReadableGlow = if (com.dentarune.player.ui.theme.calculateWcagContrast(Color.Black, readableGlow) >= 4.5) {
        Color.Black
    } else {
        Color.White
    }
    val latestOnSetPlaybackSpeed by rememberUpdatedState(onSetPlaybackSpeed)

    DisposableEffect(view) {
        view.keepScreenOn = true
        val window = (view.context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            view.keepScreenOn = false
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            latestOnSetPlaybackSpeed(1.0f)
        }
    }

    var currentMode by rememberSaveable(track.id) { mutableStateOf(initialMode) }
    var draftLines by rememberSaveable(track.id, stateSaver = SyncDraftLineListSaver) {
        mutableStateOf(
            LyricsSyncEditorEngine.buildInitialDraftLines(
                lyrics = initialLyrics,
                isSynced = initialIsSynced
            )
        )
    }
    var hasModified by rememberSaveable(track.id) { mutableStateOf(false) }
    var currentMarkupIndex by rememberSaveable(track.id) {
        mutableIntStateOf(
            if (initialMode == LyricsSyncEditorMode.MARKUP) 0 else draftLines.size
        )
    }
    var globalOffsetSec by rememberSaveable(track.id) { mutableFloatStateOf(0f) }
    var reactionCompensationMs by rememberSaveable(track.id) {
        mutableLongStateOf(LyricsSyncEditorEngine.DEFAULT_REACTION_COMPENSATION_MS)
    }
    var volumeDownAsTap by rememberSaveable(track.id) { mutableStateOf(false) }
    var playbackSpeed by rememberSaveable(track.id) { mutableFloatStateOf(1.0f) }
    var showSettingsPanel by rememberSaveable(track.id) { mutableStateOf(false) }
    var showUnsavedExitDialog by rememberSaveable(track.id) { mutableStateOf(false) }
    var hasShownWordDroppedToast by rememberSaveable(track.id) { mutableStateOf(false) }

    var editingTimeLineIndex by remember { mutableStateOf<Int?>(null) }
    var editingTimeInputText by remember { mutableStateOf("") }

    var editingTextLineIndex by remember { mutableStateOf<Int?>(null) }
    var editingLineTextValue by remember { mutableStateOf("") }

    var addingAfterLineIndex by remember { mutableStateOf<Int?>(null) }
    var addingLineTextValue by remember { mutableStateOf("") }

    var editingPauseAfterLineIndex by remember { mutableStateOf<Int?>(null) }
    var editingPauseStartInput by remember { mutableStateOf("") }
    var editingPauseEndInput by remember { mutableStateOf("") }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val validationReport by remember(draftLines, track.durationMs) {
        derivedStateOf {
            LyricsSyncEditorEngine.validateAndFixDraftLines(draftLines, track.durationMs)
        }
    }

    fun notifyWordDroppedOnceIfNeeded(line: SyncDraftLine) {
        if (!line.words.isNullOrEmpty() && !hasShownWordDroppedToast) {
            hasShownWordDroppedToast = true
            android.widget.Toast.makeText(
                context,
                strings.syncWordTimingDroppedNotice,
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun applyValidationIfNeeded(linesToValidate: List<SyncDraftLine>): List<SyncDraftLine> {
        val report = LyricsSyncEditorEngine.validateAndFixDraftLines(linesToValidate, track.durationMs)
        if (report.autoFixedMonotonicCount > 0) {
            android.widget.Toast.makeText(
                context,
                strings.syncValidationAutoFixedToast,
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
        return report.correctedLines
    }

    fun handleTapAction() {
        val idx = currentMarkupIndex
        if (idx !in draftLines.indices) return
        val targetLine = draftLines[idx]

        if (targetLine.timeMs == null) {

            val rawPos = positionMsProvider().coerceAtLeast(0L)
            val stampedStart = LyricsSyncEditorEngine.computeTapStartMs(rawPos, reactionCompensationMs)
            val prevLine = if (idx > 0) draftLines.getOrNull(idx - 1) else null
            val prevAnchor = prevLine?.explicitEndMs ?: prevLine?.timeMs

            val monotonicStart = if (prevAnchor != null && stampedStart < prevAnchor) {
                prevAnchor + 10L
            } else {
                stampedStart
            }

            notifyWordDroppedOnceIfNeeded(targetLine)

            val updated = draftLines.toMutableList()
            updated[idx] = targetLine.copy(
                timeMs = monotonicStart,
                explicitEndMs = null,
                words = null
            )
            draftLines = updated
            hasModified = true
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        } else {

            val lineStart = targetLine.timeMs
            val rawEnd = positionMsProvider().coerceAtLeast(lineStart + 250L)
            val updated = draftLines.toMutableList()
            updated[idx] = targetLine.copy(explicitEndMs = rawEnd)
            draftLines = updated
            hasModified = true
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

            val nextIdx = idx + 1
            currentMarkupIndex = nextIdx
            if (nextIdx >= draftLines.size) {
                draftLines = applyValidationIfNeeded(draftLines)
                currentMode = LyricsSyncEditorMode.REVIEW
            }
        }
    }

    fun handleUndoLastStamp() {
        val curIdx = currentMarkupIndex
        val curLine = draftLines.getOrNull(curIdx)
        if (curIdx in draftLines.indices && curLine != null && curLine.timeMs != null) {

            val stampedTime = curLine.timeMs
            val seekTarget = (stampedTime - 2_500L).coerceAtLeast(0L)
            val updated = draftLines.toMutableList()
            updated[curIdx] = curLine.copy(timeMs = null, explicitEndMs = null)
            draftLines = updated
            hasModified = true
            onSeekTo(seekTarget)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            return
        }

        val prevIdx = (curIdx - 1).coerceAtLeast(0)
        if (prevIdx !in draftLines.indices) return
        val prevLine = draftLines[prevIdx]
        val seekTarget = ((prevLine.timeMs ?: positionMsProvider()) - 2_500L).coerceAtLeast(0L)
        val updated = draftLines.toMutableList()
        updated[prevIdx] = prevLine.copy(timeMs = null, explicitEndMs = null)
        draftLines = updated
        currentMarkupIndex = prevIdx
        hasModified = true
        onSeekTo(seekTarget)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun handleJumpMarkupToLine(targetIdx: Int) {
        if (targetIdx !in draftLines.indices) return
        val prevLineTime = if (targetIdx > 0) draftLines.getOrNull(targetIdx - 1)?.timeMs else 0L
        val seekTarget = ((prevLineTime ?: 0L) - 2_000L).coerceAtLeast(0L)
        val updated = draftLines.mapIndexed { idx, item ->
            if (idx >= targetIdx) {
                notifyWordDroppedOnceIfNeeded(item)
                item.copy(timeMs = null, explicitEndMs = null, words = null)
            } else {
                item
            }
        }
        draftLines = updated
        currentMarkupIndex = targetIdx
        hasModified = true
        onSeekTo(seekTarget)
    }

    fun handleSaveAndClose() {
        val offsetMs = (globalOffsetSec * 1_000f).roundToLong()
        val finalTimed = LyricsSyncEditorEngine.toTimedLyrics(draftLines, offsetMs)
        onSetPlaybackSpeed(1.0f)
        onSaveSync(finalTimed)
    }

    fun requestExit() {
        if (hasModified || kotlin.math.abs(globalOffsetSec) > 0.001f) {
            showUnsavedExitDialog = true
        } else {
            onSetPlaybackSpeed(1.0f)
            onDismiss()
        }
    }

    val currentHandleTap by rememberUpdatedState(::handleTapAction)

    Dialog(
        onDismissRequest = { requestExit() },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(enabled = true) {
            requestExit()
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .focusRequester(focusRequester)
                .onPreviewKeyEvent { keyEvent ->
                    if (volumeDownAsTap &&
                        currentMode == LyricsSyncEditorMode.MARKUP &&
                        keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
                    ) {
                        if (keyEvent.type == KeyEventType.KeyDown && keyEvent.nativeKeyEvent.repeatCount == 0) {
                            currentHandleTap()
                        }
                        true
                    } else {
                        false
                    }
                }
                .testTag("lyrics_sync_editor_screen")
        ) {
            val isTwoPane = maxWidth >= 840.dp

            Column(modifier = Modifier.fillMaxSize()) {

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { requestExit() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("lyrics_sync_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.closeAction,
                            tint = palette.textPrimary
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = strings.syncEditorTitle,
                            color = palette.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${track.displayTitle} • ${strings.formatLinesCount(draftLines.size)}",
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = { handleSaveAndClose() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = readableGlow,
                            contentColor = onReadableGlow
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("lyrics_sync_save_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = strings.syncExitSaveAction,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.syncExitSaveAction,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.cardElevated)
                        .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val markupSelected = currentMode == LyricsSyncEditorMode.MARKUP
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (markupSelected) readableGlow.copy(alpha = 0.22f) else Color.Transparent)
                            .clickable {
                                if (currentMarkupIndex >= draftLines.size) {
                                    currentMarkupIndex = 0
                                }
                                currentMode = LyricsSyncEditorMode.MARKUP
                            }
                            .padding(vertical = 8.dp, horizontal = 12.dp)
                            .testTag("lyrics_sync_tab_markup"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.syncModeMarkupTab,
                            color = if (markupSelected) palette.textPrimary else palette.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = if (markupSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val reviewSelected = currentMode == LyricsSyncEditorMode.REVIEW
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (reviewSelected) readableGlow.copy(alpha = 0.22f) else Color.Transparent)
                            .clickable {
                                draftLines = applyValidationIfNeeded(draftLines)
                                currentMode = LyricsSyncEditorMode.REVIEW
                            }
                            .padding(vertical = 8.dp, horizontal = 12.dp)
                            .testTag("lyrics_sync_tab_review"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.syncModeReviewTab,
                            color = if (reviewSelected) palette.textPrimary else palette.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = if (reviewSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (currentMode == LyricsSyncEditorMode.MARKUP) {
                    MarkupModeBody(
                        isTwoPane = isTwoPane,
                        draftLines = draftLines,
                        currentMarkupIndex = currentMarkupIndex,
                        isPlaying = isPlaying,
                        playbackSpeed = playbackSpeed,
                        reactionCompensationMs = reactionCompensationMs,
                        volumeDownAsTap = volumeDownAsTap,
                        showSettingsPanel = showSettingsPanel,
                        readableGlow = readableGlow,
                        onTapAction = { handleTapAction() },
                        onUndoStamp = { handleUndoLastStamp() },
                        onJumpToLine = { handleJumpMarkupToLine(it) },
                        onSeekRelativeMs = { deltaMs ->
                            val target = (positionMsProvider() + deltaMs).coerceAtLeast(0L)
                            onSeekTo(target)
                        },
                        onTogglePlayPause = onTogglePlayPause,
                        onChangeSpeed = { newSpeed ->
                            playbackSpeed = newSpeed
                            onSetPlaybackSpeed(newSpeed)
                        },
                        onToggleSettingsPanel = { showSettingsPanel = !showSettingsPanel },
                        onChangeReactionCompensation = { reactionCompensationMs = it },
                        onChangeVolumeDownAsTap = { volumeDownAsTap = it },
                        onDoneToReview = {
                            draftLines = applyValidationIfNeeded(draftLines)
                            currentMode = LyricsSyncEditorMode.REVIEW
                        }
                    )
                } else {
                    ReviewModeBody(
                        isTwoPane = isTwoPane,
                        draftLines = draftLines,
                        validationReport = validationReport,
                        globalOffsetSec = globalOffsetSec,
                        isPlaying = isPlaying,
                        positionMsProvider = positionMsProvider,
                        readableGlow = readableGlow,
                        onChangeGlobalOffsetSec = { newSec ->
                            globalOffsetSec = newSec.coerceIn(-5.0f, 5.0f)
                            hasModified = true
                        },
                        onTapLinePreview = { idx ->
                            val line = draftLines.getOrNull(idx) ?: return@ReviewModeBody
                            val offsetMs = (globalOffsetSec * 1_000f).roundToLong()
                            val lineStart = (line.timeMs ?: 0L) + offsetMs
                            val seekTarget = (lineStart - 1_500L).coerceAtLeast(0L)
                            onSeekTo(seekTarget)
                            if (!isPlaying) {
                                onTogglePlayPause()
                            }
                        },
                        onAdjustLineTimeDelta = { idx, deltaMs ->
                            val line = draftLines.getOrNull(idx) ?: return@ReviewModeBody
                            notifyWordDroppedOnceIfNeeded(line)
                            val cur = line.timeMs ?: 0L
                            val nextStart = (cur + deltaMs).coerceAtLeast(0L)
                            val updated = draftLines.toMutableList()
                            updated[idx] = line.copy(
                                timeMs = nextStart,
                                explicitEndMs = line.explicitEndMs?.takeIf { it > nextStart },
                                words = null
                            )
                            draftLines = applyValidationIfNeeded(updated)
                            hasModified = true
                        },
                        onOpenManualTimeInput = { idx ->
                            val line = draftLines.getOrNull(idx) ?: return@ReviewModeBody
                            editingTimeLineIndex = idx
                            editingTimeInputText = LyricsSyncEditorEngine.formatTimestampMmSsCc(line.timeMs ?: 0L)
                        },
                        onInsertPauseAfterLine = { idx ->
                            val line = draftLines.getOrNull(idx) ?: return@ReviewModeBody
                            val startMs = line.timeMs ?: 0L
                            val nextLine = draftLines.getOrNull(idx + 1)
                            val nextStart = nextLine?.timeMs ?: (startMs + MIN_LYRIC_GAP_DURATION_MS + 3_000L)
                            val defaultPauseStart = (startMs + LyricsSyncEditorEngine.estimateLineDurationMs(line.text))
                                .coerceAtMost((nextStart - MIN_LYRIC_GAP_DURATION_MS).coerceAtLeast(startMs + 500L))
                            val ensuredNextStart = kotlin.math.max(nextStart, defaultPauseStart + MIN_LYRIC_GAP_DURATION_MS + 200L)
                            val updated = draftLines.toMutableList()
                            updated[idx] = line.copy(explicitEndMs = defaultPauseStart)
                            if (nextLine != null && (nextLine.timeMs ?: 0L) < ensuredNextStart) {
                                updated[idx + 1] = nextLine.copy(timeMs = ensuredNextStart, words = null)
                            }
                            draftLines = applyValidationIfNeeded(updated)
                            hasModified = true
                            val offsetMs = (globalOffsetSec * 1_000f).roundToLong()
                            editingPauseAfterLineIndex = idx
                            editingPauseStartInput = LyricsSyncEditorEngine.formatTimestampMmSsCc((defaultPauseStart + offsetMs).coerceAtLeast(0L))
                            editingPauseEndInput = LyricsSyncEditorEngine.formatTimestampMmSsCc((ensuredNextStart + offsetMs).coerceAtLeast(0L))
                        },
                        onOpenEditPause = { pauseSeg ->
                            editingPauseAfterLineIndex = pauseSeg.afterLineIndex
                            editingPauseStartInput = LyricsSyncEditorEngine.formatTimestampMmSsCc(pauseSeg.startMs)
                            editingPauseEndInput = LyricsSyncEditorEngine.formatTimestampMmSsCc(pauseSeg.endMs)
                        },
                        onOpenEditLineText = { idx ->
                            val line = draftLines.getOrNull(idx) ?: return@ReviewModeBody
                            editingTextLineIndex = idx
                            editingLineTextValue = line.text
                        },
                        onDeleteLine = { idx ->
                            if (draftLines.size > 1 && idx in draftLines.indices) {
                                val updated = draftLines.toMutableList()
                                updated.removeAt(idx)
                                draftLines = updated
                                hasModified = true
                            }
                        },
                        onOpenAddLineAfter = { idx ->
                            addingAfterLineIndex = idx
                            addingLineTextValue = ""
                        },
                        onResyncFromLine = { idx ->
                            if (idx in draftLines.indices) {
                                val approxTime = draftLines[idx].timeMs
                                    ?: draftLines.getOrNull(idx - 1)?.timeMs
                                    ?: 0L
                                val seekPos = (approxTime - 3_000L).coerceAtLeast(0L)
                                val updated = draftLines.mapIndexed { i, item ->
                                    if (i >= idx) {
                                        notifyWordDroppedOnceIfNeeded(item)
                                        item.copy(timeMs = null, explicitEndMs = null, words = null)
                                    } else {
                                        item
                                    }
                                }
                                draftLines = updated
                                currentMarkupIndex = idx
                                hasModified = true
                                onSeekTo(seekPos)
                                currentMode = LyricsSyncEditorMode.MARKUP
                            }
                        }
                    )
                }
            }

            if (showUnsavedExitDialog) {
                AlertDialog(
                    onDismissRequest = { showUnsavedExitDialog = false },
                    modifier = Modifier.widthIn(max = 640.dp),
                    containerColor = palette.cardElevated,
                    titleContentColor = palette.textPrimary,
                    textContentColor = palette.textSecondary,
                    title = {
                        Text(
                            text = strings.syncExitUnsavedTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    },
                    text = {
                        Text(
                            text = strings.syncExitUnsavedMessage,
                            fontSize = 14.sp
                        )
                    },
                    confirmButton = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = {
                                    showUnsavedExitDialog = false
                                    onSetPlaybackSpeed(1.0f)
                                    onDismiss()
                                },
                                modifier = Modifier.testTag("sync_exit_discard_button")
                            ) {
                                Text(
                                    text = strings.syncExitDiscardAction,
                                    color = palette.textSecondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            TextButton(
                                onClick = { showUnsavedExitDialog = false },
                                modifier = Modifier.testTag("sync_exit_continue_button")
                            ) {
                                Text(
                                    text = strings.syncExitContinueAction,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Button(
                                onClick = {
                                    showUnsavedExitDialog = false
                                    handleSaveAndClose()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = readableGlow,
                                    contentColor = onReadableGlow
                                ),
                                modifier = Modifier.testTag("sync_exit_save_button")
                            ) {
                                Text(
                                    text = strings.syncExitSaveAction,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                )
            }

            editingTimeLineIndex?.let { lineIdx ->
                AlertDialog(
                    onDismissRequest = { editingTimeLineIndex = null },
                    modifier = Modifier.widthIn(max = 640.dp),
                    containerColor = palette.cardElevated,
                    titleContentColor = palette.textPrimary,
                    textContentColor = palette.textSecondary,
                    title = {
                        Text(
                            text = strings.syncManualTimeInputTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                    },
                    text = {
                        OutlinedTextField(
                            value = editingTimeInputText,
                            onValueChange = { editingTimeInputText = it },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sync_manual_time_input_field")
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val parsed = LyricsSyncEditorEngine.parseTimestampMmSsCc(editingTimeInputText)
                                if (parsed != null && lineIdx in draftLines.indices) {
                                    val line = draftLines[lineIdx]
                                    notifyWordDroppedOnceIfNeeded(line)
                                    val updated = draftLines.toMutableList()
                                    updated[lineIdx] = line.copy(
                                        timeMs = parsed,
                                        explicitEndMs = line.explicitEndMs?.takeIf { it > parsed },
                                        words = null
                                    )
                                    draftLines = applyValidationIfNeeded(updated)
                                    hasModified = true
                                }
                                editingTimeLineIndex = null
                            }
                        ) {
                            Text(text = strings.confirmAction, color = readableGlow, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { editingTimeLineIndex = null }) {
                            Text(text = strings.cancelAction, color = palette.textSecondary)
                        }
                    }
                )
            }

            editingTextLineIndex?.let { lineIdx ->
                AlertDialog(
                    onDismissRequest = { editingTextLineIndex = null },
                    modifier = Modifier.widthIn(max = 640.dp),
                    containerColor = palette.cardElevated,
                    titleContentColor = palette.textPrimary,
                    textContentColor = palette.textSecondary,
                    title = {
                        Text(
                            text = strings.syncEditLineTextAction,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                    },
                    text = {
                        OutlinedTextField(
                            value = editingLineTextValue,
                            onValueChange = { editingLineTextValue = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sync_edit_line_text_field")
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val trimmed = editingLineTextValue.trim()
                                if (trimmed.isNotEmpty() && lineIdx in draftLines.indices) {
                                    val updated = draftLines.toMutableList()
                                    updated[lineIdx] = updated[lineIdx].copy(text = trimmed)
                                    draftLines = updated
                                    hasModified = true
                                }
                                editingTextLineIndex = null
                            }
                        ) {
                            Text(text = strings.confirmAction, color = readableGlow, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { editingTextLineIndex = null }) {
                            Text(text = strings.cancelAction, color = palette.textSecondary)
                        }
                    }
                )
            }

            addingAfterLineIndex?.let { afterIdx ->
                AlertDialog(
                    onDismissRequest = { addingAfterLineIndex = null },
                    modifier = Modifier.widthIn(max = 640.dp),
                    containerColor = palette.cardElevated,
                    titleContentColor = palette.textPrimary,
                    textContentColor = palette.textSecondary,
                    title = {
                        Text(
                            text = strings.syncAddLineAction,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                    },
                    text = {
                        OutlinedTextField(
                            value = addingLineTextValue,
                            onValueChange = { addingLineTextValue = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sync_add_line_text_field")
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val trimmed = addingLineTextValue.trim()
                                if (trimmed.isNotEmpty()) {
                                    val insertPos = (afterIdx + 1).coerceIn(0, draftLines.size)
                                    val prevTime = draftLines.getOrNull(afterIdx)?.timeMs ?: 0L
                                    val newLine = SyncDraftLine(
                                        id = "sync_added_${System.currentTimeMillis()}",
                                        text = trimmed,
                                        timeMs = prevTime + 1_500L
                                    )
                                    val updated = draftLines.toMutableList()
                                    updated.add(insertPos, newLine)
                                    draftLines = applyValidationIfNeeded(updated)
                                    hasModified = true
                                }
                                addingAfterLineIndex = null
                            }
                        ) {
                            Text(text = strings.confirmAction, color = readableGlow, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { addingAfterLineIndex = null }) {
                            Text(text = strings.cancelAction, color = palette.textSecondary)
                        }
                    }
                )
            }

            editingPauseAfterLineIndex?.let { afterIdx ->
                AlertDialog(
                    onDismissRequest = { editingPauseAfterLineIndex = null },
                    modifier = Modifier.widthIn(max = 640.dp),
                    containerColor = palette.cardElevated,
                    titleContentColor = palette.textPrimary,
                    textContentColor = palette.textSecondary,
                    title = {
                        Text(
                            text = strings.syncEditPauseTitle,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (afterIdx >= 0) {
                                Text(text = strings.syncPauseStartLabel, fontSize = 12.sp, color = palette.textSecondary)
                                OutlinedTextField(
                                    value = editingPauseStartInput,
                                    onValueChange = { editingPauseStartInput = it },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Text(text = strings.syncPauseEndLabel, fontSize = 12.sp, color = palette.textSecondary)
                            OutlinedTextField(
                                value = editingPauseEndInput,
                                onValueChange = { editingPauseEndInput = it },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val offsetMs = (globalOffsetSec * 1_000f).roundToLong()
                                val parsedStart = LyricsSyncEditorEngine.parseTimestampMmSsCc(editingPauseStartInput)
                                    ?.let { (it - offsetMs).coerceAtLeast(0L) }
                                val parsedEnd = LyricsSyncEditorEngine.parseTimestampMmSsCc(editingPauseEndInput)
                                    ?.let { (it - offsetMs).coerceAtLeast(0L) }
                                val updated = draftLines.toMutableList()
                                var didChange = false
                                if (afterIdx == -1 && parsedEnd != null && updated.isNotEmpty()) {
                                    updated[0] = updated[0].copy(timeMs = parsedEnd.coerceAtLeast(0L), words = null)
                                    didChange = true
                                } else if (afterIdx in updated.indices) {
                                    if (parsedStart != null) {
                                        val curStart = updated[afterIdx].timeMs ?: 0L
                                        updated[afterIdx] = updated[afterIdx].copy(
                                            explicitEndMs = parsedStart.coerceAtLeast(curStart + 200L)
                                        )
                                        didChange = true
                                    }
                                    if (parsedEnd != null && (afterIdx + 1) in updated.indices) {
                                        updated[afterIdx + 1] = updated[afterIdx + 1].copy(
                                            timeMs = parsedEnd.coerceAtLeast(0L),
                                            words = null
                                        )
                                        didChange = true
                                    }
                                }
                                if (didChange) {
                                    draftLines = applyValidationIfNeeded(updated)
                                    hasModified = true
                                }
                                editingPauseAfterLineIndex = null
                            }
                        ) {
                            Text(text = strings.confirmAction, color = readableGlow, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { editingPauseAfterLineIndex = null }) {
                            Text(text = strings.cancelAction, color = palette.textSecondary)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun MarkupModeBody(
    isTwoPane: Boolean,
    draftLines: List<SyncDraftLine>,
    currentMarkupIndex: Int,
    isPlaying: Boolean,
    playbackSpeed: Float,
    reactionCompensationMs: Long,
    volumeDownAsTap: Boolean,
    showSettingsPanel: Boolean,
    readableGlow: Color,
    onTapAction: () -> Unit,
    onUndoStamp: () -> Unit,
    onJumpToLine: (Int) -> Unit,
    onSeekRelativeMs: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onChangeSpeed: (Float) -> Unit,
    onToggleSettingsPanel: () -> Unit,
    onChangeReactionCompensation: (Long) -> Unit,
    onChangeVolumeDownAsTap: (Boolean) -> Unit,
    onDoneToReview: () -> Unit
) {
    val listState = rememberLazyListState()
    val currentLine = draftLines.getOrNull(currentMarkupIndex)
    val isAwaitingLineEnd = currentLine?.timeMs != null && currentLine.explicitEndMs == null

    LaunchedEffect(currentMarkupIndex) {
        val target = (currentMarkupIndex - 1).coerceAtLeast(0)
        if (target < draftLines.size) {
            runCatching { listState.animateScrollToItem(target) }
        }
    }

    if (isTwoPane) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(modifier = Modifier.weight(0.55f).fillMaxHeight()) {
                MarkupLinesList(
                    listState = listState,
                    draftLines = draftLines,
                    currentMarkupIndex = currentMarkupIndex,
                    readableGlow = readableGlow,
                    onJumpToLine = onJumpToLine
                )
            }
            Column(
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Bottom
            ) {
                MarkupControlsDeck(
                    currentMarkupIndex = currentMarkupIndex,
                    totalLines = draftLines.size,
                    isAwaitingLineEnd = isAwaitingLineEnd,
                    isPlaying = isPlaying,
                    playbackSpeed = playbackSpeed,
                    reactionCompensationMs = reactionCompensationMs,
                    volumeDownAsTap = volumeDownAsTap,
                    showSettingsPanel = showSettingsPanel,
                    readableGlow = readableGlow,
                    onTapAction = onTapAction,
                    onUndoStamp = onUndoStamp,
                    onSeekRelativeMs = onSeekRelativeMs,
                    onTogglePlayPause = onTogglePlayPause,
                    onChangeSpeed = onChangeSpeed,
                    onToggleSettingsPanel = onToggleSettingsPanel,
                    onChangeReactionCompensation = onChangeReactionCompensation,
                    onChangeVolumeDownAsTap = onChangeVolumeDownAsTap,
                    onDoneToReview = onDoneToReview
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                MarkupLinesList(
                    listState = listState,
                    draftLines = draftLines,
                    currentMarkupIndex = currentMarkupIndex,
                    readableGlow = readableGlow,
                    onJumpToLine = onJumpToLine
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            MarkupControlsDeck(
                currentMarkupIndex = currentMarkupIndex,
                totalLines = draftLines.size,
                isAwaitingLineEnd = isAwaitingLineEnd,
                isPlaying = isPlaying,
                playbackSpeed = playbackSpeed,
                reactionCompensationMs = reactionCompensationMs,
                volumeDownAsTap = volumeDownAsTap,
                showSettingsPanel = showSettingsPanel,
                readableGlow = readableGlow,
                onTapAction = onTapAction,
                onUndoStamp = onUndoStamp,
                onSeekRelativeMs = onSeekRelativeMs,
                onTogglePlayPause = onTogglePlayPause,
                onChangeSpeed = onChangeSpeed,
                onToggleSettingsPanel = onToggleSettingsPanel,
                onChangeReactionCompensation = onChangeReactionCompensation,
                onChangeVolumeDownAsTap = onChangeVolumeDownAsTap,
                onDoneToReview = onDoneToReview
            )
        }
    }
}

@Composable
private fun MarkupLinesList(
    listState: androidx.compose.foundation.lazy.LazyListState,
    draftLines: List<SyncDraftLine>,
    currentMarkupIndex: Int,
    readableGlow: Color,
    onJumpToLine: (Int) -> Unit
) {
    val palette = AppTheme.colors
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .verticalFadingEdge(listState, topEdgeHeight = 20.dp, bottomEdgeHeight = 20.dp)
            .testTag("lyrics_sync_markup_list"),
        contentPadding = PaddingValues(vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        itemsIndexed(
            items = draftLines,
            key = { _, item -> item.id }
        ) { idx, item ->
            val isActive = idx == currentMarkupIndex
            val isSingingNow = isActive && item.timeMs != null && item.explicitEndMs == null
            val isPrevious = idx < currentMarkupIndex
            val isUpcomingHint = idx in (currentMarkupIndex + 1)..(currentMarkupIndex + 3)

            val bgAlpha = when {
                isSingingNow -> 0.28f
                isActive -> 0.20f
                isPrevious -> 0.05f
                else -> 0.08f
            }
            val textAlpha = when {
                isActive -> 1.0f
                isPrevious -> 0.45f
                isUpcomingHint -> 0.80f
                else -> 0.35f
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (isActive) readableGlow.copy(alpha = bgAlpha) else palette.card.copy(alpha = 0.7f)
                    )
                    .border(
                        width = if (isSingingNow) 2.dp else if (isActive) 1.5.dp else 1.dp,
                        color = if (isActive) readableGlow else palette.border.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable { onJumpToLine(idx) }
                    .padding(horizontal = 16.dp, vertical = if (isActive) 18.dp else 12.dp)
                    .testTag("sync_markup_line_$idx"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.text,
                        color = palette.textPrimary.copy(alpha = textAlpha),
                        fontSize = if (isActive) 21.sp else 16.sp,
                        fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.timeMs != null) {
                        val startStr = LyricsSyncEditorEngine.formatTimestampMmSsCc(item.timeMs)
                        val endStr = when {
                            item.explicitEndMs != null -> " → ${LyricsSyncEditorEngine.formatTimestampMmSsCc(item.explicitEndMs)}"
                            isActive -> " → …"
                            else -> ""
                        }
                        Text(
                            text = "$startStr$endStr",
                            color = readableGlow.copy(alpha = 0.95f),
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkupControlsDeck(
    currentMarkupIndex: Int,
    totalLines: Int,
    isAwaitingLineEnd: Boolean,
    isPlaying: Boolean,
    playbackSpeed: Float,
    reactionCompensationMs: Long,
    volumeDownAsTap: Boolean,
    showSettingsPanel: Boolean,
    readableGlow: Color,
    onTapAction: () -> Unit,
    onUndoStamp: () -> Unit,
    onSeekRelativeMs: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onChangeSpeed: (Float) -> Unit,
    onToggleSettingsPanel: () -> Unit,
    onChangeReactionCompensation: (Long) -> Unit,
    onChangeVolumeDownAsTap: (Boolean) -> Unit,
    onDoneToReview: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val onReadableGlow = if (com.dentarune.player.ui.theme.calculateWcagContrast(Color.Black, readableGlow) >= 4.5) {
        Color.Black
    } else {
        Color.White
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {

        AnimatedVisibility(visible = showSettingsPanel) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.cardElevated)
                    .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                    .padding(12.dp)
                    .testTag("sync_markup_settings_panel"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.syncReactionCompensationLabel,
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = strings.formatReactionCompensationMs(reactionCompensationMs),
                        color = readableGlow,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = reactionCompensationMs.toFloat(),
                    onValueChange = { onChangeReactionCompensation((it / 10f).roundToLong() * 10L) },
                    valueRange = 0f..400f,
                    colors = SliderDefaults.colors(
                        thumbColor = readableGlow,
                        activeTrackColor = readableGlow
                    ),
                    modifier = Modifier.testTag("sync_reaction_compensation_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.syncVolumeDownAsTapLabel,
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Switch(
                        checked = volumeDownAsTap,
                        onCheckedChange = onChangeVolumeDownAsTap,
                        colors = SwitchDefaults.colors(checkedThumbColor = readableGlow),
                        modifier = Modifier.testTag("sync_volume_down_tap_switch")
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onSeekRelativeMs(-5_000L) },
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.cardElevated)
                    .testTag("sync_seek_back_5s_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Replay5,
                    contentDescription = strings.syncSeekBack5s,
                    tint = palette.textPrimary
                )
            }

            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(readableGlow.copy(alpha = 0.22f))
                    .testTag("sync_play_pause_button")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = strings.confirmAction,
                    tint = palette.textPrimary
                )
            }

            IconButton(
                onClick = { onSeekRelativeMs(5_000L) },
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.cardElevated)
                    .testTag("sync_seek_forward_5s_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Forward5,
                    contentDescription = strings.syncSeekForward5s,
                    tint = palette.textPrimary
                )
            }

            val speedLabel = when {
                playbackSpeed <= 0.55f -> "0.5×"
                playbackSpeed <= 0.80f -> "0.75×"
                else -> "1×"
            }
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.cardElevated)
                    .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                    .clickable {
                        val nextSpeed = when {
                            playbackSpeed > 0.9f -> 0.75f
                            playbackSpeed > 0.6f -> 0.5f
                            else -> 1.0f
                        }
                        onChangeSpeed(nextSpeed)
                    }
                    .padding(horizontal = 12.dp)
                    .testTag("sync_speed_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = speedLabel,
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            IconButton(
                onClick = onToggleSettingsPanel,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (showSettingsPanel) readableGlow.copy(alpha = 0.22f) else palette.cardElevated)
                    .testTag("sync_settings_toggle_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = strings.syncSettingsButton,
                    tint = palette.textPrimary
                )
            }

            TextButton(
                onClick = onDoneToReview,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("sync_done_to_review_button")
            ) {
                Text(
                    text = strings.syncDoneToReviewButton,
                    color = readableGlow,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1
                )
            }
        }

        val canUndo = currentMarkupIndex > 0 || isAwaitingLineEnd
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(palette.cardElevated)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .clickable(enabled = canUndo) { onUndoStamp() }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("sync_undo_stamp_button"),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = strings.syncUndoStampButton,
                    tint = if (canUndo) palette.textPrimary else palette.textTertiary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = strings.syncUndoStampButton,
                    color = if (canUndo) palette.textPrimary else palette.textTertiary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        val isTapEnabled = currentMarkupIndex < totalLines
        val tapLabel = if (isAwaitingLineEnd) {
            strings.syncTapEndLineButtonLabel
        } else {
            strings.syncTapStartLineButtonLabel
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 88.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    when {
                        !isTapEnabled -> palette.cardElevated
                        isAwaitingLineEnd -> readableGlow.copy(alpha = 0.22f)
                        else -> readableGlow
                    }
                )
                .border(
                    width = if (isTapEnabled && isAwaitingLineEnd) 2.dp else 1.dp,
                    color = if (isTapEnabled && isAwaitingLineEnd) readableGlow else Color.Transparent,
                    shape = RoundedCornerShape(22.dp)
                )
                .semantics {
                    contentDescription = tapLabel
                }
                .clickable(enabled = isTapEnabled) {
                    onTapAction()
                }
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .testTag("sync_big_tap_button"),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isAwaitingLineEnd) Icons.Default.Check else Icons.Default.Timer,
                        contentDescription = null,
                        tint = when {
                            !isTapEnabled -> palette.textTertiary
                            isAwaitingLineEnd -> readableGlow
                            else -> onReadableGlow
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = tapLabel,
                        color = when {
                            !isTapEnabled -> palette.textTertiary
                            isAwaitingLineEnd -> palette.textPrimary
                            else -> onReadableGlow
                        },
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${currentMarkupIndex.coerceAtMost(totalLines)} / $totalLines",
                    color = when {
                        !isTapEnabled -> palette.textTertiary
                        isAwaitingLineEnd -> palette.textSecondary
                        else -> onReadableGlow.copy(alpha = 0.85f)
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReviewModeBody(
    isTwoPane: Boolean,
    draftLines: List<SyncDraftLine>,
    validationReport: SyncValidationReport,
    globalOffsetSec: Float,
    isPlaying: Boolean,
    positionMsProvider: () -> Long,
    readableGlow: Color,
    onChangeGlobalOffsetSec: (Float) -> Unit,
    onTapLinePreview: (Int) -> Unit,
    onAdjustLineTimeDelta: (Int, Long) -> Unit,
    onOpenManualTimeInput: (Int) -> Unit,
    onInsertPauseAfterLine: (Int) -> Unit,
    onOpenEditPause: (ReviewPauseSegment) -> Unit,
    onOpenEditLineText: (Int) -> Unit,
    onDeleteLine: (Int) -> Unit,
    onOpenAddLineAfter: (Int) -> Unit,
    onResyncFromLine: (Int) -> Unit
) {

    var activePreviewLineIndex by remember { mutableIntStateOf(-1) }
    var isPreviewInPause by remember { mutableStateOf(false) }

    LaunchedEffect(isPlaying, draftLines, globalOffsetSec) {
        while (true) {
            val pos = positionMsProvider()
            val offsetMs = (globalOffsetSec * 1_000f).roundToLong()
            var foundIdx = -1
            var inPause = false
            for (i in draftLines.indices) {
                val start = (draftLines[i].timeMs ?: continue) + offsetMs
                val nextStart = draftLines.getOrNull(i + 1)?.timeMs?.let { it + offsetMs }
                if (pos >= start && (nextStart == null || pos < nextStart)) {
                    val effEnd = LyricsSyncEditorEngine.computeEffectiveLineEndMs(
                        lineStartMs = start,
                        text = draftLines[i].text,
                        explicitEndMs = draftLines[i].explicitEndMs?.let { it + offsetMs },
                        nextLineStartMs = nextStart
                    )
                    if (nextStart != null && nextStart - effEnd >= MIN_LYRIC_GAP_DURATION_MS && pos >= effEnd) {
                        inPause = true
                    }
                    foundIdx = i
                    break
                }
            }
            if (foundIdx == -1) {
                val firstStart = draftLines.firstOrNull()?.timeMs?.let { (it + offsetMs).coerceAtLeast(0L) }
                if (firstStart != null && firstStart >= MIN_LYRIC_GAP_DURATION_MS && pos < firstStart) {
                    inPause = true
                }
            }
            activePreviewLineIndex = foundIdx
            isPreviewInPause = inPause
            if (!isPlaying) break
            delay(150L)
        }
    }

    val pauseSegments by remember(draftLines, globalOffsetSec) {
        derivedStateOf {
            val offsetMs = (globalOffsetSec * 1_000f).roundToLong()
            val shifted = LyricsSyncEditorEngine.applyGlobalOffset(draftLines, offsetMs)
            LyricsSyncEditorEngine.computePauseSegments(shifted)
        }
    }

    if (isTwoPane) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(modifier = Modifier.weight(0.60f).fillMaxHeight()) {
                ReviewLinesList(
                    draftLines = draftLines,
                    pauseSegments = pauseSegments,
                    validationReport = validationReport,
                    globalOffsetSec = globalOffsetSec,
                    activePreviewLineIndex = activePreviewLineIndex,
                    isPreviewInPause = isPreviewInPause,
                    readableGlow = readableGlow,
                    onTapLinePreview = onTapLinePreview,
                    onAdjustLineTimeDelta = onAdjustLineTimeDelta,
                    onOpenManualTimeInput = onOpenManualTimeInput,
                    onInsertPauseAfterLine = onInsertPauseAfterLine,
                    onOpenEditPause = onOpenEditPause,
                    onOpenEditLineText = onOpenEditLineText,
                    onDeleteLine = onDeleteLine,
                    onOpenAddLineAfter = onOpenAddLineAfter,
                    onResyncFromLine = onResyncFromLine
                )
            }
            Column(
                modifier = Modifier
                    .weight(0.40f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Top
            ) {
                GlobalOffsetCard(
                    globalOffsetSec = globalOffsetSec,
                    readableGlow = readableGlow,
                    onChangeGlobalOffsetSec = onChangeGlobalOffsetSec
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlobalOffsetCard(
                globalOffsetSec = globalOffsetSec,
                readableGlow = readableGlow,
                onChangeGlobalOffsetSec = onChangeGlobalOffsetSec
            )
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                ReviewLinesList(
                    draftLines = draftLines,
                    pauseSegments = pauseSegments,
                    validationReport = validationReport,
                    globalOffsetSec = globalOffsetSec,
                    activePreviewLineIndex = activePreviewLineIndex,
                    isPreviewInPause = isPreviewInPause,
                    readableGlow = readableGlow,
                    onTapLinePreview = onTapLinePreview,
                    onAdjustLineTimeDelta = onAdjustLineTimeDelta,
                    onOpenManualTimeInput = onOpenManualTimeInput,
                    onInsertPauseAfterLine = onInsertPauseAfterLine,
                    onOpenEditPause = onOpenEditPause,
                    onOpenEditLineText = onOpenEditLineText,
                    onDeleteLine = onDeleteLine,
                    onOpenAddLineAfter = onOpenAddLineAfter,
                    onResyncFromLine = onResyncFromLine
                )
            }
        }
    }
}

@Composable
private fun GlobalOffsetCard(
    globalOffsetSec: Float,
    readableGlow: Color,
    onChangeGlobalOffsetSec: (Float) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.cardElevated)
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .padding(12.dp)
            .testTag("sync_global_offset_card"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.syncGlobalOffsetTitle,
                color = palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = strings.formatOffsetSeconds(globalOffsetSec),
                color = readableGlow,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }

        Slider(
            value = globalOffsetSec,
            onValueChange = { raw ->
                val stepped = (raw * 20f).roundToInt() / 20f
                onChangeGlobalOffsetSec(stepped.coerceIn(-5.0f, 5.0f))
            },
            valueRange = -5.0f..5.0f,
            colors = SliderDefaults.colors(
                thumbColor = readableGlow,
                activeTrackColor = readableGlow
            ),
            modifier = Modifier.testTag("sync_global_offset_slider")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(-0.5f to "−0.5", -0.1f to "−0.1", 0f to "0.0", 0.1f to "+0.1", 0.5f to "+0.5").forEach { (delta, label) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.card)
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                        .clickable {
                            if (delta == 0f) {
                                onChangeGlobalOffsetSec(0f)
                            } else {
                                val next = ((globalOffsetSec + delta) * 20f).roundToInt() / 20f
                                onChangeGlobalOffsetSec(next.coerceIn(-5.0f, 5.0f))
                            }
                        }
                        .padding(vertical = 6.dp)
                        .testTag("sync_offset_btn_$label"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReviewLinesList(
    draftLines: List<SyncDraftLine>,
    pauseSegments: List<ReviewPauseSegment>,
    validationReport: SyncValidationReport,
    globalOffsetSec: Float,
    activePreviewLineIndex: Int,
    isPreviewInPause: Boolean,
    readableGlow: Color,
    onTapLinePreview: (Int) -> Unit,
    onAdjustLineTimeDelta: (Int, Long) -> Unit,
    onOpenManualTimeInput: (Int) -> Unit,
    onInsertPauseAfterLine: (Int) -> Unit,
    onOpenEditPause: (ReviewPauseSegment) -> Unit,
    onOpenEditLineText: (Int) -> Unit,
    onDeleteLine: (Int) -> Unit,
    onOpenAddLineAfter: (Int) -> Unit,
    onResyncFromLine: (Int) -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val pauseByAfterIndex = remember(pauseSegments) {
        pauseSegments.associateBy { it.afterLineIndex }
    }
    var expandedToolsLineId by rememberSaveable { mutableStateOf<String?>(null) }
    val offsetMs = (globalOffsetSec * 1_000f).roundToLong()

    val reviewListState = rememberLazyListState()
    LazyColumn(
        state = reviewListState,
        modifier = Modifier
            .fillMaxSize()
            .verticalFadingEdge(reviewListState, topEdgeHeight = 16.dp, bottomEdgeHeight = 16.dp)
            .testTag("lyrics_sync_review_list"),
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {

        pauseByAfterIndex[-1]?.let { introPause ->
            item(key = "pause_intro") {
                PauseIndicatorRow(
                    pauseSegment = introPause,
                    isActive = activePreviewLineIndex == -1 && isPreviewInPause,
                    readableGlow = readableGlow,
                    onClick = { onOpenEditPause(introPause) }
                )
            }
        }

        itemsIndexed(
            items = draftLines,
            key = { _, item -> item.id }
        ) { idx, item ->
            val isLineActive = activePreviewLineIndex == idx && !isPreviewInPause
            val isDuplicate = validationReport.duplicateTimeLineIds.contains(item.id)
            val isPastEnd = validationReport.pastTrackEndLineIds.contains(item.id)
            val isToolsExpanded = expandedToolsLineId == item.id
            val effectiveStartMs = item.timeMs?.let { (it + offsetMs).coerceAtLeast(0L) }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (isLineActive) readableGlow.copy(alpha = 0.18f) else palette.card
                    )
                    .border(
                        width = if (isLineActive) 1.5.dp else 1.dp,
                        color = when {
                            isDuplicate || isPastEnd -> Color(0xFFFF6B6B)
                            isLineActive -> readableGlow
                            else -> palette.border
                        },
                        shape = RoundedCornerShape(16.dp)
                    )
                    .combinedClickable(
                        onClick = { onTapLinePreview(idx) },
                        onLongClick = {
                            expandedToolsLineId = if (isToolsExpanded) null else item.id
                        }
                    )
                    .padding(12.dp)
                    .testTag("sync_review_line_$idx"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.cardElevated)
                            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                            .clickable { onOpenManualTimeInput(idx) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("sync_line_time_chip_$idx")
                    ) {
                        Text(
                            text = LyricsSyncEditorEngine.formatTimestampMmSsCc(effectiveStartMs),
                            color = readableGlow,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RepeatingNudgeButton(
                            label = "−0.1",
                            onStep = { onAdjustLineTimeDelta(idx, -100L) },
                            testTag = "sync_nudge_minus_$idx"
                        )
                        RepeatingNudgeButton(
                            label = "+0.1",
                            onStep = { onAdjustLineTimeDelta(idx, 100L) },
                            testTag = "sync_nudge_plus_$idx"
                        )
                        IconButton(
                            onClick = {
                                expandedToolsLineId = if (isToolsExpanded) null else item.id
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("sync_line_more_actions_$idx")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = strings.syncEditLineTextAction,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Text(
                    text = item.text,
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = if (isLineActive) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )

                if (isDuplicate || isPastEnd) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isDuplicate) {
                            Text(
                                text = strings.syncDuplicateTimeBadge,
                                color = Color(0xFFFF6B6B),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (isPastEnd) {
                            Text(
                                text = strings.syncAfterTrackEndWarning,
                                color = Color(0xFFFF6B6B),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = isToolsExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LineToolActionChip(
                                icon = Icons.Default.MusicNote,
                                label = strings.syncInsertPauseAfterLine,
                                onClick = { onInsertPauseAfterLine(idx) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sync_insert_pause_after_$idx")
                            )
                            LineToolActionChip(
                                icon = Icons.Default.Replay,
                                label = strings.syncResyncFromHereAction,
                                onClick = { onResyncFromLine(idx) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sync_resync_from_$idx")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LineToolActionChip(
                                icon = Icons.Default.Edit,
                                label = strings.syncEditLineTextAction,
                                onClick = { onOpenEditLineText(idx) },
                                modifier = Modifier.weight(1f)
                            )
                            LineToolActionChip(
                                icon = Icons.Default.Add,
                                label = strings.syncAddLineAction,
                                onClick = { onOpenAddLineAfter(idx) },
                                modifier = Modifier.weight(1f)
                            )
                            LineToolActionChip(
                                icon = Icons.Default.Delete,
                                label = strings.syncDeleteLineAction,
                                onClick = { onDeleteLine(idx) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            pauseByAfterIndex[idx]?.let { pauseSeg ->
                Spacer(modifier = Modifier.height(6.dp))
                PauseIndicatorRow(
                    pauseSegment = pauseSeg,
                    isActive = activePreviewLineIndex == idx && isPreviewInPause,
                    readableGlow = readableGlow,
                    onClick = { onOpenEditPause(pauseSeg) }
                )
            }
        }
    }
}

@Composable
private fun PauseIndicatorRow(
    pauseSegment: ReviewPauseSegment,
    isActive: Boolean,
    readableGlow: Color,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val durationSec = pauseSegment.durationMs / 1_000f
    val startStr = LyricsSyncEditorEngine.formatTimestampMmSsCc(pauseSegment.startMs)
    val endStr = LyricsSyncEditorEngine.formatTimestampMmSsCc(pauseSegment.endMs)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isActive) readableGlow.copy(alpha = 0.22f) else palette.cardElevated)
            .border(
                width = 1.dp,
                color = if (isActive) readableGlow else palette.border,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("sync_pause_row_${pauseSegment.afterLineIndex}"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = strings.formatPauseIndicatorLabel(durationSec),
            color = readableGlow,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "$startStr → $endStr",
            color = palette.textSecondary,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1
        )
    }
}

@Composable
private fun RepeatingNudgeButton(
    label: String,
    onStep: () -> Unit,
    testTag: String
) {
    val palette = AppTheme.colors
    val currentOnStep by rememberUpdatedState(onStep)
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    Box(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(palette.cardElevated)
            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    currentOnStep()
                    var held = true
                    val job = scope.launch {
                        delay(400L)
                        while (held) {
                            currentOnStep()
                            delay(90L)
                        }
                    }
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        held = false
                        job.cancel()
                    }
                }
            }
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = palette.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun LineToolActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = AppTheme.colors
    Row(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.cardElevated)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = palette.textSecondary,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            color = palette.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

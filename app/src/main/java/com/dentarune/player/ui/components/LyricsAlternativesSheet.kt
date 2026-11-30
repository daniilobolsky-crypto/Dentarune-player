package com.dentarune.player.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dentarune.player.data.lyrics.AlternativeMatchQuality
import com.dentarune.player.data.lyrics.LyricsCandidate
import com.dentarune.player.data.lyrics.RankedLyricsAlternative
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.ui.i18n.LocalAppStrings
import com.dentarune.player.ui.theme.AppTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun LyricsAlternativesSheet(
    track: AudioTrack?,
    alternatives: List<RankedLyricsAlternative>,
    isSearching: Boolean,
    isPinned: Boolean,
    isUserHidden: Boolean,
    expandCustomQuery: Boolean = false,
    glowColor: Color = Color.Unspecified,
    onSelectCandidate: (LyricsCandidate) -> Unit,
    onRestoreAuto: () -> Unit,
    onHideLyrics: () -> Unit,
    onSearchCustomQuery: (title: String, artist: String) -> Unit,
    onDismiss: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val isKeyboardOpen = WindowInsets.ime.getBottom(density) > 0
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val readableGlow = palette.readableAccent(glowColor, forText = false)
    val onReadableGlow = if (com.dentarune.player.ui.theme.calculateWcagContrast(Color.Black, readableGlow) >= 4.5) {
        Color.Black
    } else {
        Color.White
    }

    HideKeyboardOnDispose(focusManager, keyboardController)

    var isCustomQueryExpanded by remember(expandCustomQuery) { mutableStateOf(expandCustomQuery) }
    var queryTitle by remember(track?.id) { mutableStateOf(track?.title.orEmpty()) }
    var queryArtist by remember(track?.id) { mutableStateOf(track?.artist.orEmpty()) }

    val initialTitle = remember(track?.id) { track?.title.orEmpty() }
    val initialArtist = remember(track?.id) { track?.artist.orEmpty() }
    var lastSearchedTitle by remember(track?.id) { mutableStateOf(initialTitle) }
    var lastSearchedArtist by remember(track?.id) { mutableStateOf(initialArtist) }

    val hasUnsearchedCustomInput by remember(queryTitle, queryArtist, lastSearchedTitle, lastSearchedArtist) {
        derivedStateOf {
            (queryTitle.trim() != lastSearchedTitle.trim() || queryArtist.trim() != lastSearchedArtist.trim()) &&
                (queryTitle.isNotBlank() || queryArtist.isNotBlank())
        }
    }

    var showDiscardConfirmDialog by remember { mutableStateOf(false) }

    val requestDismissOrClose: () -> Unit = {
        if (isKeyboardOpen) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        } else if (hasUnsearchedCustomInput) {
            showDiscardConfirmDialog = true
        } else {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            onDismiss()
        }
    }

    BackHandler(enabled = true) {
        requestDismissOrClose()
    }

    val listState = rememberLazyListState()

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    ModalBottomSheet(
        onDismissRequest = { requestDismissOrClose() },
        sheetState = sheetState,
        containerColor = palette.cardElevated,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 38.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(palette.border.copy(alpha = 0.8f))
            )
        },
        modifier = modifier
            .testTag("lyrics_alternatives_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally)
                .navigationBarsPadding()
                .imePadding()
                .clearFocusOnTapOutside(focusManager, keyboardController)
        ) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.chooseSuitableLyricsSheetTitle,
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (track != null) {
                            Text(
                                text = "${track.displayTitle} • ${track.displayArtist}",
                                color = palette.textSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        if (isPinned) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.card)
                                    .border(1.dp, readableGlow.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PushPin,
                                    contentDescription = null,
                                    tint = readableGlow,
                                    modifier = Modifier.size(10.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = strings.pinnedLyricsBadge,
                                    color = palette.textPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = requestDismissOrClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("lyrics_alternatives_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = strings.closeAction,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.card)
                    .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isCustomQueryExpanded = !isCustomQueryExpanded }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("toggle_custom_query_button"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = readableGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = strings.editSearchQueryHeader,
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Icon(
                        imageVector = if (isCustomQueryExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                AnimatedVisibility(
                    visible = isCustomQueryExpanded,
                    enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) + fadeIn(),
                    exit = shrinkVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = queryTitle,
                            onValueChange = { queryTitle = it },
                            label = { Text(strings.searchTrackTitleFieldLabel, fontSize = 12.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = readableGlow,
                                unfocusedBorderColor = palette.border,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary,
                                focusedContainerColor = palette.cardElevated,
                                unfocusedContainerColor = palette.cardElevated
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(bringIntoViewRequester)
                                .onFocusEvent {
                                    if (it.isFocused) {
                                        scope.launch { bringIntoViewRequester.bringIntoView() }
                                    }
                                }
                                .testTag("custom_query_title_input")
                        )

                        OutlinedTextField(
                            value = queryArtist,
                            onValueChange = { queryArtist = it },
                            label = { Text(strings.searchArtistFieldLabel, fontSize = 12.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    if (queryTitle.isNotBlank() || queryArtist.isNotBlank()) {
                                        lastSearchedTitle = queryTitle.trim()
                                        lastSearchedArtist = queryArtist.trim()
                                        onSearchCustomQuery(queryTitle.trim(), queryArtist.trim())
                                    }
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = readableGlow,
                                unfocusedBorderColor = palette.border,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary,
                                focusedContainerColor = palette.cardElevated,
                                unfocusedContainerColor = palette.cardElevated
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(bringIntoViewRequester)
                                .onFocusEvent {
                                    if (it.isFocused) {
                                        scope.launch { bringIntoViewRequester.bringIntoView() }
                                    }
                                }
                                .testTag("custom_query_artist_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    lastSearchedTitle = queryTitle.trim()
                                    lastSearchedArtist = queryArtist.trim()
                                    onSearchCustomQuery(queryTitle.trim(), queryArtist.trim())
                                },
                                enabled = queryTitle.isNotBlank() || queryArtist.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = readableGlow,
                                    contentColor = onReadableGlow
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("submit_custom_query_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.searchLyricsButton,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isPinned) {
                    OutlinedButton(
                        onClick = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onRestoreAuto()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("restore_auto_lyrics_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoMode,
                            contentDescription = null,
                            tint = readableGlow,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.restoreAutoLyricsChoiceButton,
                            color = palette.textPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        onHideLyrics()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hide_lyrics_for_track_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MusicOff,
                        contentDescription = null,
                        tint = palette.textTertiary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.hideLyricsForTrackButton,
                        color = palette.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (alternatives.isNotEmpty()) {
                Text(
                    text = strings.formatAlternativesFoundCount(alternatives.size),
                    color = palette.textTertiary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp)
                )
            }

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 520.dp)
                    .verticalFadingEdge(listState, topEdgeHeight = 18.dp, bottomEdgeHeight = 18.dp)
            ) {
                itemsIndexed(
                    items = alternatives,
                    key = { index, item -> item.deduplicationKey.ifBlank { "${index}_${item.candidate.sourceName}_${item.score}" } }
                ) { index, item ->
                    LyricsAlternativeCard(
                        alternative = item,
                        glowColor = readableGlow,
                        onUseThis = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onSelectCandidate(item.candidate)
                        },
                        modifier = Modifier.testTag("lyrics_candidate_card_$index")
                    )
                }

                if (isSearching) {
                    item(key = "searching_more_indicator") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = readableGlow,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.searchingMoreAlternativesLabel,
                                color = palette.textSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Normal
                            )
                        }
                    }
                }

                if (!isSearching && alternatives.isEmpty()) {
                    item(key = "no_alternatives_empty_view") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = strings.noAlternativeLyricsFoundText,
                                color = palette.textSecondary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.testTag("no_alternatives_text")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }

        if (showDiscardConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showDiscardConfirmDialog = false },
                title = {
                    Text(
                        text = strings.discardInputConfirmTitle,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                },
                text = {
                    Text(
                        text = strings.discardInputConfirmMessage,
                        color = palette.textSecondary,
                        fontSize = 14.sp
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDiscardConfirmDialog = false
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            onDismiss()
                        }
                    ) {
                        Text(
                            text = strings.discardAction,
                            color = Color(0xFFFF5252),
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showDiscardConfirmDialog = false }
                    ) {
                        Text(
                            text = strings.keepEditingAction,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                containerColor = palette.cardElevated,
                shape = RoundedCornerShape(20.dp)
            )
        }
    }
}

@Composable
private fun LyricsAlternativeCard(
    alternative: RankedLyricsAlternative,
    glowColor: Color,
    onUseThis: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val palette = AppTheme.colors
    val cand = alternative.candidate

    var isExpanded by remember { mutableStateOf(false) }

    val nonBlankLines = remember(cand.lines) {
        cand.lines.map { it.text.trim() }.filter { it.isNotEmpty() }
    }
    val previewLines = remember(nonBlankLines, isExpanded) {
        val limit = if (isExpanded) 30 else 10
        nonBlankLines.take(limit)
    }

    val isActive = alternative.isCurrentActive

    val cardBorderColor = if (isActive) {
        glowColor.copy(alpha = 0.75f)
    } else {
        palette.border
    }
    val cardBorderWidth = if (isActive) 1.5.dp else 1.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (isActive) palette.cardElevated else palette.card)
            .border(cardBorderWidth, cardBorderColor, RoundedCornerShape(18.dp))
            .clickable(onClick = onUseThis)
            .padding(14.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f, fill = false)
            ) {

                Text(
                    text = cand.sourceName,
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.cardElevated)
                        .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )

                val syncBadgeText = when {
                    cand.hasWordTiming -> strings.syncTypeWordByWordBadge
                    cand.isSynced -> strings.syncTypeLineByLineBadge
                    else -> strings.syncTypeUnsyncedBadge
                }
                Text(
                    text = syncBadgeText,
                    color = if (cand.isSynced) glowColor else palette.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (cand.isSynced) glowColor.copy(alpha = 0.12f) else palette.cardElevated
                        )
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )

                val (qualityText, qualityColor) = when (alternative.matchQuality) {
                    AlternativeMatchQuality.EXACT,
                    AlternativeMatchQuality.HIGH -> strings.matchQualityHighBadge to Color(0xFF10B981)
                    AlternativeMatchQuality.MEDIUM -> strings.matchQualityMediumBadge to Color(0xFFF59E0B)
                    AlternativeMatchQuality.LOW -> strings.matchQualityLowBadge to palette.textTertiary
                }
                Text(
                    text = qualityText,
                    color = qualityColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            if (isActive) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(glowColor.copy(alpha = 0.18f))
                        .border(1.dp, glowColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = glowColor,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = strings.currentActiveLyricsBadge,
                        color = palette.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val matchedTitle = cand.matchedTitle
        val matchedArtist = cand.matchedArtist
        if (!matchedTitle.isNullOrBlank() || !matchedArtist.isNullOrBlank()) {
            Text(
                text = "${matchedTitle.orEmpty()} — ${matchedArtist.orEmpty()}".trim(' ', '—'),
                color = palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            alternative.durationDeltaSec?.let { deltaSec ->
                Text(
                    text = strings.formatDurationDeltaSec(deltaSec),
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Text(
                text = strings.lyricsScriptTypeLabel(cand.scriptType.name),
                color = palette.textTertiary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal
            )

            Text(
                text = strings.formatLyricsLineCount(cand.lines.size),
                color = palette.textTertiary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.cardElevated.copy(alpha = 0.65f))
                .padding(10.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                previewLines.forEach { lineText ->
                    Text(
                        text = lineText,
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (nonBlankLines.size > 10 && !isExpanded) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0.65f to Color.Transparent,
                                1.0f to (if (isActive) palette.cardElevated else palette.card).copy(alpha = 0.95f)
                            )
                        )
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (nonBlankLines.size > 10) {
                Text(
                    text = if (isExpanded) strings.showLessLinesButton else strings.showMoreLinesButton,
                    color = glowColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { isExpanded = !isExpanded }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }

            val onGlowColor = if (com.dentarune.player.ui.theme.calculateWcagContrast(Color.Black, glowColor) >= 4.5) {
                Color.Black
            } else {
                Color.White
            }
            Button(
                onClick = onUseThis,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isActive) palette.border else glowColor,
                    contentColor = if (isActive) palette.textPrimary else onGlowColor
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(34.dp)
                    .testTag("use_lyrics_candidate_button")
            ) {
                Text(
                    text = strings.useThisLyricsButton,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

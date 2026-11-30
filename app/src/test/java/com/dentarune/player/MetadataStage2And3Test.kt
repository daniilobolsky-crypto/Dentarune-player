package com.dentarune.player

import android.net.Uri
import com.dentarune.player.data.metadata.CoverChange
import com.dentarune.player.data.metadata.FieldChange
import com.dentarune.player.data.metadata.FilenamePattern
import com.dentarune.player.data.metadata.FilenameTagParser
import com.dentarune.player.data.metadata.MetadataFieldKey
import com.dentarune.player.data.metadata.MultiTrackDirtyTracker
import com.dentarune.player.data.metadata.MultiTrackFieldValue
import com.dentarune.player.data.metadata.MultiTrackTagSummary
import com.dentarune.player.data.metadata.TagChanges
import com.dentarune.player.data.metadata.TagEditorTarget
import com.dentarune.player.data.metadata.TrackTags
import com.dentarune.player.data.metadata.WriteErrorReason
import com.dentarune.player.data.model.AudioTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MetadataStage2And3Test {

    // =========================================================================
    // 1. FilenameTagParser Pattern Parsing Tests
    // =========================================================================

    @Test
    fun testFilenamePattern_ArtistHyphenTitle() {
        val res = FilenameTagParser.parse(
            filenameWithExt = "Daft Punk - Get Lucky.mp3",
            pattern = FilenamePattern.ARTIST_HYPHEN_TITLE
        )
        assertEquals("Daft Punk", res.artist)
        assertEquals("Get Lucky", res.title)
        assertNull(res.album)
        assertNull(res.trackNumber)
    }

    @Test
    fun testFilenamePattern_ArtistHyphenTitle_WithMultipleHyphensInTitle() {
        val res = FilenameTagParser.parse(
            filenameWithExt = "Radiohead - Subterranean Homesick Alien - Remastered.flac",
            pattern = FilenamePattern.ARTIST_HYPHEN_TITLE
        )
        assertEquals("Radiohead", res.artist)
        assertEquals("Subterranean Homesick Alien - Remastered", res.title)
    }

    @Test
    fun testFilenamePattern_TrackHyphenTitle() {
        val res = FilenameTagParser.parse(
            filenameWithExt = "07 - Karma Police.mp3",
            pattern = FilenamePattern.TRACK_HYPHEN_TITLE
        )
        assertEquals(7, res.trackNumber)
        assertEquals("Karma Police", res.title)
        assertNull(res.artist)
    }

    @Test
    fun testFilenamePattern_TrackDotTitle() {
        val res = FilenameTagParser.parse(
            filenameWithExt = "03. Paranoid Android.ogg",
            pattern = FilenamePattern.TRACK_DOT_TITLE
        )
        assertEquals(3, res.trackNumber)
        assertEquals("Paranoid Android", res.title)
        assertNull(res.artist)
    }

    @Test
    fun testFilenamePattern_ArtistAlbumTrackTitle() {
        val res = FilenameTagParser.parse(
            filenameWithExt = "Pink Floyd - The Dark Side of the Moon - 04 - Time.opus",
            pattern = FilenamePattern.ARTIST_ALBUM_TRACK_TITLE
        )
        assertEquals("Pink Floyd", res.artist)
        assertEquals("The Dark Side of the Moon", res.album)
        assertEquals(4, res.trackNumber)
        assertEquals("Time", res.title)
    }

    @Test
    fun testFilenamePattern_TitleOnly() {
        val res = FilenameTagParser.parse(
            filenameWithExt = "Bohemian Rhapsody.m4a",
            pattern = FilenamePattern.TITLE_ONLY
        )
        assertEquals("Bohemian Rhapsody", res.title)
        assertNull(res.artist)
        assertNull(res.album)
        assertNull(res.trackNumber)
    }

    @Test
    fun testFilenamePattern_FallbackWhenPatternDoesNotMatch() {
        val res = FilenameTagParser.parse(
            filenameWithExt = "UnformattedFilenameWithoutHyphens.mp3",
            pattern = FilenamePattern.ARTIST_HYPHEN_TITLE
        )
        assertEquals("UnformattedFilenameWithoutHyphens", res.title)
        assertNull(res.artist)
    }

    // =========================================================================
    // 2. TagEditorTarget Models & Extraction Tests
    // =========================================================================

    @Test
    fun testSingleTrackTarget() {
        val track = AudioTrack(
            id = 101L,
            title = "Test Song",
            artist = "Test Artist",
            album = "Test Album",
            albumId = 202L,
            durationMs = 180000L,
            filePath = "/storage/emulated/0/Music/song.mp3",
            contentUri = "content://media/external/audio/media/101"
        )
        val initialTags = TrackTags(
            title = "Test Song",
            artist = "Test Artist",
            album = "Test Album",
            year = 2024,
            genre = "Rock"
        )
        val target = TagEditorTarget.SingleTrack(
            trackId = 101L,
            audioTrack = track,
            initialTags = initialTags
        )

        assertEquals("Test Song", target.title)
        assertEquals("Test Artist", target.subtitle)
        assertEquals(1, target.trackCount)
        assertEquals(1, target.targetUris.size)
        assertEquals(Uri.parse(track.contentUri), target.targetUris[0])
    }

    @Test
    fun testAlbumTracksListTarget() {
        val tracks = (1..5).map { idx ->
            AudioTrack(
                id = idx.toLong(),
                title = "Track $idx",
                artist = "The Band",
                album = "Greatest Hits",
                albumId = 55L,
                durationMs = 120000L,
                filePath = "/storage/emulated/0/Music/track$idx.mp3",
                contentUri = "content://media/external/audio/media/$idx"
            )
        }
        val target = TagEditorTarget.AlbumTracksList(
            albumId = 55L,
            headerTitle = "Greatest Hits",
            headerSubtitle = "The Band",
            coverUri = null,
            tracks = tracks,
            isUnknownArtistMode = false
        )

        assertEquals("Greatest Hits", target.title)
        assertEquals("The Band", target.subtitle)
        assertEquals(5, target.trackCount)
        assertEquals(5, target.targetUris.size)
        assertEquals(5, target.resolveTargetTracksForSharedEdit(setOf(1L)).size)
    }

    @Test
    fun testUnknownArtistTracksListTarget() {
        val tracks = (1..3).map { idx ->
            AudioTrack(
                id = idx.toLong(),
                title = "Song $idx",
                artist = "Artist $idx",
                album = "Various",
                albumId = 10L,
                durationMs = 150000L,
                filePath = "/storage/emulated/0/Music/s$idx.mp3",
                contentUri = "content://media/external/audio/media/$idx"
            )
        }
        val target = TagEditorTarget.AlbumTracksList(
            albumId = -1L,
            headerTitle = "Unknown Artist",
            headerSubtitle = "Various",
            coverUri = null,
            tracks = tracks,
            isUnknownArtistMode = true,
            preselectedTrackIds = setOf(1L, 3L)
        )

        assertEquals("Unknown Artist", target.title)
        assertEquals("Various", target.subtitle)
        assertEquals(3, target.trackCount)
        assertEquals(3, target.targetUris.size)
        assertEquals(listOf(tracks[0], tracks[2]), target.resolveTargetTracksForSharedEdit(setOf(1L, 3L)))
    }

    // =========================================================================
    // 3. MultiTrackDirtyTracker & Preservation of Mixed Values
    // =========================================================================

    @Test
    fun testMultiTrackDirtyTracker_UntouchedMixedFieldsRemainUntouched() {
        val t1 = TrackTags(artist = "Artist 1", album = "Shared Album", year = 2020)
        val t2 = TrackTags(artist = "Artist 2", album = "Shared Album", year = 2021)
        val summary = MultiTrackTagSummary.fromTracks(listOf(t1, t2))

        val tracker = MultiTrackDirtyTracker(summary)

        // Without editing, dirty changes should have no modified fields
        val initialChanges = tracker.buildTagChanges()
        assertFalse(initialChanges.hasAnyChange())

        // Now only edit the album title
        tracker.editStringField(MetadataFieldKey.ALBUM, "Updated Album")
        val changes = tracker.buildTagChanges()

        // Artist and year must be Unchanged
        assertEquals(FieldChange.Unchanged, changes.artist)
        assertEquals(FieldChange.Unchanged, changes.year)

        // Album must be Set("Updated Album")
        assertEquals(FieldChange.Set("Updated Album"), changes.album)
    }

    @Test
    fun testMultiTrackDirtyTracker_OverridingMixedField() {
        val t1 = TrackTags(artist = "A", genre = "Rock")
        val t2 = TrackTags(artist = "B", genre = "Jazz")
        val summary = MultiTrackTagSummary.fromTracks(listOf(t1, t2))

        val tracker = MultiTrackDirtyTracker(summary)

        // User explicitly enters a new genre for all tracks
        tracker.editStringField(MetadataFieldKey.GENRE, "Electronic")
        val changes = tracker.buildTagChanges()

        assertEquals(FieldChange.Set("Electronic"), changes.genre)
        // Artist remains Unchanged
        assertEquals(FieldChange.Unchanged, changes.artist)
    }

    // =========================================================================
    // 4. TagChanges & CoverArt Actions
    // =========================================================================

    @Test
    fun testTagChangesCoverArtActions() {
        val keep = TagChanges(cover = CoverChange.Keep)
        assertEquals(CoverChange.Keep, keep.cover)
        assertFalse(keep.cover.isModified)

        val remove = TagChanges(cover = CoverChange.Remove)
        assertEquals(CoverChange.Remove, remove.cover)
        assertTrue(remove.cover.isModified)

        val fakeBytes = byteArrayOf(0x01, 0x02, 0x03)
        val replace = TagChanges(
            cover = CoverChange.Set(
                bytes = fakeBytes,
                mimeType = "image/jpeg",
                width = 500,
                height = 500
            )
        )
        assertTrue(replace.cover is CoverChange.Set)
        assertTrue(replace.cover.isModified)
        assertEquals(3, (replace.cover as CoverChange.Set).bytes.size)
    }

    // =========================================================================
    // 5. WriteErrorReason Completeness
    // =========================================================================

    @Test
    fun testWriteErrorReasonEnumValues() {
        val reasons = WriteErrorReason.values()
        assertTrue(reasons.contains(WriteErrorReason.NO_PERMISSION))
        assertTrue(reasons.contains(WriteErrorReason.READ_ONLY))
        assertTrue(reasons.contains(WriteErrorReason.UNSUPPORTED_FORMAT))
        assertTrue(reasons.contains(WriteErrorReason.INSUFFICIENT_STORAGE))
        assertTrue(reasons.contains(WriteErrorReason.DRM_PROTECTED))
        assertTrue(reasons.contains(WriteErrorReason.SD_CARD_RESTRICTED))
        assertTrue(reasons.contains(WriteErrorReason.VERIFICATION_FAILED))
        assertTrue(reasons.contains(WriteErrorReason.FILE_NOT_FOUND))
        assertTrue(reasons.contains(WriteErrorReason.IO_ERROR))
    }
}

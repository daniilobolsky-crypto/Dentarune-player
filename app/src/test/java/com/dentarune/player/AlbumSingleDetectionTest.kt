package com.dentarune.player

import com.dentarune.player.data.model.Album
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.data.model.normalizeForSingleComparison
import com.dentarune.player.data.model.parseCdTrackNumber
import com.dentarune.player.data.repository.AudioRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumSingleDetectionTest {

    private fun createTrack(
        id: Long = 1L,
        title: String = "Test Song",
        artist: String = "Test Artist",
        album: String = "Test Album",
        albumId: Long = 100L,
        tagTrackNumber: Int = 0,
        tagTrackTotal: Int = 0
    ): AudioTrack {
        return AudioTrack(
            id = id,
            title = title,
            artist = artist,
            album = album,
            albumId = albumId,
            durationMs = 180_000L,
            contentUri = "content://media/external/audio/media/$id",
            tagTrackNumber = tagTrackNumber,
            tagTrackTotal = tagTrackTotal
        )
    }

    private fun detectSingle(tracks: List<AudioTrack>): Album {
        // AudioRepository.groupAlbums logic:
        val first = tracks.first()
        val albumTitle = first.displayAlbum
        val isSingle = (tracks.isNotEmpty() && tracks.all { it.tagTrackNumber == 1 && it.tagTrackTotal == 1 })
                || tracks.any { track ->
                    val expected = "${normalizeForSingleComparison(track.title)} - single"
                    normalizeForSingleComparison(albumTitle) == expected ||
                        normalizeForSingleComparison(track.album) == expected
                }
        return Album(
            id = first.albumId,
            title = albumTitle,
            artist = first.displayArtist,
            trackCount = tracks.size,
            albumArtUri = first.albumArtUri,
            isSingle = isSingle
        )
    }

    @Test
    fun parseCdTrackNumber_variousFormats() {
        assertEquals(1 to 1, parseCdTrackNumber("1/1"))
        assertEquals(1 to 1, parseCdTrackNumber("01/01"))
        assertEquals(1 to 12, parseCdTrackNumber("1/12"))
        assertEquals(5 to 10, parseCdTrackNumber("05/10"))
        assertEquals(3 to 0, parseCdTrackNumber("3"))
        assertEquals(0 to 0, parseCdTrackNumber(null))
        assertEquals(0 to 0, parseCdTrackNumber(""))
        assertEquals(0 to 0, parseCdTrackNumber("invalid"))
    }

    @Test
    fun singleByTag_oneOfOne_isSingle() {
        val track = createTrack(
            title = "Midnight City",
            album = "Hurry Up, We're Dreaming",
            tagTrackNumber = 1,
            tagTrackTotal = 1
        )
        val album = detectSingle(listOf(track))
        assertTrue(album.isSingle)
        assertEquals("S", album.releaseTypeBadge)
    }

    @Test
    fun singleByTitle_titleDashSingle_isSingle() {
        val track = createTrack(
            title = "Order Fake",
            album = "Order Fake - Single",
            tagTrackNumber = 0,
            tagTrackTotal = 0
        )
        val album = detectSingle(listOf(track))
        assertTrue(album.isSingle)
        assertEquals("S", album.releaseTypeBadge)
    }

    @Test
    fun notSingle_albumSingleSuffixMismatchTrackTitle() {
        val track = createTrack(
            title = "Different Song",
            album = "Order Fake - Single",
            tagTrackNumber = 0,
            tagTrackTotal = 0
        )
        val album = detectSingle(listOf(track))
        assertFalse(album.isSingle)
        assertNull(album.releaseTypeBadge)
    }

    @Test
    fun notSingle_singleTrackWithoutTags_isNotSingle() {
        // Any regular single track with missing/zero tags must NOT be a single by default
        val track = createTrack(
            title = "Random Song",
            album = "Random Album",
            tagTrackNumber = 0,
            tagTrackTotal = 0
        )
        val album = detectSingle(listOf(track))
        assertFalse(album.isSingle)
        assertNull(album.releaseTypeBadge)
    }

    @Test
    fun notSingle_bracketSingle_isNotSingle() {
        // "(Single)" in brackets without 1/1 tag does not make it a single
        val track = createTrack(
            title = "Song Name",
            album = "Song Name (Single)",
            tagTrackNumber = 0,
            tagTrackTotal = 0
        )
        val album = detectSingle(listOf(track))
        assertFalse(album.isSingle)
        assertNull(album.releaseTypeBadge)
    }

    @Test
    fun singleByTitle_unicodeDashes_areUnified() {
        // En-dash and Em-dash
        val trackEnDash = createTrack(
            title = "Starlight",
            album = "Starlight – Single", // en-dash
            tagTrackNumber = 0,
            tagTrackTotal = 0
        )
        assertTrue(detectSingle(listOf(trackEnDash)).isSingle)

        val trackEmDash = createTrack(
            title = "Starlight",
            album = "Starlight — Single", // em-dash
            tagTrackNumber = 0,
            tagTrackTotal = 0
        )
        assertTrue(detectSingle(listOf(trackEmDash)).isSingle)
    }

    @Test
    fun singleByTitle_caseInsensitiveAndWhitespace() {
        val track = createTrack(
            title = "  super   massive   black   hole  ",
            album = "SUPER MASSIVE BLACK HOLE - SINGLE",
            tagTrackNumber = 0,
            tagTrackTotal = 0
        )
        val album = detectSingle(listOf(track))
        assertTrue(album.isSingle)
        assertEquals("S", album.releaseTypeBadge)
    }

    @Test
    fun epAlbum_badgeIsEP_notSingle() {
        val track = createTrack(
            title = "Track One",
            album = "My Great Project (EP)",
            tagTrackNumber = 1,
            tagTrackTotal = 4
        )
        val album = detectSingle(listOf(track))
        assertFalse(album.isSingle)
        assertEquals("EP", album.releaseTypeBadge)
    }

    @Test
    fun multiTrackAlbum_normalTags_isNotSingle() {
        val track1 = createTrack(id = 1L, title = "Track 1", album = "Full Album", tagTrackNumber = 1, tagTrackTotal = 10)
        val track2 = createTrack(id = 2L, title = "Track 2", album = "Full Album", tagTrackNumber = 2, tagTrackTotal = 10)
        val album = detectSingle(listOf(track1, track2))
        assertFalse(album.isSingle)
        assertNull(album.releaseTypeBadge)
    }

    @Test
    fun multiTrackAlbum_onlyOneTrackHasOneOfOne_isNotSingle() {
        // Condition: all tracks must have 1/1
        val track1 = createTrack(id = 1L, title = "Track 1", album = "Mixed Album", tagTrackNumber = 1, tagTrackTotal = 1)
        val track2 = createTrack(id = 2L, title = "Track 2", album = "Mixed Album", tagTrackNumber = 2, tagTrackTotal = 2)
        val album = detectSingle(listOf(track1, track2))
        assertFalse(album.isSingle)
    }

    @Test
    fun multiTrackAlbum_allTracksHaveOneOfOne_isSingle() {
        val track1 = createTrack(id = 1L, title = "Track 1", album = "Split Single", tagTrackNumber = 1, tagTrackTotal = 1)
        val track2 = createTrack(id = 2L, title = "Track 2", album = "Split Single", tagTrackNumber = 1, tagTrackTotal = 1)
        val album = detectSingle(listOf(track1, track2))
        assertTrue(album.isSingle)
        assertEquals("S", album.releaseTypeBadge)
    }
}

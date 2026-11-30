package com.dentarune.player.data.match

import android.graphics.Bitmap
import android.graphics.Color
import com.dentarune.player.data.lyrics.LyricsCandidate
import com.dentarune.player.data.lyrics.LyricsQuery
import com.dentarune.player.data.lyrics.LyricsScriptType
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object MetadataMatcher {

    const val TITLE_REJECTION_THRESHOLD = 0.45
    const val STRICT_TITLE_THRESHOLD = 0.68
    const val STRICT_ARTIST_THRESHOLD = 0.62
    const val RELAXED_TITLE_THRESHOLD = 0.78
    const val SMART_AUTO_SUGGEST_THRESHOLD = 0.85

    private val fileExtRegex = Regex("""\.(mp3|flac|m4a|aac|wav|ogg|opus|wma|alac|aiff)$""", RegexOption.IGNORE_CASE)
    private val featParenRegex = Regex("""[\(\[\{（【]\s*(feat\.?|ft\.?|featuring|with|prod\.?\s*by)\b[^\)\]\｝）】]*[\)\]\｝）】]""", RegexOption.IGNORE_CASE)
    private val officialParenRegex = Regex("""[\(\[\{（【]\s*(official\s*(video|audio|music\s*video|lyric\s*video)?|lyric\s*video|visualizer|audio|hd|hq|4k|explicit|clean|radio\s*edit|(\d{4}\s*)?remaster(ed)?(\s*\d{4})?|single(\s*version)?|album\s*version|bonus\s*track|deluxe(\s*edition)?|live(\s*[^)\]]*)?|acoustic(\s*version)?)\s*[\)\]\｝）】]""", RegexOption.IGNORE_CASE)
    private val squareBracketGarbageRegex = Regex("""\[[^\]]*\]""")
    private val anyBracketsRegex = Regex("""[\(\[\{（【][^\)\]\｝）】]*[\)\]\｝）】]""")
    private val dashSuffixRegex = Regex("""\s+[-–—]\s*((\d{4}\s+)?remaster(ed)?(\s+\d{4})?|single(\s+version)?|album\s+version|radio\s+edit|bonus\s+track|live(\s+.*)?|mono|stereo|explicit|deluxe.*|acoustic(\s+version)?|feat\.?.*|ft\.?.*)$""", RegexOption.IGNORE_CASE)
    private val inlineFeatRegex = Regex("""\s+(feat\.?|ft\.?|featuring)\b.*$""", RegexOption.IGNORE_CASE)
    private val trailingGarbageUnderscoreRegex = Regex("""[_]+[\w\d]*$""")
    private val multiSpaceRegex = Regex("""\s+""")
    private val artistSplitRegex = Regex("""\s*(?:,|&|/|;|×|✕|、|\bfeat\.?|\bft\.?|\bfeaturing\b|\bwith\b|\bvs\.?|\band\b|\bx\b)\s*""", RegexOption.IGNORE_CASE)
    private val combiningMarksRegex = Regex("""\p{InCombiningDiacriticalMarks}+""")
    private val nonAlnumSpaceRegex = Regex("""[^\p{L}\p{N}\s]+""")
    private val albumNoiseTokensRegex = Regex("""\b(single|ep|deluxe|edition|remastered|remaster|version|expanded|anniversary|special|bonus|ost|soundtrack|(?:19|20)\d{2})\b""", RegexOption.IGNORE_CASE)
    private val featPrefixStripRegex = Regex("""^(feat\.?|ft\.?|featuring|with|prod\.?\s*by)\s*""", RegexOption.IGNORE_CASE)
    private val inlineFeatPrefixStripRegex = Regex("""^\s*(feat\.?|ft\.?|featuring)\s+""", RegexOption.IGNORE_CASE)
    private val titleDashSplitRegex = Regex("""\s+[-–—]\s+""")

    data class MetadataEvaluation(
        val titleSimilarity: Double?,
        val artistSimilarity: Double?,
        val albumSimilarity: Double?,
        val isTitleCrossScript: Boolean,
        val isArtistCrossScript: Boolean,
        val isTitleRejected: Boolean,
        val isStrictMatch: Boolean,
        val isRelaxedMatch: Boolean,
        val isTitleOnlyMatch: Boolean,
        val scoreDelta: Int,
        val normalizedConfidence: Double = 0.0
    )

    fun normalizeFullwidthAndDiacritics(input: String): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when {
                ch in '\uFF01'..'\uFF5E' -> sb.append((ch.code - 0xFEE0).toChar())
                ch == '\u3000' -> sb.append(' ')
                ch == '\u0451' || ch == '\u0401' -> sb.append('\u0435')
                ch == '\u0439' || ch == '\u0419' -> sb.append('\uE001')
                else -> sb.append(ch)
            }
        }
        val nfd = Normalizer.normalize(sb.toString(), Normalizer.Form.NFD)
        return combiningMarksRegex.replace(nfd, "")
            .replace('\uE001', '\u0439')
            .lowercase(java.util.Locale.ROOT)
    }

    fun normalizeTitle(raw: String): String {
        var s = raw.trim()
        s = fileExtRegex.replace(s, "")
        s = featParenRegex.replace(s, " ")
        s = officialParenRegex.replace(s, " ")
        s = squareBracketGarbageRegex.replace(s, " ")
        s = dashSuffixRegex.replace(s, "")
        s = inlineFeatRegex.replace(s, "")
        if (s.contains('_') && !s.contains(' ')) {
            s = s.replace('_', ' ')
        } else {
            s = trailingGarbageUnderscoreRegex.replace(s, "")
        }
        return multiSpaceRegex.replace(s, " ").trim().ifEmpty { raw.trim() }
    }

    fun stripAllBrackets(title: String): String {
        val stripped = multiSpaceRegex.replace(anyBracketsRegex.replace(title, " "), " ").trim()
        return stripped.ifEmpty { title }
    }

    fun isUnknownArtistValue(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return true
        if (trimmed.equals("<unknown>", ignoreCase = true) ||
            trimmed.equals("unknown", ignoreCase = true) ||
            trimmed.equals("Unknown Artist", ignoreCase = true)
        ) {
            return true
        }
        return com.dentarune.player.ui.i18n.AppLanguage.entries.any {
            trimmed.equals(com.dentarune.player.ui.i18n.stringsForLanguage(it).unknownArtistName, ignoreCase = true)
        }
    }

    fun isUnknownAlbumValue(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return true
        if (trimmed.equals("<unknown>", ignoreCase = true) ||
            trimmed.equals("unknown", ignoreCase = true) ||
            trimmed.equals("Unknown Album", ignoreCase = true) ||
            trimmed.equals("Music", ignoreCase = true)
        ) {
            return true
        }
        return com.dentarune.player.ui.i18n.AppLanguage.entries.any {
            trimmed.equals(com.dentarune.player.ui.i18n.stringsForLanguage(it).unknownAlbumTitle, ignoreCase = true)
        }
    }

    fun normalizeArtist(raw: String): String {
        if (isUnknownArtistValue(raw)) return ""
        val trimmed = raw.trim()
        val cleaned = featParenRegex.replace(trimmed, " ")
        return multiSpaceRegex.replace(cleaned, " ").trim()
    }

    fun extractPrimaryArtist(normalizedArtist: String): String {
        if (normalizedArtist.isBlank()) return ""
        val first = artistSplitRegex.split(normalizedArtist).firstOrNull()?.trim().orEmpty()
        return first.ifEmpty { normalizedArtist }
    }

    fun normalizeAlbum(raw: String): String {
        if (isUnknownAlbumValue(raw)) return ""
        val trimmed = raw.trim()
        var s = officialParenRegex.replace(trimmed, " ")
        s = dashSuffixRegex.replace(s, "")
        return multiSpaceRegex.replace(s, " ").trim()
    }

    fun normalizeTitleForMatch(raw: String): String {
        if (raw.isBlank()) return ""
        val base = stripAllBrackets(normalizeTitle(raw))
        val deaccented = normalizeFullwidthAndDiacritics(base)
        val withoutDashSuffix = dashSuffixRegex.replace(deaccented, "")
        val withoutInlineFeat = inlineFeatRegex.replace(withoutDashSuffix, "")
        val alnum = nonAlnumSpaceRegex.replace(withoutInlineFeat, " ")
        val result = multiSpaceRegex.replace(alnum, " ").trim()
        if (result.isNotEmpty()) return result
        return multiSpaceRegex.replace(
            nonAlnumSpaceRegex.replace(normalizeFullwidthAndDiacritics(raw), " "),
            " "
        ).trim()
    }

    fun normalizeAlbumForMatch(raw: String): String {
        if (isUnknownAlbumValue(raw)) return ""
        val base = stripAllBrackets(normalizeAlbum(raw))
        val deaccented = normalizeFullwidthAndDiacritics(base)
        val withoutNoise = albumNoiseTokensRegex.replace(deaccented, " ")
        val alnum = nonAlnumSpaceRegex.replace(withoutNoise, " ")
        return multiSpaceRegex.replace(alnum, " ").trim()
    }

    fun extractNormalizedArtists(rawArtist: String, rawTitle: String = ""): List<String> {
        val result = LinkedHashSet<String>()

        fun addCleanedArtist(candidate: String) {
            if (isUnknownArtistValue(candidate)) return
            val deaccented = normalizeFullwidthAndDiacritics(stripAllBrackets(candidate))
            val alnum = multiSpaceRegex.replace(nonAlnumSpaceRegex.replace(deaccented, " "), " ").trim()
            if (alnum.isNotEmpty()) {
                result.add(alnum)
                if (alnum.startsWith("the ") && alnum.length > 5) {
                    result.add(alnum.removePrefix("the ").trim())
                }
            }
            val collapsed = nonAlnumSpaceRegex.replace(deaccented, "").replace(" ", "").trim()
            if (collapsed.length >= 2 && collapsed != alnum) {
                result.add(collapsed)
            }
        }

        if (!isUnknownArtistValue(rawArtist)) {
            val withoutFeat = inlineFeatRegex.replace(featParenRegex.replace(rawArtist, " "), "")
            addCleanedArtist(withoutFeat)
            artistSplitRegex.split(rawArtist).forEach { part ->
                val trimmed = part.trim()
                if (trimmed.length >= 2) addCleanedArtist(trimmed)
            }
            featParenRegex.findAll(rawArtist).forEach { m ->
                val inner = m.value.trim('(', ')', '[', ']', '{', '}', '（', '）', '【', '】')
                    .replace(featPrefixStripRegex, "")
                artistSplitRegex.split(inner).forEach { part ->
                    if (part.trim().length >= 2) addCleanedArtist(part.trim())
                }
            }
        }

        if (rawTitle.isNotBlank()) {
            featParenRegex.findAll(rawTitle).forEach { m ->
                val inner = m.value.trim('(', ')', '[', ']', '{', '}', '（', '）', '【', '】')
                    .replace(featPrefixStripRegex, "")
                artistSplitRegex.split(inner).forEach { part ->
                    if (part.trim().length >= 2) addCleanedArtist(part.trim())
                }
            }
            inlineFeatRegex.find(rawTitle)?.let { m ->
                val inner = m.value.replace(inlineFeatPrefixStripRegex, "")
                artistSplitRegex.split(inner).forEach { part ->
                    if (part.trim().length >= 2) addCleanedArtist(part.trim())
                }
            }
        }

        return result.toList()
    }

    fun isHiraganaOrKatakana(ch: Char): Boolean = ch in '\u3040'..'\u30FF' || ch in '\u31F0'..'\u31FF'
    fun isHanIdeograph(ch: Char): Boolean = ch in '\u4E00'..'\u9FFF' || ch in '\u3400'..'\u4DBF'
    fun isHangul(ch: Char): Boolean = ch in '\uAC00'..'\uD7AF' || ch in '\u1100'..'\u11FF' || ch in '\u3130'..'\u318F'
    fun isCyrillic(ch: Char): Boolean = ch in '\u0400'..'\u04FF'
    fun isLatin(ch: Char): Boolean = ch in 'A'..'Z' || ch in 'a'..'z' || ch in '\u00C0'..'\u024F'

    fun isCjkCharacter(ch: Char): Boolean =
        isHiraganaOrKatakana(ch) || isHanIdeograph(ch) || isHangul(ch)

    fun detectTextScript(text: String): LyricsScriptType {
        var kanaCount = 0
        var hanCount = 0
        var hangulCount = 0
        var cyrillicCount = 0
        var latinCount = 0

        for (ch in text) {
            when {
                isHiraganaOrKatakana(ch) -> kanaCount++
                isHangul(ch) -> hangulCount++
                isHanIdeograph(ch) -> hanCount++
                isCyrillic(ch) -> cyrillicCount++
                isLatin(ch) -> latinCount++
            }
        }

        val totalLetters = (kanaCount + hanCount + hangulCount + cyrillicCount + latinCount).coerceAtLeast(1)
        if (kanaCount >= 1 && (kanaCount + hanCount) >= 1 && latinCount == 0 && cyrillicCount == 0) return LyricsScriptType.CJK_JAPANESE
        if (kanaCount >= 2 || (kanaCount > 0 && hanCount > 0)) return LyricsScriptType.CJK_JAPANESE
        if (hangulCount >= 1 && latinCount == 0 && cyrillicCount == 0) return LyricsScriptType.HANGUL
        if (hangulCount >= 2 && hangulCount * 5 >= totalLetters) return LyricsScriptType.HANGUL
        if (hanCount >= 1 && latinCount == 0 && cyrillicCount == 0) return LyricsScriptType.CJK_CHINESE
        if (hanCount >= 2 && hanCount * 5 >= totalLetters) return LyricsScriptType.CJK_CHINESE
        if (cyrillicCount > latinCount && cyrillicCount >= 1) return LyricsScriptType.CYRILLIC
        if (latinCount >= 1) return LyricsScriptType.LATIN
        return LyricsScriptType.OTHER
    }

    fun detectTrackScript(title: String, artist: String, album: String): LyricsScriptType =
        detectTextScript("$title $artist $album")

    fun areInDifferentScripts(a: String, b: String): Boolean {
        if (a.isBlank() || b.isBlank()) return false
        val scriptA = detectTextScript(a)
        val scriptB = detectTextScript(b)
        if (scriptA == LyricsScriptType.OTHER || scriptB == LyricsScriptType.OTHER) return false
        if (scriptA == scriptB) return false
        if ((scriptA == LyricsScriptType.CJK_JAPANESE && scriptB == LyricsScriptType.CJK_CHINESE) ||
            (scriptA == LyricsScriptType.CJK_CHINESE && scriptB == LyricsScriptType.CJK_JAPANESE)
        ) {
            val hanA = a.filter { isHanIdeograph(it) }.toSet()
            val hanB = b.filter { isHanIdeograph(it) }.toSet()
            if (hanA.intersect(hanB).isNotEmpty()) return false
        }
        return true
    }

    fun computeStringSimilarity(normA: String, normB: String): Double {
        val a = normA.trim()
        val b = normB.trim()
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0

        val collapsedA = a.replace(" ", "")
        val collapsedB = b.replace(" ", "")
        if (collapsedA.isNotEmpty() && collapsedA == collapsedB) return 0.96

        val levSim = normalizedLevenshtein(a, b)
        val jwSim = jaroWinkler(a, b)
        val tokenSim = tokenJaccardSimilarity(a, b)

        var combined = 0.45 * tokenSim + 0.30 * levSim + 0.25 * jwSim
        if (tokenSim >= 0.85) {
            combined = max(combined, 0.88)
        }
        return combined.coerceIn(0.0, 1.0)
    }

    private fun tokenJaccardSimilarity(a: String, b: String): Double {
        val hasCjk = a.any { isCjkCharacter(it) } || b.any { isCjkCharacter(it) }
        val tokensA = if (hasCjk) {
            a.filter { !it.isWhitespace() }.map { it.toString() }.toSet()
        } else {
            a.split(' ').filter { it.isNotBlank() }.toSet()
        }
        val tokensB = if (hasCjk) {
            b.filter { !it.isWhitespace() }.map { it.toString() }.toSet()
        } else {
            b.split(' ').filter { it.isNotBlank() }.toSet()
        }
        if (tokensA.isEmpty() || tokensB.isEmpty()) return 0.0
        if (tokensA == tokensB) return 1.0

        var matchedWeight = 0.0
        val usedB = HashSet<String>()
        for (ta in tokensA) {
            if (tokensB.contains(ta)) {
                matchedWeight += 1.0
                usedB.add(ta)
            } else {
                val bestFuzzy = tokensB
                    .filter { !usedB.contains(it) }
                    .maxOfOrNull { tb ->
                        val sim = max(normalizedLevenshtein(ta, tb), jaroWinkler(ta, tb))
                        if (sim >= 0.82) sim else 0.0
                    } ?: 0.0
                matchedWeight += bestFuzzy
            }
        }
        val unionSize = (tokensA.size + tokensB.size - matchedWeight).coerceAtLeast(1.0)
        return (matchedWeight / unionSize).coerceIn(0.0, 1.0)
    }

    private fun normalizedLevenshtein(a: String, b: String): Double {
        if (a == b) return 1.0
        val maxLen = max(a.length, b.length)
        if (maxLen == 0) return 1.0
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(
                    curr[j - 1] + 1,
                    prev[j] + 1,
                    prev[j - 1] + cost
                )
            }
            System.arraycopy(curr, 0, prev, 0, b.length + 1)
        }
        val dist = prev[b.length]
        return (1.0 - dist.toDouble() / maxLen.toDouble()).coerceIn(0.0, 1.0)
    }

    private fun jaroWinkler(s1: String, s2: String): Double {
        if (s1 == s2) return 1.0
        val len1 = s1.length
        val len2 = s2.length
        if (len1 == 0 || len2 == 0) return 0.0

        val matchDistance = (max(len1, len2) / 2 - 1).coerceAtLeast(0)
        val s1Matches = BooleanArray(len1)
        val s2Matches = BooleanArray(len2)

        var matches = 0
        for (i in 0 until len1) {
            val start = max(0, i - matchDistance)
            val end = min(i + matchDistance + 1, len2)
            for (j in start until end) {
                if (s2Matches[j]) continue
                if (s1[i] != s2[j]) continue
                s1Matches[i] = true
                s2Matches[j] = true
                matches++
                break
            }
        }
        if (matches == 0) return 0.0

        var transpositions = 0
        var k = 0
        for (i in 0 until len1) {
            if (!s1Matches[i]) continue
            while (!s2Matches[k]) k++
            if (s1[i] != s2[k]) transpositions++
            k++
        }

        val m = matches.toDouble()
        val jaro = (m / len1 + m / len2 + (m - transpositions / 2.0) / m) / 3.0
        var prefix = 0
        val maxPrefix = minOf(4, len1, len2)
        while (prefix < maxPrefix && s1[prefix] == s2[prefix]) {
            prefix++
        }
        return (jaro + prefix * 0.1 * (1.0 - jaro)).coerceIn(0.0, 1.0)
    }

    fun evaluateLyricsMetadataMatch(query: LyricsQuery, candidate: LyricsCandidate): MetadataEvaluation {
        if (candidate.isTrustedLocalSource) {
            return MetadataEvaluation(
                titleSimilarity = 1.0,
                artistSimilarity = 1.0,
                albumSimilarity = null,
                isTitleCrossScript = false,
                isArtistCrossScript = false,
                isTitleRejected = false,
                isStrictMatch = true,
                isRelaxedMatch = true,
                isTitleOnlyMatch = true,
                scoreDelta = 2_800,
                normalizedConfidence = 1.0
            )
        }

        return evaluateGenericTrackMatch(
            queryRawTitle = query.rawTitle,
            queryNormalizedTitle = query.normalizedTitle,
            queryTitleWithoutBrackets = query.titleWithoutBrackets,
            queryRawArtist = query.rawArtist,
            queryRawAlbum = query.rawAlbum,
            queryDurationSec = query.durationSec,
            queryYear = null,
            candRawTitle = candidate.matchedTitle.orEmpty(),
            candRawArtist = candidate.matchedArtist.orEmpty(),
            candExtraArtists = emptyList(),
            candRawAlbum = candidate.matchedAlbum.orEmpty(),
            candDurationSec = candidate.candidateDurationSec,
            candYear = null,
            isExactQueryEcho = candidate.isExactQueryMatch
        )
    }

    fun evaluateGenericTrackMatch(
        queryRawTitle: String,
        queryNormalizedTitle: String = normalizeTitle(queryRawTitle),
        queryTitleWithoutBrackets: String = stripAllBrackets(queryNormalizedTitle),
        queryRawArtist: String,
        queryRawAlbum: String,
        queryDurationSec: Int,
        queryYear: Int? = null,
        candRawTitle: String,
        candRawArtist: String,
        candExtraArtists: List<String> = emptyList(),
        candRawAlbum: String,
        candDurationSec: Int? = null,
        candYear: Int? = null,
        isExactQueryEcho: Boolean = false
    ): MetadataEvaluation {
        val queryTitles = LinkedHashSet<String>().apply {
            val t1 = normalizeTitleForMatch(queryRawTitle)
            if (t1.isNotBlank()) add(t1)
            val t2 = normalizeTitleForMatch(queryNormalizedTitle)
            if (t2.isNotBlank()) add(t2)
            val t3 = normalizeTitleForMatch(queryTitleWithoutBrackets)
            if (t3.isNotBlank()) add(t3)
            val dashParts = queryRawTitle.split(titleDashSplitRegex, limit = 2)
            if (dashParts.size == 2) {
                val rhs = normalizeTitleForMatch(dashParts[1])
                if (rhs.isNotBlank()) add(rhs)
            }
        }.toList()

        val candNormTitle = normalizeTitleForMatch(candRawTitle)
        var titleSim: Double? = null
        var isTitleCrossScript = false
        if (candNormTitle.isNotBlank() && queryTitles.isNotEmpty()) {
            val sameScriptPairs = queryTitles.filter { !areInDifferentScripts(it, candNormTitle) }
            if (sameScriptPairs.isEmpty()) {
                isTitleCrossScript = true
            } else {
                titleSim = sameScriptPairs.maxOf { qt -> computeStringSimilarity(qt, candNormTitle) }
            }
        }

        val queryArtists = extractNormalizedArtists(queryRawArtist, queryRawTitle)
        val candArtists = LinkedHashSet<String>().apply {
            addAll(extractNormalizedArtists(candRawArtist, candRawTitle))
            candExtraArtists.forEach { extra -> addAll(extractNormalizedArtists(extra)) }
        }.toList()

        var artistSim: Double? = null
        var isArtistCrossScript = false
        if (queryArtists.isNotEmpty() && candArtists.isNotEmpty()) {
            var bestSameScriptSim = -1.0
            var anySameScript = false
            for (qa in queryArtists) {
                for (ca in candArtists) {
                    if (!areInDifferentScripts(qa, ca)) {
                        anySameScript = true
                        val sim = computeStringSimilarity(qa, ca)
                        if (sim > bestSameScriptSim) bestSameScriptSim = sim
                    }
                }
            }
            if (!anySameScript) {
                isArtistCrossScript = true
            } else {
                artistSim = bestSameScriptSim.coerceIn(0.0, 1.0)
            }
        }

        val queryNormAlbum = normalizeAlbumForMatch(queryRawAlbum)
        val candNormAlbum = normalizeAlbumForMatch(candRawAlbum)
        var albumSim: Double? = null
        if (queryNormAlbum.isNotBlank() && candNormAlbum.isNotBlank() && !areInDifferentScripts(queryNormAlbum, candNormAlbum)) {
            albumSim = computeStringSimilarity(queryNormAlbum, candNormAlbum)
        }

        val isTitleRejected = titleSim != null && !isTitleCrossScript && titleSim < TITLE_REJECTION_THRESHOLD

        var scoreDelta = 0
        if (isExactQueryEcho && candRawTitle.isEmpty() && candRawArtist.isEmpty()) {
            scoreDelta += 450
        } else {
            if (titleSim != null) {
                scoreDelta += when {
                    titleSim >= 0.92 -> 1_100
                    titleSim >= 0.80 -> 850
                    titleSim >= STRICT_TITLE_THRESHOLD -> 550
                    titleSim >= TITLE_REJECTION_THRESHOLD -> 150
                    else -> -8_000
                }
            }

            if (artistSim != null) {
                scoreDelta += when {
                    artistSim >= 0.90 -> 1_500
                    artistSim >= 0.75 -> 1_150
                    artistSim >= STRICT_ARTIST_THRESHOLD -> 800
                    artistSim >= 0.40 -> -200
                    else -> -2_800
                }
            }

            if (titleSim != null && titleSim >= 0.80 && artistSim != null && artistSim >= STRICT_ARTIST_THRESHOLD) {
                scoreDelta += 900
            } else if (titleSim != null && titleSim >= 0.85 && isArtistCrossScript) {
                scoreDelta += 450
            } else if (isTitleCrossScript && artistSim != null && artistSim >= 0.80) {
                scoreDelta += 450
            }

            if (albumSim != null && albumSim >= 0.75) {
                scoreDelta += 220
            }

            if (queryYear != null && queryYear > 0 && candYear != null && candYear > 0) {
                val yearDiff = abs(queryYear - candYear)
                if (yearDiff == 0) scoreDelta += 140
                else if (yearDiff <= 1) scoreDelta += 80
            }

            if (isExactQueryEcho && scoreDelta > 600) {
                scoreDelta = 600
            }
        }

        val hasTrackArtist = queryArtists.isNotEmpty()
        val hasTrackAlbum = queryNormAlbum.isNotBlank()
        val hasCandMetadata = candNormTitle.isNotBlank() || candArtists.isNotEmpty()

        val titleOkStrict = !isTitleRejected && (titleSim == null || isTitleCrossScript || titleSim >= STRICT_TITLE_THRESHOLD)
        val artistOkStrict = !hasTrackArtist || artistSim == null || isArtistCrossScript || artistSim >= STRICT_ARTIST_THRESHOLD
        val isStrictMatch = !isTitleRejected && (!hasCandMetadata || (titleOkStrict && artistOkStrict))

        val durDiff = if (candDurationSec != null && candDurationSec > 0 && queryDurationSec > 0) {
            abs(queryDurationSec - candDurationSec)
        } else {
            null
        }
        val durationClose = durDiff == null || durDiff <= 3
        val titleOkRelaxed = !isTitleRejected && (titleSim == null || isTitleCrossScript || titleSim >= RELAXED_TITLE_THRESHOLD)
        val isRelaxedMatch = !isTitleRejected && titleOkRelaxed && durationClose

        val isTitleOnlyMatch = !isTitleRejected &&
            !hasTrackArtist &&
            !hasTrackAlbum &&
            (titleSim == null || isTitleCrossScript || titleSim >= 0.60)

        val normConfidence = computeNormalizedTrackConfidence(
            titleSim = titleSim,
            artistSim = artistSim,
            albumSim = albumSim,
            isTitleCrossScript = isTitleCrossScript,
            isArtistCrossScript = isArtistCrossScript,
            hasQueryArtist = hasTrackArtist,
            hasQueryAlbum = hasTrackAlbum,
            durationDiffSec = durDiff,
            queryYear = queryYear,
            candYear = candYear
        )

        return MetadataEvaluation(
            titleSimilarity = titleSim,
            artistSimilarity = artistSim,
            albumSimilarity = albumSim,
            isTitleCrossScript = isTitleCrossScript,
            isArtistCrossScript = isArtistCrossScript,
            isTitleRejected = isTitleRejected,
            isStrictMatch = isStrictMatch,
            isRelaxedMatch = isRelaxedMatch,
            isTitleOnlyMatch = isTitleOnlyMatch,
            scoreDelta = scoreDelta,
            normalizedConfidence = normConfidence
        )
    }

    private fun computeNormalizedTrackConfidence(
        titleSim: Double?,
        artistSim: Double?,
        albumSim: Double?,
        isTitleCrossScript: Boolean,
        isArtistCrossScript: Boolean,
        hasQueryArtist: Boolean,
        hasQueryAlbum: Boolean,
        durationDiffSec: Int?,
        queryYear: Int?,
        candYear: Int?
    ): Double {
        val tScore = when {
            titleSim != null -> titleSim
            isTitleCrossScript -> 0.72
            else -> 0.50
        }
        if (titleSim != null && !isTitleCrossScript && titleSim < TITLE_REJECTION_THRESHOLD) {
            return (titleSim * 0.4).coerceIn(0.0, 0.35)
        }

        val aScore = when {
            !hasQueryArtist -> tScore * 0.90
            artistSim != null -> artistSim
            isArtistCrossScript -> 0.75
            else -> 0.45
        }

        if (hasQueryArtist && artistSim != null && !isArtistCrossScript && artistSim < 0.45) {
            return (0.30 * tScore + 0.20 * artistSim).coerceIn(0.0, 0.42)
        }

        var weighted = if (hasQueryArtist) {
            0.52 * tScore + 0.38 * aScore
        } else {
            0.82 * tScore
        }

        if (hasQueryAlbum && albumSim != null) {
            weighted += 0.06 * albumSim
        } else {
            weighted += 0.04 * tScore
        }

        if (durationDiffSec != null) {
            weighted += when {
                durationDiffSec <= 3 -> 0.06
                durationDiffSec <= 6 -> 0.02
                durationDiffSec > 15 -> -0.10
                else -> -0.03
            }
        } else {
            weighted += 0.02
        }

        if (queryYear != null && queryYear > 0 && candYear != null && candYear > 0) {
            if (abs(queryYear - candYear) <= 1) weighted += 0.02
        }

        return weighted.coerceIn(0.0, 1.0)
    }

    fun evaluateAlbumMatch(
        queryAlbumTitle: String,
        queryArtist: String,
        queryYear: Int? = null,
        queryTrackCount: Int = 0,
        candAlbumTitle: String,
        candArtist: String,
        candYear: Int? = null,
        candTrackCount: Int = 0
    ): Double {
        val normQueryAlbum = normalizeAlbumForMatch(queryAlbumTitle).ifBlank { normalizeTitleForMatch(queryAlbumTitle) }
        val normCandAlbum = normalizeAlbumForMatch(candAlbumTitle).ifBlank { normalizeTitleForMatch(candAlbumTitle) }

        val albumSim = if (normQueryAlbum.isNotBlank() && normCandAlbum.isNotBlank()) {
            if (areInDifferentScripts(normQueryAlbum, normCandAlbum)) 0.72
            else computeStringSimilarity(normQueryAlbum, normCandAlbum)
        } else {
            0.50
        }

        val queryArtists = extractNormalizedArtists(queryArtist)
        val candArtists = extractNormalizedArtists(candArtist)
        var artistSim: Double? = null
        var artistCrossScript = false
        if (queryArtists.isNotEmpty() && candArtists.isNotEmpty()) {
            var best = -1.0
            var anySame = false
            for (qa in queryArtists) {
                for (ca in candArtists) {
                    if (!areInDifferentScripts(qa, ca)) {
                        anySame = true
                        val s = computeStringSimilarity(qa, ca)
                        if (s > best) best = s
                    }
                }
            }
            if (!anySame) artistCrossScript = true
            else artistSim = best.coerceIn(0.0, 1.0)
        }

        val hasArtist = queryArtists.isNotEmpty()
        if (hasArtist && artistSim != null && !artistCrossScript && artistSim < 0.42) {
            return (0.35 * albumSim + 0.15 * artistSim).coerceIn(0.0, 0.44)
        }

        val effectiveArtistScore = when {
            !hasArtist -> albumSim * 0.90
            artistSim != null -> artistSim
            artistCrossScript -> 0.75
            else -> 0.50
        }

        var score = if (hasArtist) {
            0.56 * albumSim + 0.36 * effectiveArtistScore
        } else {
            0.88 * albumSim
        }

        if (queryYear != null && queryYear > 0 && candYear != null && candYear > 0) {
            if (abs(queryYear - candYear) <= 1) score += 0.04
        } else {
            score += 0.02
        }

        if (queryTrackCount > 0 && candTrackCount > 0) {
            val diff = abs(queryTrackCount - candTrackCount)
            if (diff == 0) score += 0.04
            else if (diff <= 2) score += 0.02
        } else {
            score += 0.02
        }

        return score.coerceIn(0.0, 1.0)
    }

    fun normalizeText(raw: String, stripBrackets: Boolean = false): String {
        if (raw.isBlank()) return ""
        val base = if (stripBrackets) {
            normalizeTitleForMatch(raw)
        } else {
            normalizeAlbumForMatch(raw).ifBlank { normalizeTitleForMatch(raw) }
        }
        return base.trim()
    }

    fun fieldSimilarity(a: String, b: String, stripBrackets: Boolean = true): Double {
        val normA = normalizeText(a, stripBrackets = stripBrackets)
        val normB = normalizeText(b, stripBrackets = stripBrackets)
        if (normA.isEmpty() || normB.isEmpty()) return 0.0
        if (normA == normB) return 1.0
        if (areInDifferentScripts(normA, normB)) return 0.55
        return computeStringSimilarity(normA, normB)
    }

    fun evaluateGenericTrackMatch(
        queryTitle: String,
        queryArtist: String,
        queryAlbum: String,
        queryDurationMs: Long,
        queryYear: Int? = null,
        candidateTitle: String,
        candidateArtists: List<String>,
        candidateAlbum: String,
        candidateDurationMs: Long? = null,
        candidateYear: Int? = null
    ): Double {
        val primaryCandArtist = candidateArtists.firstOrNull().orEmpty()
        val extraCandArtists = if (candidateArtists.size > 1) candidateArtists.drop(1) else emptyList()
        val evaluation = evaluateGenericTrackMatch(
            queryRawTitle = queryTitle,
            queryNormalizedTitle = normalizeTitleForMatch(queryTitle),
            queryTitleWithoutBrackets = normalizeTitleForMatch(queryTitle),
            queryRawArtist = queryArtist,
            queryRawAlbum = queryAlbum,
            queryDurationSec = (queryDurationMs / 1000L).toInt(),
            queryYear = queryYear,
            candRawTitle = candidateTitle,
            candRawArtist = primaryCandArtist,
            candExtraArtists = extraCandArtists,
            candRawAlbum = candidateAlbum,
            candDurationSec = candidateDurationMs?.let { (it / 1000L).toInt() },
            candYear = candidateYear,
            isExactQueryEcho = false
        )
        return evaluation.normalizedConfidence
    }

    fun evaluateAlbumMatch(
        queryAlbum: String,
        queryArtist: String,
        queryYear: Int? = null,
        queryTrackCount: Int? = null,
        candidateAlbum: String,
        candidateArtists: List<String>,
        candidateYear: Int? = null,
        candidateTrackCount: Int? = null
    ): Double {
        return evaluateAlbumMatch(
            queryAlbumTitle = queryAlbum,
            queryArtist = queryArtist,
            queryYear = queryYear,
            queryTrackCount = queryTrackCount ?: 0,
            candAlbumTitle = candidateAlbum,
            candArtist = candidateArtists.joinToString(", "),
            candYear = candidateYear,
            candTrackCount = candidateTrackCount ?: 0
        )
    }

    fun computeDHash64(luminance9x8: IntArray): Long {
        require(luminance9x8.size >= 72) { "Expected 9x8 (72) luminance values" }
        var hash = 0L
        var bitIndex = 0
        for (y in 0 until 8) {
            val rowOffset = y * 9
            for (x in 0 until 8) {
                val leftLuma = luminance9x8[rowOffset + x]
                val rightLuma = luminance9x8[rowOffset + x + 1]
                if (leftLuma > rightLuma) {
                    hash = hash or (1L shl bitIndex)
                }
                bitIndex++
            }
        }
        return hash
    }

    fun computeDHash64(bitmap: Bitmap): Long {
        val scaled = if (bitmap.width == 9 && bitmap.height == 8) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, 9, 8, true)
        }
        try {
            var hash = 0L
            var bitIndex = 0
            for (y in 0 until 8) {
                for (x in 0 until 8) {
                    val leftPixel = scaled.getPixel(x, y)
                    val rightPixel = scaled.getPixel(x + 1, y)
                    val leftLuma = Color.red(leftPixel) * 299 + Color.green(leftPixel) * 587 + Color.blue(leftPixel) * 114
                    val rightLuma = Color.red(rightPixel) * 299 + Color.green(rightPixel) * 587 + Color.blue(rightPixel) * 114
                    if (leftLuma > rightLuma) {
                        hash = hash or (1L shl bitIndex)
                    }
                    bitIndex++
                }
            }
            return hash
        } finally {
            if (scaled !== bitmap) {
                scaled.recycle()
            }
        }
    }

    fun hammingDistance64(hashA: Long, hashB: Long): Int =
        java.lang.Long.bitCount(hashA xor hashB)
}

package com.dentarune.player.data.lyrics

import com.dentarune.player.data.match.MetadataMatcher
import com.dentarune.player.data.model.AudioTrack
import com.dentarune.player.data.model.TimedLyric
import com.dentarune.player.data.model.TimedWord
import kotlin.math.abs
import kotlin.math.min

enum class LyricsScriptType {
    CJK_JAPANESE,
    CJK_CHINESE,
    HANGUL,
    CYRILLIC,
    LATIN,
    OTHER;

    val isCjkOrHangul: Boolean
        get() = this == CJK_JAPANESE || this == CJK_CHINESE || this == HANGUL
}

data class LyricsSearchVariant(
    val title: String,
    val artist: String,
    val album: String
)

data class LyricsQuery(
    val rawTitle: String,
    val rawArtist: String,
    val rawAlbum: String,
    val normalizedTitle: String,
    val titleWithoutBrackets: String,
    val normalizedArtist: String,
    val primaryArtist: String,
    val normalizedAlbum: String,
    val durationMs: Long,
    val durationSec: Int,
    val filePath: String,
    val trackScript: LyricsScriptType,
    val variants: List<LyricsSearchVariant>
)

data class LyricsCandidate(
    val lines: List<TimedLyric>,
    val isSynced: Boolean,
    val hasWordTiming: Boolean,
    val scriptType: LyricsScriptType,
    val sourceName: String,
    val candidateDurationSec: Int? = null,
    val nonMonotonicLineCount: Int = 0,
    val nonMonotonicWordCount: Int = 0,
    val matchedTitle: String? = null,
    val matchedArtist: String? = null,
    val matchedAlbum: String? = null,
    val isExactQueryMatch: Boolean = false,
    val isTrustedLocalSource: Boolean = false
) {
    fun withMetadata(
        title: String? = matchedTitle,
        artist: String? = matchedArtist,
        album: String? = matchedAlbum,
        durationSec: Int? = candidateDurationSec,
        isExactQueryMatch: Boolean = this.isExactQueryMatch,
        isTrustedLocalSource: Boolean = this.isTrustedLocalSource
    ): LyricsCandidate = copy(
        matchedTitle = title?.trim()?.takeIf { it.isNotEmpty() } ?: matchedTitle,
        matchedArtist = artist?.trim()?.takeIf { it.isNotEmpty() } ?: matchedArtist,
        matchedAlbum = album?.trim()?.takeIf { it.isNotEmpty() } ?: matchedAlbum,
        candidateDurationSec = durationSec ?: candidateDurationSec,
        isExactQueryMatch = isExactQueryMatch,
        isTrustedLocalSource = isTrustedLocalSource
    )
}

sealed class ProviderResult {
    data class Found(val candidate: LyricsCandidate) : ProviderResult()
    data object NotFound : ProviderResult()
    data class Error(val reason: String = "", val retryAfterMs: Long = 0L) : ProviderResult()
}

interface LyricsProvider {
    val name: String
    val hostKey: String
        get() = LyricsCircuitBreaker.resolveHostKey(name)
    suspend fun fetch(query: LyricsQuery): LyricsCandidate?
    suspend fun fetchResult(query: LyricsQuery): ProviderResult {
        val candidate = fetch(query)
        return if (candidate != null) ProviderResult.Found(candidate) else ProviderResult.NotFound
    }
    suspend fun fetchResult(query: LyricsQuery, profile: LookupProfile): ProviderResult =
        fetchResult(query)
    suspend fun fetchAlternatives(
        query: LyricsQuery,
        maxResults: Int = 5,
        profile: LookupProfile = LookupProfile.INTERACTIVE
    ): List<LyricsCandidate> = listOfNotNull(fetch(query))
}

enum class AlternativeMatchQuality {
    EXACT,
    HIGH,
    MEDIUM,
    LOW
}

typealias LyricsMatchLevel = AlternativeMatchQuality

data class RankedLyricsAlternative(
    val candidate: LyricsCandidate,
    val score: Int,
    val matchQuality: AlternativeMatchQuality,
    val isCurrentActive: Boolean,
    val durationDeltaSec: Int?,
    val deduplicationKey: String
) {
    val isCurrent: Boolean get() = isCurrentActive
    val durationDiffSec: Int get() = durationDeltaSec ?: 0
    val matchLevel: AlternativeMatchQuality get() = matchQuality
}

object LyricsNormalizer {
    fun normalizeFullwidthAndDiacritics(input: String): String =
        MetadataMatcher.normalizeFullwidthAndDiacritics(input)

    fun normalizeTitle(raw: String): String =
        MetadataMatcher.normalizeTitle(raw)

    fun stripAllBrackets(title: String): String =
        MetadataMatcher.stripAllBrackets(title)

    fun isUnknownArtistValue(raw: String): Boolean =
        MetadataMatcher.isUnknownArtistValue(raw)

    fun isUnknownAlbumValue(raw: String): Boolean =
        MetadataMatcher.isUnknownAlbumValue(raw)

    fun normalizeArtist(raw: String): String =
        MetadataMatcher.normalizeArtist(raw)

    fun extractPrimaryArtist(normalizedArtist: String): String =
        MetadataMatcher.extractPrimaryArtist(normalizedArtist)

    fun normalizeAlbum(raw: String): String =
        MetadataMatcher.normalizeAlbum(raw)

    fun normalizeTitleForMatch(raw: String): String =
        MetadataMatcher.normalizeTitleForMatch(raw)

    fun normalizeAlbumForMatch(raw: String): String =
        MetadataMatcher.normalizeAlbumForMatch(raw)

    fun extractNormalizedArtists(rawArtist: String, rawTitle: String = ""): List<String> =
        MetadataMatcher.extractNormalizedArtists(rawArtist, rawTitle)

    fun buildQuery(track: AudioTrack): LyricsQuery {
        val rawTitle = track.title.ifBlank { track.displayTitle }
        val rawArtist = track.artist.ifBlank { track.displayArtist }
        val rawAlbum = track.album.ifBlank { track.displayAlbum }

        val normTitle = normalizeTitle(rawTitle)
        val noBracketsTitle = stripAllBrackets(normTitle)
        val normArtist = normalizeArtist(rawArtist)
        val primaryArtist = extractPrimaryArtist(normArtist)
        val normAlbum = normalizeAlbum(rawAlbum)
        val durationSec = (track.durationMs / 1000L).toInt().coerceAtLeast(1)

        val variants = LinkedHashSet<LyricsSearchVariant>()
        variants.add(LyricsSearchVariant(normTitle, normArtist, normAlbum))
        if (primaryArtist.isNotBlank() && !primaryArtist.equals(normArtist, ignoreCase = true)) {
            variants.add(LyricsSearchVariant(normTitle, primaryArtist, normAlbum))
        }
        if (noBracketsTitle.isNotBlank() && !noBracketsTitle.equals(normTitle, ignoreCase = true)) {
            variants.add(LyricsSearchVariant(noBracketsTitle, primaryArtist.ifBlank { normArtist }, normAlbum))
        }

        val detectedScript = LyricsScriptDetector.detectTrackScript(rawTitle, rawArtist, rawAlbum)

        return LyricsQuery(
            rawTitle = rawTitle,
            rawArtist = rawArtist,
            rawAlbum = rawAlbum,
            normalizedTitle = normTitle,
            titleWithoutBrackets = noBracketsTitle,
            normalizedArtist = normArtist,
            primaryArtist = primaryArtist,
            normalizedAlbum = normAlbum,
            durationMs = track.durationMs,
            durationSec = durationSec,
            filePath = track.filePath,
            trackScript = detectedScript,
            variants = variants.toList()
        )
    }

    fun isDurationAcceptable(
        queryDurationSec: Int,
        candidateDurationSec: Int?,
        toleranceSec: Int = 3,
        candidate: LyricsCandidate? = null
    ): Boolean {
        if (queryDurationSec > 0 && candidate != null && candidate.isSynced && candidate.lines.isNotEmpty()) {
            val queryDurationMs = queryDurationSec * 1000L
            val lastLineStartMs = candidate.lines.maxOf { it.timeMs }
            if (lastLineStartMs > queryDurationMs + 5_000L) {
                return false
            }
        }
        if (queryDurationSec <= 0 || candidateDurationSec == null || candidateDurationSec <= 0) return true
        return abs(queryDurationSec - candidateDurationSec) <= toleranceSec
    }
}

object LyricsTimingValidator {
    data class ValidationReport(
        val isMonotonicLines: Boolean,
        val isMonotonicWords: Boolean,
        val exceedsTrackDuration: Boolean,
        val startsSuspiciouslyLate: Boolean,
        val penaltyScore: Int
    )

    fun validate(candidate: LyricsCandidate, trackDurationMs: Long): ValidationReport {
        if (!candidate.isSynced || candidate.lines.isEmpty()) {
            return ValidationReport(
                isMonotonicLines = true,
                isMonotonicWords = true,
                exceedsTrackDuration = false,
                startsSuspiciouslyLate = false,
                penaltyScore = 0
            )
        }

        var nonMonotonicLines = candidate.nonMonotonicLineCount
        var nonMonotonicWords = candidate.nonMonotonicWordCount

        for (i in 1 until candidate.lines.size) {
            if (candidate.lines[i].timeMs < candidate.lines[i - 1].timeMs) {
                nonMonotonicLines++
            }
        }

        for (line in candidate.lines) {
            val words = line.words ?: continue
            var prevStart = -1L
            for (w in words) {
                if (w.endMs < w.startMs || (prevStart >= 0L && w.startMs < prevStart)) {
                    nonMonotonicWords++
                }
                prevStart = w.startMs
            }
        }

        val firstLineMs = candidate.lines.first().timeMs
        val lastLineStartMs = candidate.lines.maxOf { it.timeMs }
        val lastAnyEndMs = candidate.lines.maxOf { line ->
            maxOf(line.timeMs, line.endTimeMs ?: 0L, line.words?.maxOfOrNull { it.endMs } ?: 0L)
        }

        val exceedsTrackDuration = trackDurationMs > 0L && (
            lastLineStartMs > trackDurationMs + 5_000L ||
                lastAnyEndMs > trackDurationMs + 8_000L
            )
        val startsLate = trackDurationMs > 0L &&
            firstLineMs > 45_000L &&
            firstLineMs > (trackDurationMs * 0.65).toLong()

        var penalty = 0
        if (nonMonotonicLines > 0) {
            penalty += (nonMonotonicLines * 350).coerceAtMost(2_200)
        }
        if (nonMonotonicWords > 0) {
            penalty += (nonMonotonicWords * 250).coerceAtMost(1_800)
        }
        if (exceedsTrackDuration) {
            penalty += if (lastLineStartMs > trackDurationMs + 5_000L) 3_500 else 1_800
        }
        if (startsLate) {
            penalty += 2_000
        }
        if (candidate.lines.size >= 3 && lastLineStartMs <= firstLineMs) {
            penalty += 3_000
        }

        return ValidationReport(
            isMonotonicLines = nonMonotonicLines == 0,
            isMonotonicWords = nonMonotonicWords == 0,
            exceedsTrackDuration = exceedsTrackDuration,
            startsSuspiciouslyLate = startsLate,
            penaltyScore = penalty
        )
    }
}

object LyricsScriptDetector {

    const val TITLE_REJECTION_THRESHOLD = 0.45
    const val STRICT_TITLE_THRESHOLD = 0.68
    const val STRICT_ARTIST_THRESHOLD = 0.62
    const val RELAXED_TITLE_THRESHOLD = 0.78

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
        val scoreDelta: Int
    )

    fun isHiraganaOrKatakana(ch: Char): Boolean = ch in '\u3040'..'\u30FF' || ch in '\u31F0'..'\u31FF'
    fun isHanIdeograph(ch: Char): Boolean = ch in '\u4E00'..'\u9FFF' || ch in '\u3400'..'\u4DBF'
    fun isHangul(ch: Char): Boolean = ch in '\uAC00'..'\uD7AF' || ch in '\u1100'..'\u11FF' || ch in '\u3130'..'\u318F'
    fun isCyrillic(ch: Char): Boolean = ch in '\u0400'..'\u04FF'
    fun isLatin(ch: Char): Boolean = ch in 'A'..'Z' || ch in 'a'..'z' || ch in '\u00C0'..'\u024F'

    fun isCjkCharacter(ch: Char): Boolean =
        isHiraganaOrKatakana(ch) || isHanIdeograph(ch) || isHangul(ch)

    fun isCursiveOrComplexShapingChar(ch: Char): Boolean =
        ch in '\u0600'..'\u06FF' ||
            ch in '\u0750'..'\u077F' ||
            ch in '\u08A0'..'\u08FF' ||
            ch in '\uFB50'..'\uFDFF' ||
            ch in '\uFE70'..'\uFEFF' ||
            ch in '\u0700'..'\u074F' ||
            ch in '\u0900'..'\u0DFF' ||
            ch in '\u0E00'..'\u0EFF' ||
            ch in '\u0F00'..'\u109F'

    fun hasCursiveOrComplexShaping(text: String): Boolean =
        text.any { isCursiveOrComplexShapingChar(it) }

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

    fun detectTrackScript(title: String, artist: String, album: String): LyricsScriptType {
        val combined = "$title $artist $album"
        return detectTextScript(combined)
    }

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

    fun computeStringSimilarity(normA: String, normB: String): Double =
        MetadataMatcher.computeStringSimilarity(normA, normB)

    fun evaluateMetadataMatch(query: LyricsQuery, candidate: LyricsCandidate): MetadataEvaluation {
        val shared = MetadataMatcher.evaluateLyricsMetadataMatch(query, candidate)
        return MetadataEvaluation(
            titleSimilarity = shared.titleSimilarity,
            artistSimilarity = shared.artistSimilarity,
            albumSimilarity = shared.albumSimilarity,
            isTitleCrossScript = shared.isTitleCrossScript,
            isArtistCrossScript = shared.isArtistCrossScript,
            isTitleRejected = shared.isTitleRejected,
            isStrictMatch = shared.isStrictMatch,
            isRelaxedMatch = shared.isRelaxedMatch,
            isTitleOnlyMatch = shared.isTitleOnlyMatch,
            scoreDelta = shared.scoreDelta
        )
    }

    fun metadataMatchScore(query: LyricsQuery, candidate: LyricsCandidate): Int =
        evaluateMetadataMatch(query, candidate).scoreDelta

    fun isMetadataAcceptable(query: LyricsQuery, candidate: LyricsCandidate): Boolean {
        val eval = evaluateMetadataMatch(query, candidate)
        return !eval.isTitleRejected
    }

    fun selectBestCandidate(query: LyricsQuery, candidates: List<LyricsCandidate>): LyricsCandidate? {
        val nonEmpty = candidates.filter { it.lines.isNotEmpty() }
        if (nonEmpty.isEmpty()) return null

        val evaluated = nonEmpty
            .map { it to evaluateMetadataMatch(query, it) }
            .filter { (_, eval) -> !eval.isTitleRejected }

        if (evaluated.isEmpty()) return null

        val stage1 = evaluated.filter { (_, eval) -> eval.isStrictMatch }
        if (stage1.isNotEmpty()) {
            return stage1.maxByOrNull { (cand, _) -> scoreCandidate(query, cand) }?.first
        }

        val stage2 = evaluated.filter { (_, eval) -> eval.isRelaxedMatch }
        if (stage2.isNotEmpty()) {
            return stage2.maxByOrNull { (cand, _) -> scoreCandidate(query, cand) }?.first
        }

        val stage3 = evaluated.filter { (_, eval) -> eval.isTitleOnlyMatch }
        if (stage3.isNotEmpty()) {
            return stage3.maxByOrNull { (cand, _) -> scoreCandidate(query, cand) }?.first
        }

        return null
    }

    fun scoreCandidate(query: LyricsQuery, candidate: LyricsCandidate): Int {
        if (candidate.lines.isEmpty()) return -10_000
        val metaEval = evaluateMetadataMatch(query, candidate)
        if (metaEval.isTitleRejected) return -10_000

        var score = metaEval.scoreDelta

        score += when {
            candidate.hasWordTiming -> 3_000
            candidate.isSynced -> 2_000
            else -> 500
        }

        if (query.trackScript.isCjkOrHangul) {
            when {
                candidate.scriptType == query.trackScript -> score += 1_500
                candidate.scriptType.isCjkOrHangul -> score += 1_100
                candidate.scriptType == LyricsScriptType.LATIN -> {

                    score -= 1_200
                }
                else -> score -= 400
            }
        } else if (query.trackScript == LyricsScriptType.CYRILLIC && candidate.scriptType == LyricsScriptType.CYRILLIC) {
            score += 400
        }

        val candDur = candidate.candidateDurationSec
        if (candDur != null && query.durationSec > 0) {
            val diff = abs(query.durationSec - candDur)
            score += when {
                diff <= 1 -> 300
                diff <= 3 -> 200
                diff <= 6 -> 50
                else -> -600
            }
        }

        val validation = LyricsTimingValidator.validate(candidate, query.durationMs)
        score -= validation.penaltyScore

        score += candidate.lines.size.coerceAtMost(80)
        return score
    }

    private val dedupStripRegex = Regex("""[^\p{L}\p{N}\s]+""")
    private val dedupSpaceRegex = Regex("""\s+""")

    fun computeDeduplicationKey(lines: List<TimedLyric>): String {
        return lines.asSequence()
            .map { line ->
                val norm = LyricsNormalizer.normalizeFullwidthAndDiacritics(line.text)
                    .lowercase(java.util.Locale.ROOT)
                    .replace(dedupStripRegex, " ")
                    .replace(dedupSpaceRegex, " ")
                    .trim()
                norm
            }
            .filter { it.isNotEmpty() }
            .take(5)
            .joinToString("\n")
    }

    fun resolveCandidateEffectiveDurationSec(candidate: LyricsCandidate): Int? {
        val explicit = candidate.candidateDurationSec
        if (explicit != null && explicit > 0) return explicit
        if (candidate.isSynced && candidate.lines.isNotEmpty()) {
            val maxEndMs = candidate.lines.maxOfOrNull { it.effectiveEndTimeMs(it.timeMs) } ?: 0L
            if (maxEndMs > 0L) return (maxEndMs / 1000L).toInt()
        }
        return null
    }

    fun computeDurationDeltaSec(queryDurationSec: Int, candidate: LyricsCandidate): Int? {
        if (queryDurationSec <= 0) return null
        val candDur = resolveCandidateEffectiveDurationSec(candidate) ?: return null
        return candDur - queryDurationSec
    }

    fun isAcceptableAlternativeCandidate(query: LyricsQuery, candidate: LyricsCandidate): Boolean {
        if (candidate.lines.isEmpty()) return false
        val nonBlankLines = candidate.lines.count { it.text.isNotBlank() }
        if (nonBlankLines < 3) return false

        val eval = evaluateMetadataMatch(query, candidate)
        val isTitleClearlyDifferent = eval.isTitleRejected ||
            (eval.titleSimilarity != null && !eval.isTitleCrossScript && eval.titleSimilarity < TITLE_REJECTION_THRESHOLD)

        val candDur = resolveCandidateEffectiveDurationSec(candidate)
        val isDurationOffByMoreThan25Pct = if (query.durationSec > 0 && candDur != null && candDur > 0) {
            abs(candDur - query.durationSec).toDouble() / query.durationSec.toDouble() > 0.25
        } else {
            false
        }

        if (isTitleClearlyDifferent && isDurationOffByMoreThan25Pct) {
            return false
        }
        return true
    }

    fun scoreAlternativeCandidate(query: LyricsQuery, candidate: LyricsCandidate): Int {
        if (candidate.lines.isEmpty()) return -20_000
        val metaEval = evaluateMetadataMatch(query, candidate)
        if (!metaEval.isTitleRejected) {
            return scoreCandidate(query, candidate)
        }

        var score = -1_800
        val artistSim = metaEval.artistSimilarity
        if (artistSim != null) {
            score += when {
                artistSim >= 0.90 -> 900
                artistSim >= 0.65 -> 500
                artistSim < 0.40 -> -1_000
                else -> 0
            }
        }
        score += when {
            candidate.hasWordTiming -> 1_500
            candidate.isSynced -> 1_000
            else -> 250
        }
        val candDur = resolveCandidateEffectiveDurationSec(candidate)
        if (candDur != null && query.durationSec > 0) {
            val diff = abs(query.durationSec - candDur)
            score += when {
                diff <= 2 -> 300
                diff <= 5 -> 150
                diff <= 15 -> 0
                else -> -400
            }
        }
        score += candidate.lines.size.coerceAtMost(60)
        return score
    }

    fun evaluateAlternativeMatchQuality(query: LyricsQuery, candidate: LyricsCandidate): AlternativeMatchQuality {
        val eval = evaluateMetadataMatch(query, candidate)
        val durDelta = computeDurationDeltaSec(query.durationSec, candidate)
        val isDurClose = durDelta == null || abs(durDelta) <= 8
        val isExact = eval.isStrictMatch && (durDelta == null || durDelta == 0) &&
            eval.titleSimilarity != null && eval.titleSimilarity >= 0.90
        return when {
            isExact -> AlternativeMatchQuality.EXACT
            eval.isStrictMatch && isDurClose -> AlternativeMatchQuality.HIGH
            !eval.isTitleRejected && (
                eval.isStrictMatch ||
                    eval.isRelaxedMatch ||
                    eval.isTitleOnlyMatch ||
                    (eval.titleSimilarity != null && eval.titleSimilarity >= 0.55)
                ) -> AlternativeMatchQuality.MEDIUM
            else -> AlternativeMatchQuality.LOW
        }
    }

    fun deduplicateAndRankAlternatives(
        query: LyricsQuery,
        candidates: List<LyricsCandidate>,
        activeCandidate: LyricsCandidate? = null,
        activeLines: List<TimedLyric> = activeCandidate?.lines ?: emptyList(),
        activeSource: String = activeCandidate?.sourceName ?: "",
        currentLyricsLines: List<TimedLyric> = emptyList()
    ): List<RankedLyricsAlternative> {
        val effectiveLines = if (currentLyricsLines.isNotEmpty()) currentLyricsLines else activeLines
        val activeKey = if (effectiveLines.isNotEmpty()) computeDeduplicationKey(effectiveLines) else ""

        val combinedCandidates = mutableListOf<LyricsCandidate>()
        combinedCandidates.addAll(candidates)

        if (activeLines.isNotEmpty() && activeKey.isNotEmpty()) {
            val hasActiveInList = combinedCandidates.any { computeDeduplicationKey(it.lines) == activeKey }
            if (!hasActiveInList) {
                if (activeCandidate != null) {
                    combinedCandidates.add(0, activeCandidate)
                } else {
                    val activeScript = detectTextScript(activeLines.joinToString(" ") { it.text })
                    val activeHasWords = activeLines.any { !it.words.isNullOrEmpty() }
                    val activeSynced = activeHasWords || activeLines.any { it.timeMs > 0L }
                    combinedCandidates.add(
                        0,
                        LyricsCandidate(
                            lines = activeLines,
                            isSynced = activeSynced,
                            hasWordTiming = activeHasWords,
                            scriptType = activeScript,
                            sourceName = activeSource.ifBlank { "Saved" },
                            candidateDurationSec = query.durationSec.takeIf { it > 0 },
                            matchedTitle = query.rawTitle,
                            matchedArtist = query.rawArtist,
                            matchedAlbum = query.rawAlbum
                        )
                    )
                }
            }
        }

        val acceptable = combinedCandidates.filter { cand ->
            if (cand.lines.isEmpty()) return@filter false
            val key = computeDeduplicationKey(cand.lines)
            if (key.isEmpty()) return@filter false
            (activeKey.isNotEmpty() && key == activeKey) || isAcceptableAlternativeCandidate(query, cand)
        }

        val byKey = LinkedHashMap<String, RankedLyricsAlternative>()
        for (cand in acceptable) {
            val key = computeDeduplicationKey(cand.lines)
            if (key.isEmpty()) continue
            val candScore = scoreAlternativeCandidate(query, cand)
            val quality = evaluateAlternativeMatchQuality(query, cand)
            val deltaSec = computeDurationDeltaSec(query.durationSec, cand)
            val isActive = activeKey.isNotEmpty() && key == activeKey

            val existing = byKey[key]
            if (existing == null) {
                byKey[key] = RankedLyricsAlternative(
                    candidate = cand,
                    score = candScore,
                    matchQuality = quality,
                    isCurrentActive = isActive,
                    durationDeltaSec = deltaSec,
                    deduplicationKey = key
                )
            } else if (candScore > existing.score) {
                byKey[key] = RankedLyricsAlternative(
                    candidate = cand,
                    score = candScore,
                    matchQuality = quality,
                    isCurrentActive = existing.isCurrentActive || isActive,
                    durationDeltaSec = deltaSec ?: existing.durationDeltaSec,
                    deduplicationKey = key
                )
            } else if (isActive && !existing.isCurrentActive) {
                byKey[key] = existing.copy(isCurrentActive = true)
            }
        }

        return byKey.values.sortedWith(
            compareByDescending<RankedLyricsAlternative> { it.isCurrentActive }
                .thenByDescending { it.score }
        )
    }
}

object LyricsFormatParser {
    private val lineTimestampRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?\]""")
    private val wordTimestampRegex = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""")
    private val yrcLineHeaderRegex = Regex("""^\[(\d+),(\d+)\](.*)$""")

    private val yrcWordTimingTagRegex = Regex("""\((\d+),(\d+),\d+\)""")
    private val ttmlParagraphRegex = Regex("""<p\b([^>]*)>(.*?)</p>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val ttmlSpanRegex = Regex("""<span\b([^>]*)>(.*?)</span>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val attrBeginRegex = Regex("""\bbegin\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val attrEndRegex = Regex("""\bend\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val htmlTagStripRegex = Regex("""<[^>]+>""")
    private val lrcOffsetTagRegex = Regex("""^\[offset:\s*([+-]?\d+)\s*\]$""", RegexOption.IGNORE_CASE)
    private val lrcMetadataTagRegex = Regex("""^\[(ti|ar|al|by|offset|length|re|ve):.*\]$""", RegexOption.IGNORE_CASE)
    private val nonWhitespaceTokenRegex = Regex("""\S+\s*""")

    private fun parseMinutesSecondsMillis(minStr: String, secStr: String, fracStr: String?): Long {
        val min = minStr.toLongOrNull() ?: 0L
        val sec = secStr.toLongOrNull() ?: 0L
        val frac = fracStr.orEmpty()
        val ms = when (frac.length) {
            0 -> 0L
            1 -> (frac.toLongOrNull() ?: 0L) * 100L
            2 -> (frac.toLongOrNull() ?: 0L) * 10L
            else -> frac.take(3).toLongOrNull() ?: 0L
        }
        return min * 60_000L + sec * 1_000L + ms
    }

    fun parseLrc(rawLrc: String, sourceName: String, candidateDurationSec: Int? = null): LyricsCandidate? {
        if (rawLrc.isBlank()) return null
        val parsedLines = mutableListOf<TimedLyric>()
        val emptyLineEndMarkers = mutableListOf<Long>()
        var anyWordTiming = false
        var offsetMs = 0L
        var nonMonotonicLines = 0
        var nonMonotonicWords = 0
        var prevSingleLineTimeMs = -1L

        val lines = rawLrc.lines()
        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue

            val offsetMatch = lrcOffsetTagRegex.find(trimmed)
            if (offsetMatch != null) {
                offsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                continue
            }
            if (lrcMetadataTagRegex.matches(trimmed)) continue

            val lineMatches = lineTimestampRegex.findAll(trimmed).toList()
            if (lineMatches.isEmpty()) continue

            val lastBracketEnd = lineMatches.last().range.last + 1
            val contentAfterTimestamps = trimmed.substring(lastBracketEnd).trim()

            if (contentAfterTimestamps.isEmpty()) {
                for (lm in lineMatches) {
                    val tMs = parseMinutesSecondsMillis(
                        lm.groupValues[1],
                        lm.groupValues[2],
                        lm.groupValues.getOrNull(3)
                    )
                    emptyLineEndMarkers.add(tMs)
                }
                continue
            }

            val wordMatches = wordTimestampRegex.findAll(contentAfterTimestamps).toList()
            val plainText: String
            val wordsList: List<TimedWord>?

            if (wordMatches.isNotEmpty()) {
                val rawTimedSegments = mutableListOf<Pair<Long, String>>()
                var prevWStart = -1L
                for (i in wordMatches.indices) {
                    val m = wordMatches[i]
                    val wStart = parseMinutesSecondsMillis(
                        m.groupValues[1],
                        m.groupValues[2],
                        m.groupValues.getOrNull(3)
                    )
                    if (prevWStart >= 0L && wStart < prevWStart) {
                        nonMonotonicWords++
                    }
                    prevWStart = wStart
                    val segStart = m.range.last + 1
                    val segEnd = if (i + 1 < wordMatches.size) wordMatches[i + 1].range.first else contentAfterTimestamps.length
                    val tokenText = contentAfterTimestamps.substring(segStart, segEnd)
                    if (tokenText.isNotEmpty()) {
                        rawTimedSegments.add(wStart to tokenText)
                    } else if (i == wordMatches.lastIndex && rawTimedSegments.isNotEmpty()) {

                        emptyLineEndMarkers.add(wStart)
                    }
                }
                val lastTrailingEndMs = if (wordMatches.isNotEmpty()) {
                    val lastM = wordMatches.last()
                    if (lastM.range.last + 1 >= contentAfterTimestamps.length) {
                        parseMinutesSecondsMillis(
                            lastM.groupValues[1],
                            lastM.groupValues[2],
                            lastM.groupValues.getOrNull(3)
                        )
                    } else null
                } else null

                plainText = wordTimestampRegex.replace(contentAfterTimestamps, "").trim()
                if (rawTimedSegments.isNotEmpty()) {
                    val builtWords = mutableListOf<TimedWord>()
                    var runningStartFloor = 0L
                    for (i in rawTimedSegments.indices) {
                        val (rawStartMs, token) = rawTimedSegments[i]
                        val startMs = maxOf(rawStartMs, runningStartFloor)
                        val nextStartMs = when {
                            i + 1 < rawTimedSegments.size -> rawTimedSegments[i + 1].first
                            lastTrailingEndMs != null && lastTrailingEndMs > startMs -> lastTrailingEndMs
                            else -> startMs + 450L
                        }
                        val endMs = nextStartMs.coerceAtLeast(startMs + 80L)
                        builtWords.addAll(subdivideTokenIfNeeded(token, startMs, endMs))
                        runningStartFloor = startMs
                    }
                    wordsList = builtWords.takeIf { it.isNotEmpty() }
                    if (wordsList != null) anyWordTiming = true
                } else {
                    wordsList = null
                }
            } else {
                plainText = contentAfterTimestamps
                wordsList = null
            }

            if (plainText.isEmpty()) {
                for (lm in lineMatches) {
                    val tMs = parseMinutesSecondsMillis(
                        lm.groupValues[1],
                        lm.groupValues[2],
                        lm.groupValues.getOrNull(3)
                    )
                    emptyLineEndMarkers.add(tMs)
                }
                continue
            }

            val baseLineTimeMs = parseMinutesSecondsMillis(
                lineMatches.first().groupValues[1],
                lineMatches.first().groupValues[2],
                lineMatches.first().groupValues.getOrNull(3)
            )
            if (lineMatches.size == 1) {
                if (prevSingleLineTimeMs >= 0L && baseLineTimeMs < prevSingleLineTimeMs) {
                    nonMonotonicLines++
                }
                prevSingleLineTimeMs = baseLineTimeMs
            }

            for (lm in lineMatches) {
                val lineTimeMs = parseMinutesSecondsMillis(
                    lm.groupValues[1],
                    lm.groupValues[2],
                    lm.groupValues.getOrNull(3)
                )

                val deltaMs = lineTimeMs - baseLineTimeMs
                val shiftedWords = if (wordsList != null && deltaMs != 0L) {
                    wordsList.map { w ->
                        w.copy(
                            startMs = (w.startMs + deltaMs).coerceAtLeast(0L),
                            endMs = (w.endMs + deltaMs).coerceAtLeast(0L)
                        )
                    }
                } else {
                    wordsList
                }
                parsedLines.add(
                    TimedLyric(
                        timeMs = lineTimeMs,
                        text = plainText,
                        words = shiftedWords
                    )
                )
            }
        }

        if (parsedLines.isEmpty()) return null

        val offsetAdjustedLines = if (offsetMs != 0L) {
            parsedLines.map { line ->
                val shiftedEnd = (line.endMs ?: line.endTimeMs)?.let { (it + offsetMs).coerceAtLeast(0L) }
                line.copy(
                    timeMs = (line.timeMs + offsetMs).coerceAtLeast(0L),
                    endTimeMs = shiftedEnd,
                    endMs = shiftedEnd,
                    words = line.words?.map { w ->
                        val s = (w.startMs + offsetMs).coerceAtLeast(0L)
                        val e = (w.endMs + offsetMs).coerceAtLeast(s + 30L)
                        w.copy(startMs = s, endMs = e)
                    }
                )
            }
        } else {
            parsedLines
        }
        val adjustedMarkers = emptyLineEndMarkers
            .map { (it + offsetMs).coerceAtLeast(0L) }
            .sorted()

        val sorted = offsetAdjustedLines.sortedBy { it.timeMs }.mapIndexed { idx, line ->
            val nextStart = offsetAdjustedLines.asSequence()
                .map { it.timeMs }
                .filter { it > line.timeMs }
                .minOrNull()

            val markerEnd = adjustedMarkers.firstOrNull { m ->
                m >= line.timeMs + 2_000L && (nextStart == null || m <= nextStart)
            }
            val wordsEnd = line.words?.maxOfOrNull { it.endMs }
            val resolvedEnd = when {
                markerEnd != null && wordsEnd != null -> maxOf(markerEnd, wordsEnd)
                markerEnd != null -> markerEnd
                else -> line.endMs ?: line.endTimeMs ?: wordsEnd
            }
            if (resolvedEnd != null && resolvedEnd > line.timeMs) {
                line.copy(endTimeMs = resolvedEnd, endMs = resolvedEnd)
            } else {
                line
            }
        }

        val script = LyricsScriptDetector.detectTextScript(sorted.joinToString(" ") { it.text })
        return LyricsCandidate(
            lines = sorted,
            isSynced = true,
            hasWordTiming = anyWordTiming,
            scriptType = script,
            sourceName = sourceName,
            candidateDurationSec = candidateDurationSec,
            nonMonotonicLineCount = nonMonotonicLines,
            nonMonotonicWordCount = nonMonotonicWords
        )
    }

    fun parseNetEaseYrc(rawYrc: String, sourceName: String, candidateDurationSec: Int? = null): LyricsCandidate? {
        if (rawYrc.isBlank()) return null
        val resultLines = mutableListOf<TimedLyric>()
        var nonMonotonicLines = 0
        var nonMonotonicWords = 0
        var prevLineStartMs = -1L

        for (rawLine in rawYrc.lines()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("{")) continue
            val headerMatch = yrcLineHeaderRegex.find(trimmed) ?: continue
            val lineStartMs = headerMatch.groupValues[1].toLongOrNull() ?: continue
            val lineDurationMs = headerMatch.groupValues[2].toLongOrNull() ?: 0L
            val body = headerMatch.groupValues[3]

            if (prevLineStartMs >= 0L && lineStartMs < prevLineStartMs) {
                nonMonotonicLines++
            }
            prevLineStartMs = lineStartMs

            val tagMatches = yrcWordTimingTagRegex.findAll(body).toList()
            if (tagMatches.isEmpty()) continue

            val words = mutableListOf<TimedWord>()
            val sb = StringBuilder()
            var prevWordStartMs = -1L
            for (i in tagMatches.indices) {
                val tm = tagMatches[i]
                val rawWStart = tm.groupValues[1].toLongOrNull() ?: lineStartMs
                if (prevWordStartMs >= 0L && rawWStart < prevWordStartMs) {
                    nonMonotonicWords++
                }
                val wStart = if (prevWordStartMs >= 0L) maxOf(rawWStart, prevWordStartMs) else rawWStart
                prevWordStartMs = wStart
                val wDur = (tm.groupValues[2].toLongOrNull() ?: 200L).coerceAtLeast(40L)
                val tokenStart = tm.range.last + 1
                val tokenEnd = if (i + 1 < tagMatches.size) tagMatches[i + 1].range.first else body.length
                val token = body.substring(tokenStart, tokenEnd)
                if (token.isNotEmpty()) {
                    sb.append(token)
                    words.addAll(subdivideTokenIfNeeded(token, wStart, wStart + wDur))
                }
            }
            val fullText = sb.toString().trim()
            if (fullText.isNotEmpty()) {
                val wordsMaxEnd = words.maxOfOrNull { it.endMs } ?: 0L
                val lineEndMs = maxOf(
                    if (lineDurationMs > 0L) lineStartMs + lineDurationMs else 0L,
                    wordsMaxEnd
                ).takeIf { it > lineStartMs }
                resultLines.add(
                    TimedLyric(
                        timeMs = lineStartMs,
                        text = fullText,
                        words = words.takeIf { it.isNotEmpty() },
                        endTimeMs = lineEndMs,
                        endMs = lineEndMs
                    )
                )
            }
        }

        if (resultLines.isEmpty()) return null
        val sorted = resultLines.sortedBy { it.timeMs }
        val script = LyricsScriptDetector.detectTextScript(sorted.joinToString(" ") { it.text })
        return LyricsCandidate(
            lines = sorted,
            isSynced = true,
            hasWordTiming = sorted.any { !it.words.isNullOrEmpty() },
            scriptType = script,
            sourceName = sourceName,
            candidateDurationSec = candidateDurationSec,
            nonMonotonicLineCount = nonMonotonicLines,
            nonMonotonicWordCount = nonMonotonicWords
        )
    }

    fun parseTtml(rawTtml: String, sourceName: String, candidateDurationSec: Int? = null): LyricsCandidate? {
        if (!rawTtml.contains("<tt", ignoreCase = true) && !rawTtml.contains("<p", ignoreCase = true)) {
            return null
        }
        val lines = mutableListOf<TimedLyric>()
        var anyWords = false
        var nonMonotonicLines = 0
        var nonMonotonicWords = 0
        var prevLineBeginMs = -1L

        val pMatches = ttmlParagraphRegex.findAll(rawTtml)
        for (pm in pMatches) {
            val pAttrs = pm.groupValues[1]
            val pInner = pm.groupValues[2]
            val pBeginMs = attrBeginRegex.find(pAttrs)?.groupValues?.get(1)?.let(::parseTtmlTimeMs) ?: continue
            val pEndMs = attrEndRegex.find(pAttrs)?.groupValues?.get(1)?.let(::parseTtmlTimeMs)

            if (prevLineBeginMs >= 0L && pBeginMs < prevLineBeginMs) {
                nonMonotonicLines++
            }
            prevLineBeginMs = pBeginMs

            val spanMatches = ttmlSpanRegex.findAll(pInner).toList()
            val words = mutableListOf<TimedWord>()
            val lineTextBuilder = StringBuilder()
            var prevWordBeginMs = -1L

            if (spanMatches.isNotEmpty()) {
                for (sm in spanMatches) {
                    val sAttrs = sm.groupValues[1]
                    val sText = decodeXmlEntities(htmlTagStripRegex.replace(sm.groupValues[2], ""))
                    if (sText.isEmpty()) continue
                    val rawWBegin = attrBeginRegex.find(sAttrs)?.groupValues?.get(1)?.let(::parseTtmlTimeMs) ?: pBeginMs
                    if (prevWordBeginMs >= 0L && rawWBegin < prevWordBeginMs) {
                        nonMonotonicWords++
                    }
                    val wBegin = if (prevWordBeginMs >= 0L) maxOf(rawWBegin, prevWordBeginMs) else rawWBegin
                    prevWordBeginMs = wBegin
                    val wEnd = attrEndRegex.find(sAttrs)?.groupValues?.get(1)?.let(::parseTtmlTimeMs)
                        ?: (wBegin + 350L)
                    if (lineTextBuilder.isNotEmpty() && !sText.startsWith(" ") && !LyricsScriptDetector.isCjkCharacter(sText.first())) {
                        lineTextBuilder.append(' ')
                        words.addAll(subdivideTokenIfNeeded(" $sText", wBegin, wEnd.coerceAtLeast(wBegin + 50L)))
                    } else {
                        lineTextBuilder.append(sText)
                        words.addAll(subdivideTokenIfNeeded(sText, wBegin, wEnd.coerceAtLeast(wBegin + 50L)))
                    }
                }
            }

            val finalLineText = if (lineTextBuilder.isNotEmpty()) {
                lineTextBuilder.toString().trim()
            } else {
                decodeXmlEntities(htmlTagStripRegex.replace(pInner, "")).trim()
            }

            if (finalLineText.isNotEmpty()) {
                if (words.isNotEmpty()) anyWords = true
                val wordsMaxEnd = words.maxOfOrNull { it.endMs } ?: 0L
                val resolvedEnd = maxOf(pEndMs ?: 0L, wordsMaxEnd).takeIf { it > pBeginMs }
                lines.add(
                    TimedLyric(
                        timeMs = pBeginMs,
                        text = finalLineText,
                        words = words.takeIf { it.isNotEmpty() },
                        endTimeMs = resolvedEnd,
                        endMs = resolvedEnd
                    )
                )
            }
        }

        if (lines.isEmpty()) return null
        val sorted = lines.sortedBy { it.timeMs }
        val script = LyricsScriptDetector.detectTextScript(sorted.joinToString(" ") { it.text })
        return LyricsCandidate(
            lines = sorted,
            isSynced = true,
            hasWordTiming = anyWords,
            scriptType = script,
            sourceName = sourceName,
            candidateDurationSec = candidateDurationSec,
            nonMonotonicLineCount = nonMonotonicLines,
            nonMonotonicWordCount = nonMonotonicWords
        )
    }

    private fun parseTtmlTimeMs(timeExpr: String): Long? {
        val s = timeExpr.trim()
        if (s.endsWith("ms", ignoreCase = true)) {
            return s.dropLast(2).toDoubleOrNull()?.toLong()
        }
        if (s.endsWith("s", ignoreCase = true)) {
            return ((s.dropLast(1).toDoubleOrNull() ?: return null) * 1000.0).toLong()
        }
        val parts = s.split(':')
        return when (parts.size) {
            3 -> {
                val h = parts[0].toLongOrNull() ?: 0L
                val m = parts[1].toLongOrNull() ?: 0L
                val sec = parts[2].toDoubleOrNull() ?: 0.0
                h * 3_600_000L + m * 60_000L + (sec * 1000.0).toLong()
            }
            2 -> {
                val m = parts[0].toLongOrNull() ?: 0L
                val sec = parts[1].toDoubleOrNull() ?: 0.0
                m * 60_000L + (sec * 1000.0).toLong()
            }
            else -> (s.toDoubleOrNull()?.times(1000.0))?.toLong()
        }
    }

    private fun decodeXmlEntities(input: String): String =
        input
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&amp;", "&")

    fun subdivideTokenIfNeeded(token: String, startMs: Long, endMs: Long): List<TimedWord> {
        if (token.isEmpty()) return emptyList()
        val hasCjk = token.any { LyricsScriptDetector.isCjkCharacter(it) }
        val units: List<String> = if (hasCjk && token.length > 1) {

            val list = mutableListOf<String>()
            var i = 0
            while (i < token.length) {
                val ch = token[i]
                if (i + 1 < token.length && token[i + 1] == ' ') {
                    list.add("$ch ")
                    i += 2
                } else {
                    list.add(ch.toString())
                    i++
                }
            }
            list
        } else {

            val words = nonWhitespaceTokenRegex.findAll(token).map { it.value }.toList()
            words.ifEmpty { listOf(token) }
        }

        if (units.size <= 1) {
            return listOf(TimedWord(startMs = startMs, endMs = endMs.coerceAtLeast(startMs + 40L), text = token))
        }

        val totalDuration = (endMs - startMs).coerceAtLeast(units.size * 40L)
        val totalWeight = units.sumOf { it.trim().length.coerceAtLeast(1) }.coerceAtLeast(1)
        var currentStart = startMs
        val result = mutableListOf<TimedWord>()

        for (idx in units.indices) {
            val u = units[idx]
            val weight = u.trim().length.coerceAtLeast(1)
            val slice = if (idx == units.lastIndex) {
                (startMs + totalDuration) - currentStart
            } else {
                (totalDuration * weight) / totalWeight
            }
            val nextEnd = (currentStart + slice.coerceAtLeast(30L)).coerceAtMost(startMs + totalDuration)
            result.add(TimedWord(startMs = currentStart, endMs = nextEnd, text = u))
            currentStart = nextEnd
        }
        return result
    }

    fun parseSmart(
        rawText: String,
        durationMs: Long,
        sourceName: String,
        candidateDurationSec: Int? = null
    ): LyricsCandidate? {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return null

        if (trimmed.contains("<tt", ignoreCase = true) || trimmed.contains("<span", ignoreCase = true)) {
            parseTtml(trimmed, sourceName, candidateDurationSec)?.let { return it }
        }
        if (yrcLineHeaderRegex.containsMatchIn(trimmed.lineSequence().firstOrNull { !it.startsWith("{") }.orEmpty())) {
            parseNetEaseYrc(trimmed, sourceName, candidateDurationSec)?.let { return it }
        }
        if (lineTimestampRegex.containsMatchIn(trimmed)) {
            parseLrc(trimmed, sourceName, candidateDurationSec)?.let { return it }
        }

        val plainLines = parsePlainTextLines(trimmed, durationMs)
        if (plainLines.isEmpty()) return null
        val script = LyricsScriptDetector.detectTextScript(plainLines.joinToString(" ") { it.text })
        return LyricsCandidate(
            lines = plainLines,
            isSynced = false,
            hasWordTiming = false,
            scriptType = script,
            sourceName = sourceName,
            candidateDurationSec = candidateDurationSec
        )
    }

    fun parsePlainTextLines(plainText: String, @Suppress("UNUSED_PARAMETER") durationMs: Long): List<TimedLyric> {
        val rawLines = plainText.lines()
            .map { it.trim() }
            .filter {
                it.isNotEmpty() &&
                    !it.startsWith("Paroles de la chanson", ignoreCase = true) &&
                    !it.startsWith("Lyrics of the song", ignoreCase = true)
            }
        if (rawLines.isEmpty()) return emptyList()
        return rawLines.map { line ->
            TimedLyric(timeMs = 0L, text = line, words = null)
        }
    }
}

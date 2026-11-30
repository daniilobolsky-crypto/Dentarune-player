package com.dentarune.player.lan

data class SequentialCacheEvictionPlan(
    val trackIdsToEvict: List<Long>,
    val hasRoomAfterEviction: Boolean,
    val freedBytes: Long
)

data class SequentialQuotaShrinkPlan(
    val trackIdsToEvict: List<Long>,
    val remainingBytes: Long
)

object SequentialQueueCacheManager {

    fun buildSequentialTargetOrder(
        queueTrackIds: List<Long>,
        currentIndex: Int
    ): List<Pair<Int, Long>> {
        if (queueTrackIds.isEmpty()) return emptyList()
        val start = currentIndex.coerceIn(0, queueTrackIds.lastIndex)
        val seen = HashSet<Long>()
        val result = ArrayList<Pair<Int, Long>>(queueTrackIds.size - start)
        for (idx in start..queueTrackIds.lastIndex) {
            val tid = queueTrackIds[idx]
            if (tid != 0L && seen.add(tid)) {
                result.add(idx to tid)
            }
        }
        return result
    }

    fun findNextMissingQueueItem(
        queueTrackIds: List<Long>,
        currentIndex: Int,
        cachedTrackIds: Set<Long>
    ): Pair<Int, Long>? {
        val ordered = buildSequentialTargetOrder(queueTrackIds, currentIndex)
        return ordered.firstOrNull { (_, tid) -> !cachedTrackIds.contains(tid) }
    }

    fun planCacheEvictionForTarget(
        queueTrackIds: List<Long>,
        currentIndex: Int,
        targetQueueIndex: Int,
        targetTrackId: Long,
        requiredBytes: Long,
        cachedTrackSizes: Map<Long, Long>,
        cacheLimitBytes: Long,
        usableDiskBytes: Long,
        minFreeSpaceBytes: Long,
        playHistoryOldestFirst: List<Long> = emptyList(),
        lastModifiedByTrackId: Map<Long, Long> = emptyMap()
    ): SequentialCacheEvictionPlan {
        val safeRequired = requiredBytes.coerceAtLeast(0L)
        val currentCacheBytes = cachedTrackSizes.values.sum().coerceAtLeast(0L)

        fun hasRoom(freed: Long): Boolean {
            val freeOk = (usableDiskBytes + freed - safeRequired) >= minFreeSpaceBytes
            val limitOk = cacheLimitBytes <= 0L || (currentCacheBytes - freed + safeRequired) <= cacheLimitBytes
            return freeOk && limitOk
        }

        if (hasRoom(0L)) {
            return SequentialCacheEvictionPlan(
                trackIdsToEvict = emptyList(),
                hasRoomAfterEviction = true,
                freedBytes = 0L
            )
        }

        val safeCurrentIndex = if (queueTrackIds.isEmpty()) 0 else currentIndex.coerceIn(0, queueTrackIds.lastIndex)
        val activeTrackId = queueTrackIds.getOrNull(safeCurrentIndex)

        val earliestUpcomingIndex = HashMap<Long, Int>()
        for ((idx, tid) in buildSequentialTargetOrder(queueTrackIds, safeCurrentIndex)) {
            earliestUpcomingIndex[tid] = idx
        }

        val toEvict = ArrayList<Long>()
        var freed = 0L

        val extraneousIds = cachedTrackSizes.keys.filter { tid ->
            tid != activeTrackId &&
                tid != targetTrackId &&
                !earliestUpcomingIndex.containsKey(tid)
        }
        val historyOrder = LinkedHashMap<Long, Int>()
        playHistoryOldestFirst.forEachIndexed { idx, id ->
            historyOrder.putIfAbsent(id, idx)
        }
        val sortedExtraneous = extraneousIds.sortedWith(
            compareBy<Long>(
                { historyOrder[it] ?: Int.MAX_VALUE },
                { lastModifiedByTrackId[it] ?: 0L },
                { it }
            )
        )
        for (tid in sortedExtraneous) {
            if (hasRoom(freed)) break
            val size = cachedTrackSizes[tid] ?: 0L
            toEvict.add(tid)
            freed += size
        }

        if (hasRoom(freed)) {
            return SequentialCacheEvictionPlan(
                trackIdsToEvict = toEvict,
                hasRoomAfterEviction = true,
                freedBytes = freed
            )
        }

        val fartherUpcomingCandidates = cachedTrackSizes.keys
            .filter { tid ->
                tid != activeTrackId &&
                    tid != targetTrackId &&
                    (earliestUpcomingIndex[tid] ?: Int.MIN_VALUE) > targetQueueIndex
            }
            .sortedByDescending { earliestUpcomingIndex[it] ?: Int.MIN_VALUE }

        if (fartherUpcomingCandidates.isEmpty()) {

            return SequentialCacheEvictionPlan(
                trackIdsToEvict = toEvict,
                hasRoomAfterEviction = false,
                freedBytes = freed
            )
        }

        val maxPotentialFreed = freed + fartherUpcomingCandidates.sumOf { cachedTrackSizes[it] ?: 0L }
        if (!hasRoom(maxPotentialFreed)) {

            return SequentialCacheEvictionPlan(
                trackIdsToEvict = toEvict,
                hasRoomAfterEviction = false,
                freedBytes = freed
            )
        }

        for (tid in fartherUpcomingCandidates) {
            if (hasRoom(freed)) break
            val size = cachedTrackSizes[tid] ?: 0L
            toEvict.add(tid)
            freed += size
        }

        return SequentialCacheEvictionPlan(
            trackIdsToEvict = toEvict,
            hasRoomAfterEviction = hasRoom(freed),
            freedBytes = freed
        )
    }

    fun planCacheEvictionForQuotaShrink(
        queueTrackIds: List<Long>,
        currentIndex: Int,
        cachedTrackSizes: Map<Long, Long>,
        cacheLimitBytes: Long,
        usableDiskBytes: Long,
        minFreeSpaceBytes: Long,
        playHistoryOldestFirst: List<Long> = emptyList(),
        lastModifiedByTrackId: Map<Long, Long> = emptyMap()
    ): SequentialQuotaShrinkPlan {
        val currentCacheBytes = cachedTrackSizes.values.sum().coerceAtLeast(0L)

        fun withinQuota(freed: Long): Boolean {
            val freeOk = (usableDiskBytes + freed) >= minFreeSpaceBytes
            val limitOk = cacheLimitBytes <= 0L || (currentCacheBytes - freed) <= cacheLimitBytes
            return freeOk && limitOk
        }

        if (withinQuota(0L)) {
            return SequentialQuotaShrinkPlan(
                trackIdsToEvict = emptyList(),
                remainingBytes = currentCacheBytes
            )
        }

        val safeCurrentIndex = if (queueTrackIds.isEmpty()) 0 else currentIndex.coerceIn(0, queueTrackIds.lastIndex)
        val activeTrackId = queueTrackIds.getOrNull(safeCurrentIndex)

        val earliestUpcomingIndex = HashMap<Long, Int>()
        for ((idx, tid) in buildSequentialTargetOrder(queueTrackIds, safeCurrentIndex)) {
            earliestUpcomingIndex[tid] = idx
        }

        val toEvict = ArrayList<Long>()
        var freed = 0L

        val historyOrder = LinkedHashMap<Long, Int>()
        playHistoryOldestFirst.forEachIndexed { idx, id ->
            historyOrder.putIfAbsent(id, idx)
        }
        val extraneous = cachedTrackSizes.keys
            .filter { tid -> tid != activeTrackId && !earliestUpcomingIndex.containsKey(tid) }
            .sortedWith(
                compareBy<Long>(
                    { historyOrder[it] ?: Int.MAX_VALUE },
                    { lastModifiedByTrackId[it] ?: 0L },
                    { it }
                )
            )
        for (tid in extraneous) {
            if (withinQuota(freed)) break
            toEvict.add(tid)
            freed += (cachedTrackSizes[tid] ?: 0L)
        }

        if (!withinQuota(freed)) {
            val upcomingFarthestFirst = cachedTrackSizes.keys
                .filter { tid -> tid != activeTrackId && earliestUpcomingIndex.containsKey(tid) }
                .sortedByDescending { earliestUpcomingIndex[it] ?: 0 }
            for (tid in upcomingFarthestFirst) {
                if (withinQuota(freed)) break
                toEvict.add(tid)
                freed += (cachedTrackSizes[tid] ?: 0L)
            }
        }

        return SequentialQuotaShrinkPlan(
            trackIdsToEvict = toEvict,
            remainingBytes = (currentCacheBytes - freed).coerceAtLeast(0L)
        )
    }

    const val LOCAL_CONTINUE_REMAINING_THRESHOLD = 1
    const val LAN_HOST_CONTINUE_REMAINING_THRESHOLD = 3

    fun continueQueuePreloadThreshold(isLanHosting: Boolean): Int {
        return if (isLanHosting) LAN_HOST_CONTINUE_REMAINING_THRESHOLD else LOCAL_CONTINUE_REMAINING_THRESHOLD
    }

    fun shouldExtendContinueQueue(
        isLanJoined: Boolean,
        isLanHosting: Boolean,
        isRepeatContinue: Boolean,
        queueSize: Int,
        currentIndex: Int,
        isStateEnded: Boolean,
        forceRebuildAfterTrim: Boolean = false
    ): Boolean {
        if (!isRepeatContinue) return false
        if (isLanJoined) return false
        if (isStateEnded || forceRebuildAfterTrim) return true
        if (queueSize <= 0) return false
        val safeIdx = currentIndex.coerceAtLeast(0)
        val remainingTracks = (queueSize - 1 - safeIdx).coerceAtLeast(0)
        return remainingTracks <= continueQueuePreloadThreshold(isLanHosting)
    }
}

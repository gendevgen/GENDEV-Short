package com.example.engine

/**
 * Tracks watched Short IDs in rolling batches (default: 10 videos per batch).
 * When the user reaches the last video of the current batch (e.g., video 10),
 * it signals [BatchUpdate.rolloverTriggered] so the next batch starts preparing immediately.
 */
class PreloadBatchTracker(initialBatchSize: Int = 10) {

    data class BatchUpdate(
        val batchNumber: Int,
        val batchSize: Int,
        val positionInBatch: Int,
        val totalWatched: Int,
        val rolloverTriggered: Boolean,
        val isNewVideo: Boolean,
    )

    private var batchSize: Int = initialBatchSize.coerceIn(3, 15)
    private var batchNumber: Int = 1
    private var positionInBatch: Int = 0
    private var totalWatched: Int = 0
    private val seenVideoIds = LinkedHashSet<String>()

    fun updateBatchSize(newSize: Int) {
        val normalized = newSize.coerceIn(3, 15)
        if (normalized == batchSize) return
        batchSize = normalized
        if (positionInBatch >= batchSize) {
            positionInBatch = 0
        }
    }

    fun onVideoVisited(videoId: String): BatchUpdate {
        if (videoId.isBlank() || seenVideoIds.contains(videoId)) {
            return BatchUpdate(
                batchNumber = batchNumber,
                batchSize = batchSize,
                positionInBatch = positionInBatch,
                totalWatched = totalWatched,
                rolloverTriggered = false,
                isNewVideo = false,
            )
        }

        // Keep seen set bounded so memory stays tiny
        if (seenVideoIds.size >= 200) {
            val first = seenVideoIds.firstOrNull()
            if (first != null) seenVideoIds.remove(first)
        }
        seenVideoIds.add(videoId)

        totalWatched += 1
        positionInBatch += 1

        var rollover = false
        if (positionInBatch >= batchSize) {
            // Reached the final video in this batch (e.g., video 10) -> prepare next batch immediately
            batchNumber += 1
            positionInBatch = 0
            rollover = true
        }

        return BatchUpdate(
            batchNumber = batchNumber,
            batchSize = batchSize,
            positionInBatch = positionInBatch,
            totalWatched = totalWatched,
            rolloverTriggered = rollover,
            isNewVideo = true,
        )
    }

    fun triggerManualNextBatch(): BatchUpdate {
        batchNumber += 1
        positionInBatch = 0
        return BatchUpdate(
            batchNumber = batchNumber,
            batchSize = batchSize,
            positionInBatch = positionInBatch,
            totalWatched = totalWatched,
            rolloverTriggered = true,
            isNewVideo = false,
        )
    }

    fun snapshot(): BatchUpdate = BatchUpdate(
        batchNumber = batchNumber,
        batchSize = batchSize,
        positionInBatch = positionInBatch,
        totalWatched = totalWatched,
        rolloverTriggered = false,
        isNewVideo = false,
    )
}

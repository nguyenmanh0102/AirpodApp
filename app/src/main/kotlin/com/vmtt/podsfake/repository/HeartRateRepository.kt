package com.vmtt.podsfake.repository

import com.vmtt.podsfake.database.heartrate.HeartRateDao
import com.vmtt.podsfake.core.data.heartrate.HeartRateSample
import com.vmtt.podsfake.database.heartrate.HeartRateSampleEntity
import kotlin.math.roundToInt
import kotlin.time.Instant

/** Một phiên đo thật gom từ các mẫu nhịp tim đã lưu. */
data class HeartRateHistorySession(
    val startMs: Long,
    val endMs: Long,
    val averageBpm: Int,
    val minBpm: Int,
    val maxBpm: Int,
    val sampleCount: Int,
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

class HeartRateRepository(
    private val dao: HeartRateDao,
) {
    suspend fun insert(sample: HeartRateSample) {
        dao.insert(sample.toEntity())
    }

    suspend fun get(
        start: Instant,
        end: Instant,
    ): List<HeartRateSample> = dao.get(start, end).map { it.toSample() }

    /**
     * Lịch sử phiên đo mới nhất trước. Mẫu thật được dịch vụ nền lưu
     * liên tục khi đo; khoảng trống trên 2 phút tách thành phiên mới.
     */
    suspend fun history(limit: Int = 50): List<HeartRateHistorySession> {
        val samples = dao.getRecent(5_000)
            .map { it.toSample() }
            .filter { it.bpm > 0 }
            .sortedBy { it.timestamp.toEpochMilliseconds() }
        if (samples.isEmpty()) return emptyList()

        val sessions = mutableListOf<MutableList<HeartRateSample>>()
        var current = mutableListOf(samples.first())
        for (sample in samples.drop(1)) {
            val previous = current.last()
            val gapMs = sample.timestamp.toEpochMilliseconds() -
                previous.timestamp.toEpochMilliseconds()
            if (gapMs > SESSION_GAP_MS) {
                sessions += current
                current = mutableListOf()
            }
            current += sample
        }
        sessions += current

        return sessions.asReversed().take(limit).map { session ->
            HeartRateHistorySession(
                startMs = session.first().timestamp.toEpochMilliseconds(),
                endMs = session.last().timestamp.toEpochMilliseconds(),
                averageBpm = session.map { it.bpm }.average().roundToInt(),
                minBpm = session.minOf { it.bpm },
                maxBpm = session.maxOf { it.bpm },
                sampleCount = session.size,
            )
        }
    }

    suspend fun clearHistory() {
        dao.deleteAll()
    }

    private fun HeartRateSample.toEntity() = HeartRateSampleEntity(
        timestamp = timestamp,
        bpm = bpm
    )

    private fun HeartRateSampleEntity.toSample() = HeartRateSample(
        bpm = bpm,
        timestamp = timestamp
    )

    private companion object {
        const val SESSION_GAP_MS = 120_000L
    }
}

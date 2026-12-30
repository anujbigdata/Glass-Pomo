package com.glasspomo.core.domain.usecase

import com.glasspomo.core.domain.datasource.SessionLocalDataSource
import com.glasspomo.core.domain.model.StatsPeriod
import com.glasspomo.core.domain.model.StatsSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Observes the stats snapshot for a period + anchor. Emits again whenever the selected
 * range changes or the underlying sessions table changes.
 */
class ObserveStatsUseCase(
    private val sessionDataSource: SessionLocalDataSource,
    private val zone: ZoneId? = null,
    private val clock: Clock? = null,
) {
    private fun currentZone(): ZoneId = zone ?: ZoneId.systemDefault()
    private fun currentClock(activeZone: ZoneId): Clock = clock ?: Clock.system(activeZone)

    operator fun invoke(period: StatsPeriod, anchor: LocalDate): Flow<StatsSnapshot> {
        val activeZone = currentZone()
        val bounds = StatsCalculator.rangeBounds(period, anchor, activeZone)
        val source = if (bounds == null) {
            sessionDataSource.observeAllSessions()
        } else {
            sessionDataSource.observeSessionsInRange(bounds.first, bounds.second)
        }
        return source.map { sessions ->
            val z = currentZone()
            StatsCalculator.compute(
                period = period,
                anchor = anchor,
                sessions = sessions,
                zone = z,
                now = ZonedDateTime.now(currentClock(z)),
            )
        }
    }

    fun today(): LocalDate {
        val z = currentZone()
        return LocalDate.now(currentClock(z).withZone(z))
    }
}

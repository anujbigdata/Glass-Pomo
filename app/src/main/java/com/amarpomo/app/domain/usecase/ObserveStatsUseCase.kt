package com.amarpomo.app.domain.usecase

import com.amarpomo.app.domain.model.StatsPeriod
import com.amarpomo.app.domain.model.StatsSnapshot
import com.amarpomo.app.domain.repository.SessionRepository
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
    private val sessionRepository: SessionRepository,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val clock: Clock = Clock.system(zone),
) {
    operator fun invoke(period: StatsPeriod, anchor: LocalDate): Flow<StatsSnapshot> {
        val bounds = StatsCalculator.rangeBounds(period, anchor, zone)
        val source = if (bounds == null) {
            sessionRepository.observeAllSessions()
        } else {
            sessionRepository.observeSessionsInRange(bounds.first, bounds.second)
        }
        return source.map { sessions ->
            StatsCalculator.compute(
                period = period,
                anchor = anchor,
                sessions = sessions,
                zone = zone,
                now = ZonedDateTime.now(clock),
            )
        }
    }

    fun today(): LocalDate = LocalDate.now(clock.withZone(zone))
}

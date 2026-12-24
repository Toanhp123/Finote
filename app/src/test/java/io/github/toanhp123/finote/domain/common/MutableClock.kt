package io.github.toanhp123.finote.domain.common

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * A clock a test moves by assigning [now], or to another place by assigning [currentZone].
 * [withZone] copies the clock at the current instant.
 */
class MutableClock(
    var now: Instant,
    var currentZone: ZoneId = ZoneOffset.UTC,
) : Clock() {
    override fun getZone(): ZoneId = currentZone

    override fun withZone(zone: ZoneId): Clock = MutableClock(now, zone)

    override fun instant(): Instant = now
}

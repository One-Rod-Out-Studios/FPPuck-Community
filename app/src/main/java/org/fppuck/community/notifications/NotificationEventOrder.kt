package org.fppuck.community.notifications

import java.time.Instant
import java.time.format.DateTimeParseException

/** Source observation order, independent of FCM delivery order. Legacy pushes have no timestamp. */
internal object NotificationEventOrder {
    fun sourceTime(raw: String?, now: Long): Long? {
        if (raw.isNullOrBlank()) return null
        val time = try {
            Instant.parse(raw).toEpochMilli()
        } catch (_: DateTimeParseException) {
            throw IllegalArgumentException("Invalid notification source timestamp")
        } catch (_: ArithmeticException) {
            throw IllegalArgumentException("Invalid notification source timestamp")
        }
        require(time > 0 && time <= now + 5 * 60 * 1000L) { "Invalid notification source timestamp" }
        return time
    }

    fun shouldDisplay(sourceTime: Long?, lastDisplayed: Long?): Boolean =
        sourceTime == null || lastDisplayed == null || sourceTime > lastDisplayed
}

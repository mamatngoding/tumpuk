package com.tumpuk.core.domain

import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Date and size formatting shared by every UI target. Lives in `core` so it can be unit-tested
 * without Compose, and uses `kotlin.time` only (no java.util) to stay multiplatform.
 */
object Formatting {

  private val MONTHS = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
  )

  /** Local date+time for item rows, e.g. `12 Mar 2026 · 14:05`. */
  @OptIn(ExperimentalTime::class)
  fun timestamp(epochMillis: Long, utcOffsetMinutes: Int = 0): String {
    val instant = Instant.fromEpochMilliseconds(epochMillis)
    val totalMinutes = instant.epochSeconds / 60 + utcOffsetMinutes
    val days = floorDiv(totalMinutes, MINUTES_PER_DAY)
    val minuteOfDay = ((totalMinutes % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
    val (year, month, day) = civilFromDays(days)
    val hour = (minuteOfDay / 60).toInt()
    val minute = (minuteOfDay % 60).toInt()
    return "$day ${MONTHS[month - 1]} $year · ${pad2(hour)}:${pad2(minute)}"
  }

  /** Short relative label for dense rows: `just now`, `3 h ago`, `12 Mar`. */
  @OptIn(ExperimentalTime::class)
  fun relative(epochMillis: Long, nowMillis: Long, utcOffsetMinutes: Int = 0): String {
    val delta = nowMillis - epochMillis
    if (delta < 0) return timestamp(epochMillis, utcOffsetMinutes)
    val minutes = delta / 60_000
    return when {
      minutes < 1 -> "just now"
      minutes < 60 -> "$minutes min ago"
      minutes < 60 * 24 -> "${minutes / 60} h ago"
      minutes < 60 * 24 * 7 -> "${minutes / (60 * 24)} d ago"
      else -> timestamp(epochMillis, utcOffsetMinutes)
    }
  }

  fun bytes(size: Long): String = when {
    size < 0 -> "0 B"
    size < 1024 -> "$size B"
    size < 1024 * 1024 -> formatOneDecimal(size / 1024.0) + " KB"
    size < 1024L * 1024 * 1024 -> formatOneDecimal(size / (1024.0 * 1024)) + " MB"
    else -> formatOneDecimal(size / (1024.0 * 1024 * 1024)) + " GB"
  }

  /** Display host of a URL without scheme, for compact rows. */
  fun hostOf(url: String): String {
    val withoutScheme = url.substringAfter("://", url)
    val authority = withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#')
    return authority.removePrefix("www.")
  }

  private fun formatOneDecimal(value: Double): String {
    val scaled = (value * 10).toLong()
    return "${scaled / 10}.${scaled % 10}"
  }

  private fun pad2(value: Int): String = if (value < 10) "0$value" else value.toString()

  private fun floorDiv(a: Long, b: Long): Long {
    val q = a / b
    return if (a % b != 0L && (a xor b) < 0) q - 1 else q
  }

  /**
   * Howard Hinnant's civil_from_days: converts days since 1970-01-01 to a proleptic Gregorian date.
   * Avoids a date library dependency for a single formatting need.
   */
  private fun civilFromDays(z0: Long): Triple<Int, Int, Int> {
    var z = z0
    z += 719468
    val era = (if (z >= 0) z else z - 146096) / 146097
    val doe = z - era * 146097
    val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
    val y = yoe + era * 400
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = doy - (153 * mp + 2) / 5 + 1
    val m = if (mp < 10) mp + 3 else mp - 9
    val year = if (m <= 2) y + 1 else y
    return Triple(year.toInt(), m.toInt(), d.toInt())
  }

  private const val MINUTES_PER_DAY = 1440L
}

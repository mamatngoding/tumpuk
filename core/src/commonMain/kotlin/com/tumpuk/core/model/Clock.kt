package com.tumpuk.core.model

import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** Wall-clock source, injected so lifecycle and dedupe windows stay testable. */
fun interface TimeSource {
  fun nowMillis(): Long

  companion object {
    @OptIn(ExperimentalTime::class)
    val System: TimeSource = TimeSource { Clock.System.now().toEpochMilliseconds() }
  }
}

/** Mutable clock for tests. */
class FixedTimeSource(private var current: Long) : TimeSource {
  override fun nowMillis(): Long = current
  fun advanceBy(millis: Long) { current += millis }
  fun set(millis: Long) { current = millis }
}

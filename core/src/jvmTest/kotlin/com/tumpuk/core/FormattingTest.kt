package com.tumpuk.core

import com.tumpuk.core.domain.Formatting
import kotlin.test.Test
import kotlin.test.assertEquals

class FormattingTest {

  @Test
  fun `timestamp formats a known epoch in UTC`() {
    // 2026-03-12T14:05:00Z
    val millis = 1_773_324_300_000L
    assertEquals("12 Mar 2026 · 14:05", Formatting.timestamp(millis))
  }

  @Test
  fun `timestamp honours a positive offset`() {
    val millis = 1_773_324_300_000L
    assertEquals("12 Mar 2026 · 21:05", Formatting.timestamp(millis, utcOffsetMinutes = 7 * 60))
  }

  @Test
  fun `relative labels are stable at the boundaries`() {
    val now = 1_773_324_300_000L
    assertEquals("just now", Formatting.relative(now - 30_000, now))
    assertEquals("5 min ago", Formatting.relative(now - 5 * 60_000, now))
    assertEquals("3 h ago", Formatting.relative(now - 3 * 3_600_000, now))
    assertEquals("2 d ago", Formatting.relative(now - 2 * 86_400_000, now))
  }

  @Test
  fun `relative falls back to a timestamp for old items`() {
    val now = 1_773_324_300_000L
    assertEquals(
      Formatting.timestamp(now - 30L * 86_400_000),
      Formatting.relative(now - 30L * 86_400_000, now),
    )
  }

  @Test
  fun `bytes scales through the units`() {
    assertEquals("512 B", Formatting.bytes(512))
    assertEquals("1.0 KB", Formatting.bytes(1024))
    assertEquals("1.5 MB", Formatting.bytes(1024L * 1024 + 512 * 1024))
    assertEquals("2.0 GB", Formatting.bytes(2L * 1024 * 1024 * 1024))
    assertEquals("0 B", Formatting.bytes(-5))
  }

  @Test
  fun `hostOf strips scheme, path and www`() {
    assertEquals("example.com", Formatting.hostOf("https://www.example.com/a/b?c=1"))
    assertEquals("kotlinlang.org", Formatting.hostOf("https://kotlinlang.org"))
    assertEquals("localhost:8080", Formatting.hostOf("http://localhost:8080/x"))
  }
}

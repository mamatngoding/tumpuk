package com.tumpuk.core.model

/**
 * Small, dependency-free URL normalization used at capture time (CAP-003).
 *
 * Rules are deliberately conservative — the stored URL must stay openable, so we never rewrite
 * the path or query. We only:
 *  * trim surrounding whitespace,
 *  * prepend `https://` when a bare host is captured (`example.com/post`),
 *  * lowercase scheme and host while keeping path/query case intact,
 *  * drop a trailing `.` from the host and a single trailing `/` for a bare origin.
 */
object UrlNormalizer {

  private val hasScheme = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://")
  private val bareHost = Regex("^([a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}([/?#].*)?$")

  /** Returns a normalized absolute URL, or null when [raw] is not a plausible link. */
  fun normalizeOrNull(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null

    val withScheme = when {
      hasScheme.containsMatchIn(trimmed) -> trimmed
      trimmed.startsWith("//") -> "https:$trimmed"
      bareHost.matches(trimmed) -> "https://$trimmed"
      else -> return null
    }

    val schemeEnd = withScheme.indexOf("://")
    if (schemeEnd <= 0) return null
    val scheme = withScheme.substring(0, schemeEnd).lowercase()
    if (scheme !in SUPPORTED_SCHEMES) return null

    val rest = withScheme.substring(schemeEnd + 3)
    if (rest.isEmpty()) return null
    val authorityEnd = rest.indexOfFirst { it == '/' || it == '?' || it == '#' }
      .let { if (it == -1) rest.length else it }
    val authority = rest.substring(0, authorityEnd).lowercase().trimEnd('.')
    if (authority.isEmpty()) return null

    val tail = rest.substring(authorityEnd)
    val normalizedTail = if (tail == "/") "" else tail
    return "$scheme://$authority$normalizedTail"
  }

  fun isLikelyUrl(raw: String): Boolean = normalizeOrNull(raw) != null

  private val SUPPORTED_SCHEMES = setOf("http", "https", "mailto", "tel")
}

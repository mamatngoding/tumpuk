package com.tumpuk.core.domain

/**
 * Builds the text used for search and duplicate detection. Folding is intentionally simple: it
 * covers case, common Latin diacritics, and collapsing of whitespace, which keeps behaviour
 * identical on every platform (no ICU dependency).
 */
object SearchText {

  /**
   * Lowercases, strips common Latin diacritics, and collapses runs of whitespace to a single space
   * so `"  Hello   World "` and `"hello world"` produce the same search key.
   */
  fun fold(input: String): String {
    val lowered = input.lowercase()
    val builder = StringBuilder(lowered.length)
    var lastWasSpace = false
    for (ch in lowered) {
      val mapped = normalizeChar(ch)
      if (mapped.isWhitespace()) {
        if (!lastWasSpace && builder.isNotEmpty()) builder.append(' ')
        lastWasSpace = true
      } else {
        builder.append(mapped)
        lastWasSpace = false
      }
    }
    return builder.toString().trim()
  }

  private fun normalizeChar(ch: Char): Char = when (ch) {
    in '\u00C0'..'\u00C5', '\u00E0', '\u00E1', '\u00E2', '\u00E3', '\u00E4', '\u00E5' -> 'a'
    '\u00E7' -> 'c'
    '\u00E8', '\u00E9', '\u00EA', '\u00EB' -> 'e'
    '\u00EC', '\u00ED', '\u00EE', '\u00EF' -> 'i'
    '\u00F1' -> 'n'
    '\u00F2', '\u00F3', '\u00F4', '\u00F5', '\u00F6' -> 'o'
    '\u00F9', '\u00FA', '\u00FB', '\u00FC' -> 'u'
    '\u00FD', '\u00FF' -> 'y'
    else -> ch
  }

  /** Comma-separated FTS5 MATCH expression; each token is quoted so punctuation is safe. */
  fun toFtsQuery(raw: String): String? {
    val tokens = fold(raw)
      .split(Regex("[^\\p{L}\\p{N}]+"))
      .filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return null
    return tokens.joinToString(" AND ") { "\"" + it.replace("\"", "\"\"") + "\"*" }
  }

  val WHITESPACE = Regex("\\s+")

  fun collapse(input: String): String = input.replace(WHITESPACE, " ").trim()
}

package com.tumpuk.core.domain

/**
 * Compares Tumpuk versions without a SemVer library.
 *
 * The app only ever produces `X.Y.Z` and `X.Y.Z-suffix` (see the release workflow), so this covers
 * exactly that and refuses to guess: anything unparsable compares as "not newer" rather than
 * pretending an update exists.
 */
object Version {

  /** A parsed `major.minor.patch[-pre]`. */
  data class Parsed(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: String?,
  ) : Comparable<Parsed> {
    /** SemVer rule: a pre-release sorts before its final release (0.2.0-rc1 < 0.2.0). */
    override fun compareTo(other: Parsed): Int {
      val numeric = compareValuesBy(this, other, Parsed::major, Parsed::minor, Parsed::patch)
      if (numeric != 0) return numeric
      return when {
        preRelease == null && other.preRelease == null -> 0
        preRelease == null -> 1
        other.preRelease == null -> -1
        else -> comparePreRelease(preRelease, other.preRelease)
      }
    }

    private fun comparePreRelease(a: String, b: String): Int {
      val aParts = a.split('.')
      val bParts = b.split('.')
      for (index in 0 until maxOf(aParts.size, bParts.size)) {
        val left = aParts.getOrNull(index) ?: return -1
        val right = bParts.getOrNull(index) ?: return 1
        // "rc10" must beat "rc9": split each identifier into its letter prefix and number.
        val leftMatch = ALPHA_NUMERIC.matchEntire(left)
        val rightMatch = ALPHA_NUMERIC.matchEntire(right)
        val result = when {
          leftMatch != null && rightMatch != null -> {
            val prefix = leftMatch.groupValues[1].compareTo(rightMatch.groupValues[1])
            if (prefix != 0) {
              prefix
            } else {
              leftMatch.groupValues[2].toInt().compareTo(rightMatch.groupValues[2].toInt())
            }
          }
          else -> left.compareTo(right)
        }
        if (result != 0) return result
      }
      return 0
    }
  }

  /**
   * Parses `v0.2.0`, `0.2.0-rc1`, `0.2.0-debug`. A `-debug` suffix is a local build marker, not a
   * pre-release, so it is dropped. Returns null when the string is not a version at all.
   */
  private val ALPHA_NUMERIC = Regex("""([A-Za-z]*)(\d*)""")

  fun parse(raw: String): Parsed? {
    val cleaned = raw.trim().removePrefix("v").removePrefix("V")
    val core = cleaned.substringBefore('-')
    val suffix = cleaned.substringAfter('-', "").ifBlank { null }
    val parts = core.split('.')
    if (parts.size < 2 || parts.size > 3) return null
    val major = parts[0].toIntOrNull() ?: return null
    val minor = parts[1].toIntOrNull() ?: return null
    val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
    val preRelease = suffix?.takeIf { it != "debug" }
    return Parsed(major, minor, patch, preRelease)
  }

  /** True only when [candidate] is a real, strictly newer version than [current]. */
  fun isNewer(candidate: String, current: String): Boolean {
    val candidateParsed = parse(candidate) ?: return false
    val currentParsed = parse(current) ?: return false
    return candidateParsed > currentParsed
  }
}

/** What the release checker found. */
data class UpdateInfo(
  val version: String,
  val releaseUrl: String,
  val downloadUrl: String?,
  val notes: String?,
  val isPreRelease: Boolean,
)

sealed interface UpdateCheck {
  data class Available(val info: UpdateInfo) : UpdateCheck
  data object UpToDate : UpdateCheck
  data class Failed(val message: String) : UpdateCheck
}

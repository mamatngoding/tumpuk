package com.tumpuk.core.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Turns a GitHub releases JSON payload into an [UpdateCheck].
 *
 * Uses the **list** endpoint (`/releases`), not `/releases/latest`: GitHub's "latest" ignores
 * pre-releases entirely, so a repository whose only published build is an RC returns 404 and the
 * check would look like a network failure. The list contains drafts and pre-releases, so both are
 * filtered here.
 *
 * Kept pure so it can be unit-tested without a network: the platform layer only fetches the URL and
 * passes the body. Anything unexpected becomes [UpdateCheck.Failed] — the update banner must never
 * crash the app or claim an update that does not exist.
 */
object UpdateCheckParser {

  private val json = Json { ignoreUnknownKeys = true; isLenient = false }

  /** How a release is picked: stable installs must not be nagged about an RC. */
  enum class Channel { STABLE, PRE_RELEASE }

  fun parse(
    body: String,
    currentVersion: String,
    channel: Channel = Channel.STABLE,
  ): UpdateCheck {
    val root = runCatching { json.parseToJsonElement(body) }.getOrNull()
      ?: return UpdateCheck.Failed("Could not read the update information")

    // Accept both the list endpoint and a single release object, so the platform layer can use
    // whichever it fetched without a second parser.
    val releases: List<JsonObject> = when (root) {
      is JsonArray -> runCatching { root.jsonArray }.getOrNull()
        ?.mapNotNull { runCatching { it.jsonObject }.getOrNull() }
      is JsonObject -> listOf(root)
      else -> null
    } ?: return UpdateCheck.Failed("Could not read the update information")
    if (releases.isEmpty()) return UpdateCheck.UpToDate

    val candidates = releases.mapNotNull { release ->
      val tag = release.stringOrNull("tag_name") ?: return@mapNotNull null
      val draft = release.booleanOrNull("draft") ?: false
      val preRelease = release.booleanOrNull("prerelease") ?: false
      if (draft) return@mapNotNull null
      if (preRelease && channel == Channel.STABLE) return@mapNotNull null
      val version = Version.parse(tag.removePrefix("v")) ?: return@mapNotNull null
      Triple(version, release, tag.removePrefix("v"))
    }
    if (candidates.isEmpty()) return UpdateCheck.UpToDate

    val (_, newest, newestVersion) = candidates.maxBy { it.first }
    if (!Version.isNewer(newestVersion, currentVersion)) return UpdateCheck.UpToDate

    val assets = newest["assets"]?.let { element -> runCatching { element.jsonArray }.getOrNull() }
      .orEmpty()
    val apkUrl = assets
      .mapNotNull { asset -> runCatching { asset.jsonObject }.getOrNull() }
      .firstOrNull { asset -> asset.stringOrNull("name")?.endsWith(".apk") == true }
      ?.stringOrNull("browser_download_url")

    return UpdateCheck.Available(
      UpdateInfo(
        version = newestVersion,
        releaseUrl = newest.stringOrNull("html_url") ?: "",
        downloadUrl = apkUrl,
        notes = newest.stringOrNull("body")?.take(MAX_NOTES),
        isPreRelease = newest.booleanOrNull("prerelease") ?: false,
      ),
    )
  }

  private fun JsonObject.stringOrNull(key: String): String? =
    runCatching { this[key]?.jsonPrimitive?.content }.getOrNull()?.takeIf { it.isNotBlank() }

  private fun JsonObject.booleanOrNull(key: String): Boolean? =
    runCatching { this[key]?.jsonPrimitive?.content?.toBooleanStrictOrNull() }.getOrNull()

  private const val MAX_NOTES = 2_000
}

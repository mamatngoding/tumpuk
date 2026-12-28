package com.tumpuk.core

import com.tumpuk.core.domain.UpdateCheck
import com.tumpuk.core.domain.UpdateCheckParser
import java.net.HttpURLConnection
import java.net.URL
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Live check against the public release feed. Disabled by default (`-Dtumpuk.live=true` to run) so
 * CI never depends on GitHub being reachable or on the repository having a particular release.
 *
 * It exists because the parser and the HTTP call are only useful together: the first version used
 * `/releases/latest`, which answers 404 while the newest release is a pre-release. That bug could not
 * be caught by a fixture test alone.
 */
class LiveReleaseFeedTest {

  private val url = "https://api.github.com/repos/mamatngoding/tumpuk/releases?per_page=10"

  @Test
  fun `the real feed parses into a usable answer`() {
    if (System.getProperty("tumpuk.live") != "true") return

    val body = fetch(url)
    assertTrue(body.isNotBlank(), "the feed should return JSON")
    val check = UpdateCheckParser.parse(
      body,
      currentVersion = "0.0.1",
      channel = UpdateCheckParser.Channel.PRE_RELEASE,
    )
    val available = check as UpdateCheck.Available
    assertTrue(available.info.version.isNotBlank())
    assertTrue(available.info.releaseUrl.startsWith("https://github.com/mamatngoding/tumpuk/releases/"))
    assertTrue(
      available.info.downloadUrl?.endsWith(".apk") == true,
      "a release should expose an APK asset, got ${available.info.downloadUrl}",
    )
  }

  private fun fetch(target: String): String {
    val connection = URL(target).openConnection() as HttpURLConnection
    return try {
      connection.connectTimeout = 10_000
      connection.readTimeout = 10_000
      connection.setRequestProperty("Accept", "application/vnd.github+json")
      connection.setRequestProperty("User-Agent", "tumpuk-test")
      check(connection.responseCode in 200..299) { "HTTP ${connection.responseCode}" }
      connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
      connection.disconnect()
    }
  }
}

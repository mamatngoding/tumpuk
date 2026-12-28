package com.tumpuk.core

import com.tumpuk.core.domain.UpdateCheck
import com.tumpuk.core.domain.UpdateCheckParser
import com.tumpuk.core.domain.Version
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Version comparison rules and the GitHub release payload mapping used by the update check. */
class VersionTest {

  @Test
  fun `plain versions compare numerically, not lexically`() {
    assertTrue(Version.isNewer("0.10.0", "0.9.0"))
    assertTrue(Version.isNewer("1.0.0", "0.99.99"))
    assertFalse(Version.isNewer("0.9.0", "0.10.0"))
    assertFalse(Version.isNewer("1.0.0", "1.0.0"))
  }

  @Test
  fun `leading v and a missing patch are tolerated`() {
    assertEquals(Version.Parsed(0, 2, 0, null), Version.parse("v0.2"))
    assertTrue(Version.isNewer("v0.2.1", "0.2.0"))
  }

  @Test
  fun `a pre-release is older than its final release`() {
    assertFalse(Version.isNewer("0.2.0-rc1", "0.2.0"))
    assertTrue(Version.isNewer("0.2.0", "0.2.0-rc1"))
    assertTrue(Version.isNewer("0.2.0-rc2", "0.2.0-rc1"))
    assertTrue(Version.isNewer("0.2.0-rc10", "0.2.0-rc9"), "numeric suffixes compare as numbers")
  }

  @Test
  fun `a debug suffix is not a pre-release`() {
    assertEquals(Version.Parsed(0, 1, 0, null), Version.parse("0.1.0-debug"))
    assertFalse(Version.isNewer("0.1.0-debug", "0.1.0"))
  }

  @Test
  fun `garbage never reports an update`() {
    assertNull(Version.parse("latest"))
    assertNull(Version.parse(""))
    assertFalse(Version.isNewer("nightly", "0.1.0"))
    assertFalse(Version.isNewer("0.2.0", "not-a-version"))
  }

  @Test
  fun `github release payload maps to an update when newer`() {
    val payload = """
      {
        "tag_name": "v0.2.0",
        "html_url": "https://github.com/mamatngoding/tumpuk/releases/tag/v0.2.0",
        "prerelease": false,
        "body": "Notes here",
        "assets": [
          {"name": "Tumpuk-0.2.0.apk", "browser_download_url": "https://example.test/a.apk"}
        ]
      }
    """.trimIndent()

    val available = UpdateCheckParser.parse(payload, currentVersion = "0.1.0") as UpdateCheck.Available
    assertEquals("0.2.0", available.info.version)
    assertEquals("https://example.test/a.apk", available.info.downloadUrl)
    assertEquals("Notes here", available.info.notes)
    assertFalse(available.info.isPreRelease)
  }

  @Test
  fun `the same or older version is up to date`() {
    val same = """{"tag_name":"v0.1.0","html_url":"u","prerelease":false,"assets":[]}"""
    assertEquals(UpdateCheck.UpToDate, UpdateCheckParser.parse(same, "0.1.0"))
    val older = """{"tag_name":"v0.0.9","html_url":"u","prerelease":false,"assets":[]}"""
    assertEquals(UpdateCheck.UpToDate, UpdateCheckParser.parse(older, "0.1.0"))
  }

  @Test
  fun `a pre-release release is ignored on the stable channel`() {
    val payload = """[{"tag_name":"v9.9.9-rc1","html_url":"u","prerelease":true,"draft":false,"assets":[]}]"""
    assertEquals(UpdateCheck.UpToDate, UpdateCheckParser.parse(payload, "0.1.0"))
    assertTrue(
      UpdateCheckParser.parse(payload, "0.1.0", UpdateCheckParser.Channel.PRE_RELEASE)
        is UpdateCheck.Available,
    )
  }

  @Test
  fun `the list endpoint picks the newest eligible release, skipping drafts and older tags`() {
    val payload = """
      [
        {"tag_name":"v0.3.0","html_url":"u3","prerelease":false,"draft":true,"assets":[]},
        {"tag_name":"v0.2.0","html_url":"u2","prerelease":false,"draft":false,
         "assets":[{"name":"Tumpuk-0.2.0.apk","browser_download_url":"apk2"}]},
        {"tag_name":"v0.1.5","html_url":"u15","prerelease":false,"draft":false,"assets":[]}
      ]
    """.trimIndent()
    val available = UpdateCheckParser.parse(payload, "0.1.0") as UpdateCheck.Available
    assertEquals("0.2.0", available.info.version, "the draft 0.3.0 must not be offered")
    assertEquals("apk2", available.info.downloadUrl)
  }

  @Test
  fun `a repository whose only release is an rc still reports an update on the rc channel`() {
    val payload = """
      [{"tag_name":"v0.1.0-rc1","html_url":"u","prerelease":true,"draft":false,
        "assets":[{"name":"Tumpuk-0.1.0-rc1.apk","browser_download_url":"rc-apk"}]}]
    """.trimIndent()
    // A 0.0.9 install on the pre-release channel should see the RC (this is the real repo state:
    // /releases/latest returns 404 because the only release is a pre-release).
    val available = UpdateCheckParser.parse(
      payload, "0.0.9", UpdateCheckParser.Channel.PRE_RELEASE,
    ) as UpdateCheck.Available
    assertEquals("0.1.0-rc1", available.info.version)
    assertEquals("rc-apk", available.info.downloadUrl)
    assertTrue(available.info.isPreRelease)
  }

  @Test
  fun `a malformed payload fails instead of throwing`() {
    assertTrue(UpdateCheckParser.parse("<html>not json</html>", "0.1.0") is UpdateCheck.Failed)
    // A release without a tag cannot be compared, so it is treated as "nothing new" rather than
    // failing: an unexpected payload must never turn into a scary error banner.
    assertEquals(UpdateCheck.UpToDate, UpdateCheckParser.parse("""{"assets":[]}""", "0.1.0"))
    assertTrue(
      UpdateCheckParser.parse("""{"tag_name":"v9.9.9","html_url":"u","assets":[]}""", "0.1.0")
        is UpdateCheck.Available,
    )
  }

  @Test
  fun `an apk asset is picked even when it is not the first`() {
    val payload = """
      {"tag_name":"v1.0.0","html_url":"u","prerelease":false,
       "assets":[{"name":"notes.txt","browser_download_url":"t"},
                 {"name":"Tumpuk-1.0.0.apk","browser_download_url":"apk"}]}
    """.trimIndent()
    val available = UpdateCheckParser.parse(payload, "0.1.0") as UpdateCheck.Available
    assertEquals("apk", available.info.downloadUrl)
  }
}

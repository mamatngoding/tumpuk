package com.tumpuk.core

import com.tumpuk.core.domain.UpdateCheck
import com.tumpuk.core.domain.UpdateCheckParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Runs the parser against the exact payload the real repository returns today: one published
 * pre-release and nothing else. This is the case that made the first `/releases/latest` approach
 * answer 404, so it is pinned here rather than left to manual testing.
 */
class ReleaseFeedTest {

  private val realPayload = """
    [
      {
        "tag_name": "v0.1.0-rc1",
        "html_url": "https://github.com/mamatngoding/tumpuk/releases/tag/v0.1.0-rc1",
        "prerelease": true,
        "draft": false,
        "body": "Pre-release pertama Tumpuk 0.1.0-rc1.",
        "assets": [
          {
            "name": "Tumpuk-0.1.0-rc1.apk",
            "browser_download_url": "https://github.com/mamatngoding/tumpuk/releases/download/v0.1.0-rc1/Tumpuk-0.1.0-rc1.apk"
          }
        ]
      }
    ]
  """.trimIndent()

  @Test
  fun `an older install is offered the RC on the pre-release channel`() {
    val available = UpdateCheckParser.parse(
      realPayload,
      currentVersion = "0.0.9",
      channel = UpdateCheckParser.Channel.PRE_RELEASE,
    ) as UpdateCheck.Available

    assertEquals("0.1.0-rc1", available.info.version)
    assertTrue(available.info.isPreRelease)
    assertEquals(
      "https://github.com/mamatngoding/tumpuk/releases/download/v0.1.0-rc1/Tumpuk-0.1.0-rc1.apk",
      available.info.downloadUrl,
    )
  }

  @Test
  fun `a stable install is not nagged about the RC`() {
    assertEquals(
      UpdateCheck.UpToDate,
      UpdateCheckParser.parse(realPayload, "0.1.0", UpdateCheckParser.Channel.STABLE),
    )
  }

  @Test
  fun `the same RC installed is up to date`() {
    assertEquals(
      UpdateCheck.UpToDate,
      UpdateCheckParser.parse(realPayload, "0.1.0-rc1", UpdateCheckParser.Channel.PRE_RELEASE),
    )
  }

  @Test
  fun `a local 0_1_0 debug build counts as 0_1_0 and outranks the RC`() {
    // "0.1.0-debug" is a dev build of 0.1.0, not a pre-release: an RC of the same version is older.
    assertEquals(
      UpdateCheck.UpToDate,
      UpdateCheckParser.parse(realPayload, "0.1.0-debug", UpdateCheckParser.Channel.PRE_RELEASE),
    )
  }
}

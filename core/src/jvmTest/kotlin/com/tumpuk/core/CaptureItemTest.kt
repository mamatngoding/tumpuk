package com.tumpuk.core

import com.tumpuk.core.domain.CaptureItem
import com.tumpuk.core.model.CapturePayload
import com.tumpuk.core.model.CaptureRejection
import com.tumpuk.core.model.CaptureResult
import com.tumpuk.core.model.ItemQuery
import com.tumpuk.core.model.ItemType
import com.tumpuk.core.model.StagedFile
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class CaptureItemTest {

  @Test
  fun `text capture is saved and listed in inbox`() = runTest {
    val stack = TestStack()
    val result = stack.capture(CapturePayload.NoteCapture(title = "", body = "Remember the milk"))
    val saved = assertIs<CaptureResult.Saved>(result)
    assertEquals(ItemType.NOTE, saved.item.type)
    assertEquals("Remember the milk", saved.item.title)
    assertEquals(listOf(saved.item.id), stack.items.list(ItemQuery.inbox()).map { it.id })
    stack.close()
  }

  @Test
  fun `blank text is rejected and nothing is persisted`() = runTest {
    val stack = TestStack()
    val result = stack.capture(CapturePayload.NoteCapture(title = "", body = "   \n "))
    assertEquals(CaptureResult.Rejected(CaptureRejection.EMPTY_PAYLOAD), result)
    assertEquals(0, stack.items.count())
    stack.close()
  }

  @Test
  fun `shared bare url becomes a link with normalized url`() = runTest {
    // The share sheet classifies a lone URL before it reaches the capture use case.
    val stack = TestStack()
    val result = stack.capture(CapturePayload.LinkCapture("Example.COM/Path?x=1"))
    val saved = assertIs<CaptureResult.Saved>(result)
    assertEquals(ItemType.LINK, saved.item.type)
    assertEquals("https://example.com/Path?x=1", saved.item.url)
    stack.close()
  }

  @Test
  fun `invalid url is rejected`() = runTest {
    val stack = TestStack()
    val result = stack.capture(CapturePayload.LinkCapture("not a url at all"))
    assertEquals(CaptureResult.Rejected(CaptureRejection.INVALID_URL), result)
    assertEquals(0, stack.items.count())
    stack.close()
  }

  @Test
  fun `repeated share within the window is deduplicated`() = runTest {
    val stack = TestStack()
    val first = assertIs<CaptureResult.Saved>(stack.capture(CapturePayload.NoteCapture(title = "", body = "same thing")))
    stack.clock.advanceBy(1_000)
    val second = assertIs<CaptureResult.Saved>(stack.capture(CapturePayload.NoteCapture(title = "", body = "same thing")))
    assertTrue(second.deduplicated)
    assertEquals(first.item.id, second.item.id)
    assertEquals(1, stack.items.count())
    stack.close()
  }

  @Test
  fun `share after the dedupe window creates a new item`() = runTest {
    val stack = TestStack()
    stack.capture(CapturePayload.NoteCapture(title = "", body = "same thing"))
    stack.clock.advanceBy(CaptureItem.DEFAULT_DEDUPE_WINDOW_MS + 1)
    val second = assertIs<CaptureResult.Saved>(stack.capture(CapturePayload.NoteCapture(title = "", body = "same thing")))
    assertTrue(!second.deduplicated)
    assertEquals(2, stack.items.count())
    stack.close()
  }

  @Test
  fun `image share is stored with attachment metadata`() = runTest {
    val stack = TestStack()
    val staged = StagedFile(
      fileName = "cat.png",
      mimeType = "image/png",
      relativePath = "staging/cat.png",
      sizeBytes = 12,
      checksum = "abc",
    )
    val result = stack.capture(CapturePayload.FileCapture(staged))
    val saved = assertIs<CaptureResult.Saved>(result)
    assertEquals(ItemType.IMAGE, saved.item.type)
    assertEquals(1, saved.item.attachments.size)
    assertEquals("cat.png", saved.item.attachments.first().fileName)
    stack.close()
  }

  @Test
  fun `note with only whitespace is rejected`() = runTest {
    val stack = TestStack()
    val result = stack.capture(CapturePayload.NoteCapture(title = "  ", body = "\n"))
    assertEquals(CaptureResult.Rejected(CaptureRejection.EMPTY_PAYLOAD), result)
    stack.close()
  }
}

private suspend fun TestStack.capture(payload: CapturePayload): CaptureResult = capture.invoke(payload)
package com.tumpuk.core

import com.tumpuk.core.data.storage.AttachmentDraft
import com.tumpuk.core.model.CapturePayload
import com.tumpuk.core.model.CaptureResult
import com.tumpuk.core.model.ItemType
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Attaching files from inside the editor (PRD 6.4). */
class ItemAttachmentsTest {

  private fun draft(name: String, mime: String, body: String, size: Long? = null) = AttachmentDraft(
    fileName = name,
    mimeType = mime,
    sizeBytes = size,
    sourceRef = body,
  )

  private suspend fun TestStack.note(title: String = "note", body: String = "body"): String =
    assertIs<CaptureResult.Saved>(capture.invoke(CapturePayload.NoteCapture(title, body))).item.id

  @Test
  fun `attaching an image to a note keeps it a note and keeps its text`() = runTest {
    val stack = TestStack()
    val id = stack.note()
    val staged = stack.attachments.stage(listOf(draft("cat.png", "image/png", "png-bytes")))
    assertEquals(1, staged.attachments.size)
    assertTrue(staged.rejected.isEmpty())

    assertTrue(stack.attachments.attach(id, staged.attachments))

    val item = stack.items.findById(id)!!
    assertEquals(ItemType.NOTE, item.type, "text wins over attachments")
    assertEquals(1, item.attachments.size)
    assertEquals("cat.png", item.attachments.first().fileName)
    assertEquals("body", item.content, "attaching a file never drops the text")
    stack.close()
  }

  @Test
  fun `an image-only item is derived as IMAGE`() = runTest {
    val stack = TestStack()
    val staged = stack.attachments.stage(listOf(draft("cat.png", "image/png", "png-bytes")))
    val id = assertIs<CaptureResult.Saved>(
      stack.capture.invoke(CapturePayload.FileCapture(staged.attachments.first().let { a ->
        com.tumpuk.core.model.StagedFile(a.fileName, a.mimeType, a.localPath, a.sizeBytes, a.checksum)
      })),
    ).item.id
    assertEquals(ItemType.IMAGE, stack.items.findById(id)!!.type)
    stack.close()
  }

  @Test
  fun `a non-image attachment keeps the item as a NOTE`() = runTest {
    val stack = TestStack()
    val id = stack.note()
    val staged = stack.attachments.stage(listOf(draft("report.pdf", "application/pdf", "pdf-bytes")))
    assertTrue(stack.attachments.attach(id, staged.attachments))
    assertEquals(ItemType.NOTE, stack.items.findById(id)!!.type)
    stack.close()
  }

  @Test
  fun `staged attachments can be added to an item that does not exist yet`() = runTest {
    // The editor stages files before the note is saved; attach() is called after the insert.
    val stack = TestStack()
    val staged = stack.attachments.stage(listOf(draft("scan.jpg", "image/jpeg", "jpeg-bytes")))
    val id = stack.note()
    assertTrue(stack.attachments.attach(id, staged.attachments))
    assertEquals(1, stack.items.findById(id)!!.attachments.size)
    stack.close()
  }

  @Test
  fun `attaching twice with the same rows does not duplicate the attachment`() = runTest {
    val stack = TestStack()
    val id = stack.note()
    val staged = stack.attachments.stage(listOf(draft("a.png", "image/png", "bytes")))
    stack.attachments.attach(id, staged.attachments)
    stack.attachments.attach(id, staged.attachments)
    assertEquals(1, stack.items.findById(id)!!.attachments.size)
    stack.close()
  }

  @Test
  fun `attaching to a missing item deletes the staged files`() = runTest {
    val stack = TestStack()
    val staged = stack.attachments.stage(listOf(draft("a.png", "image/png", "bytes")))
    val path = staged.attachments.first().localPath
    assertFalse(stack.attachments.attach("no-such-item", staged.attachments))
    assertNull(stack.store.read(path))
    stack.close()
  }

  @Test
  fun `removing the last attachment deletes the file and keeps the note`() = runTest {
    val stack = TestStack()
    val id = stack.note()
    val staged = stack.attachments.stage(listOf(draft("a.png", "image/png", "bytes")))
    stack.attachments.attach(id, staged.attachments)
    val attachment = stack.items.findById(id)!!.attachments.first()

    assertTrue(stack.attachments.remove(id, attachment.id))

    val item = stack.items.findById(id)!!
    assertTrue(item.attachments.isEmpty())
    assertEquals(ItemType.NOTE, item.type)
    assertNull(stack.store.read(attachment.localPath))
    assertEquals("body", item.content)
    stack.close()
  }

  @Test
  fun `removing an unknown attachment reports failure and keeps the item`() = runTest {
    val stack = TestStack()
    val id = stack.note()
    assertFalse(stack.attachments.remove(id, "nope"))
    assertNotNull(stack.items.findById(id))
    stack.close()
  }

  @Test
  fun `file larger than the limit is rejected before it is copied`() = runTest {
    val stack = TestStack()
    val staged = stack.attachments.stage(
      listOf(draft("huge.bin", "application/octet-stream", "bytes", size = 30L * 1024 * 1024)),
    )
    assertTrue(staged.isEmpty)
    assertEquals(1, staged.rejected.size)
    assertEquals(ItemAttachmentsTestReject.TOO_LARGE, ItemAttachmentsTestReject.of(staged.rejected.first().reason))
    assertTrue(stack.store.files.isEmpty(), "nothing was written to managed storage")
    stack.close()
  }

  @Test
  fun `empty file is rejected and its staging file removed`() = runTest {
    val stack = TestStack()
    val staged = stack.attachments.stage(listOf(draft("empty.txt", "text/plain", "")))
    assertTrue(staged.isEmpty)
    assertEquals(ItemAttachmentsTestReject.EMPTY, ItemAttachmentsTestReject.of(staged.rejected.first().reason))
    assertTrue(stack.store.files.isEmpty())
    stack.close()
  }

  @Test
  fun `batch with one good and one empty file keeps the good one`() = runTest {
    val stack = TestStack()
    val staged = stack.attachments.stage(
      listOf(
        draft("good.png", "image/png", "bytes"),
        draft("empty.txt", "text/plain", ""),
      ),
    )
    assertEquals(1, staged.attachments.size)
    assertEquals(1, staged.rejected.size)
    assertEquals("good.png", staged.attachments.first().fileName)
    stack.close()
  }

  @Test
  fun `discarding staged files leaves no orphan in managed storage`() = runTest {
    val stack = TestStack()
    val staged = stack.attachments.stage(listOf(draft("a.png", "image/png", "bytes")))
    stack.attachments.discard(staged.attachments)
    assertTrue(stack.store.files.isEmpty())
    stack.close()
  }
}

/** Maps the domain reject reason to a comparable enum without importing it twice in asserts. */
private enum class ItemAttachmentsTestReject {
  TOO_LARGE, UNREADABLE, EMPTY;

  companion object {
    fun of(reason: com.tumpuk.core.domain.ItemAttachments.RejectReason): ItemAttachmentsTestReject =
      when (reason) {
        com.tumpuk.core.domain.ItemAttachments.RejectReason.TOO_LARGE -> TOO_LARGE
        com.tumpuk.core.domain.ItemAttachments.RejectReason.UNREADABLE -> UNREADABLE
        com.tumpuk.core.domain.ItemAttachments.RejectReason.EMPTY -> EMPTY
      }
  }
}
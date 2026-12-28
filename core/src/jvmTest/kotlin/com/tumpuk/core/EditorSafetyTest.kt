package com.tumpuk.core

import com.tumpuk.core.model.Attachment
import com.tumpuk.core.model.CapturePayload
import com.tumpuk.core.model.CaptureResult
import com.tumpuk.core.model.ItemQuery
import com.tumpuk.core.model.ItemScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Guards the "closing must not silently lose data" rule at the level where it is enforceable without
 * Compose: an item loaded and left untouched is byte-identical, and edits are only written on save.
 * The editor's own dirty-flag logic mirrors this; these tests pin the storage half of the contract.
 */
class EditorSafetyTest {

  @Test
  fun `opening and closing an item without editing leaves it unchanged`() = runTest {
    val stack = TestStack()
    val saved = assertIs<CaptureResult.Saved>(
      stack.capture.invoke(CapturePayload.NoteCapture("Title", "Body", url = "https://example.com")),
    ).item

    // Simulate the editor loading the item and closing without saving.
    val reopened = stack.items.findById(saved.id)!!
    assertEquals(saved, reopened)
    assertEquals(saved.updatedAt, reopened.updatedAt)
    stack.close()
  }

  @Test
  fun `saving writes exactly the draft and nothing else`() = runTest {
    val stack = TestStack()
    val saved = assertIs<CaptureResult.Saved>(
      stack.capture.invoke(CapturePayload.NoteCapture("Old", "Old body")),
    ).item

    stack.clock.advanceBy(1_000)
    assertTrue(stack.actions.updateContent(saved.id, "New", "New body", null))

    val edited = stack.items.findById(saved.id)!!
    assertEquals("New", edited.title)
    assertEquals("New body", edited.content)
    assertTrue(edited.updatedAt > saved.updatedAt)
    assertEquals(saved.createdAt, edited.createdAt, "editing never changes when the item was created")
    assertEquals(saved.id, edited.id)
    stack.close()
  }

  @Test
  fun `a note with an image attachment round-trips without dropping either part`() = runTest {
    val stack = TestStack()
    val saved = assertIs<CaptureResult.Saved>(
      stack.capture.invoke(CapturePayload.NoteCapture("With image", "text stays")),
    ).item
    val staged = stack.attachments.stage(
      listOf(
        com.tumpuk.core.data.storage.AttachmentDraft(
          fileName = "shot.png",
          mimeType = "image/png",
          sizeBytes = null,
          sourceRef = "bytes",
        ),
      ),
    )
    assertTrue(stack.attachments.attach(saved.id, staged.attachments))

    val reopened = stack.items.findById(saved.id)!!
    assertEquals("text stays", reopened.content)
    assertEquals(1, reopened.attachments.size)
    assertEquals(Attachment::class, reopened.attachments.first()::class)
    stack.close()
  }

  @Test
  fun `tag and collection assignments survive a content edit`() = runTest {
    val stack = TestStack()
    val tag = stack.tags.create("keep")
    val collection = stack.collections.create("Reading")
    val saved = assertIs<CaptureResult.Saved>(
      stack.capture.invoke(CapturePayload.NoteCapture("Tagged", "body")),
    ).item
    stack.tags.assign(saved.id, tag.id)
    stack.collections.addItem(collection.id, saved.id)

    assertTrue(stack.actions.updateContent(saved.id, "Tagged v2", "body v2", null))

    val edited = stack.items.findById(saved.id)!!
    assertEquals(listOf("keep"), edited.tags.map { it.name })
    assertEquals(listOf(collection.id), edited.collectionIds)
    assertEquals(listOf(saved.id), stack.items.list(ItemQuery(scope = ItemScope.ACTIVE)).map { it.id })
    stack.close()
  }
}

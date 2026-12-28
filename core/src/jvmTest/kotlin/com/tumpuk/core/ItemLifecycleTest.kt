package com.tumpuk.core

import com.tumpuk.core.domain.BulkActions
import com.tumpuk.core.domain.ItemActions
import com.tumpuk.core.model.CapturePayload
import com.tumpuk.core.model.CaptureResult
import com.tumpuk.core.model.ItemQuery
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ItemLifecycleTest {

  private suspend fun TestStack.save(text: String): String {
    val result = capture.invoke(CapturePayload.NoteCapture(title = "", body = text))
    return assertIs<CaptureResult.Saved>(result).item.id
  }

  @Test
  fun `favorite persists and filters`() = runTest {
    val stack = TestStack()
    val id = stack.save("favorite me")
    assertTrue(stack.actions.setFavorite(id, true))
    val favorites = stack.items.list(ItemQuery.favorites())
    assertEquals(listOf(id), favorites.map { it.id })
    stack.close()
  }

  @Test
  fun `archive removes from inbox and restore brings it back`() = runTest {
    val stack = TestStack()
    val id = stack.save("archive me")
    assertTrue(stack.actions.archive(id))
    assertTrue(stack.items.list(ItemQuery.inbox()).isEmpty())
    assertEquals(listOf(id), stack.items.list(ItemQuery.archived()).map { it.id })
    assertTrue(stack.actions.unarchive(id))
    assertEquals(listOf(id), stack.items.list(ItemQuery.inbox()).map { it.id })
    stack.close()
  }

  @Test
  fun `trash hides from inbox, keeps content, and restore works`() = runTest {
    val stack = TestStack()
    val id = stack.save("trash me")
    assertTrue(stack.actions.trash(id))
    assertTrue(stack.items.list(ItemQuery.inbox()).isEmpty())
    val trashed = stack.items.list(ItemQuery.trash())
    assertEquals(1, trashed.size)
    assertEquals("trash me", trashed.first().content)
    assertTrue(stack.actions.restore(id))
    assertEquals(1, stack.items.list(ItemQuery.inbox()).size)
    stack.close()
  }

  @Test
  fun `editing content bumps updatedAt without creating a duplicate`() = runTest {
    val stack = TestStack()
    val id = stack.save("original")
    stack.clock.advanceBy(5_000)
    assertTrue(stack.actions.updateContent(id, "edited title", "edited body", null))
    val item = stack.items.findById(id)!!
    assertEquals("edited title", item.title)
    assertEquals("edited body", item.content)
    assertTrue(item.updatedAt > item.createdAt)
    assertEquals(1, stack.items.count())
    stack.close()
  }

  @Test
  fun `editing with an invalid url is refused and content stays untouched`() = runTest {
    val stack = TestStack()
    val id = stack.save("keep me")
    assertTrue(!stack.actions.updateContent(id, "t", "c", "definitely not a url"))
    assertEquals("keep me", stack.items.findById(id)!!.content)
    stack.close()
  }

  @Test
  fun `missing id returns false instead of throwing`() = runTest {
    val stack = TestStack()
    val actions = ItemActions(stack.items, stack.clock)
    assertTrue(!actions.setFavorite("nope", true))
    assertNull(stack.items.findById("nope"))
    stack.close()
  }

  @Test
  fun `bulk archive reports partial failure honestly`() = runTest {
    val stack = TestStack()
    val id = stack.save("bulk me")
    val bulk = BulkActions(stack.items, stack.tags, stack.clock)
    val result = bulk.archive(listOf(id, "missing"))
    assertEquals(listOf(id), result.succeeded)
    assertEquals(listOf("missing"), result.failed)
    assertTrue(stack.items.findById(id)!!.archivedAt != null)
    assertEquals(listOf(id), stack.items.list(ItemQuery.archived()).map { it.id })
    stack.close()
  }
}
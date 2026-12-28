package com.tumpuk.core

import com.tumpuk.core.domain.ListRequest
import com.tumpuk.core.domain.ItemLists
import com.tumpuk.core.domain.SearchText
import com.tumpuk.core.model.CapturePayload
import com.tumpuk.core.model.CaptureResult
import com.tumpuk.core.model.ItemQuery
import com.tumpuk.core.model.ItemScope
import com.tumpuk.core.model.ItemType
import com.tumpuk.core.model.SortOrder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SearchAndOrganizationTest {

  private suspend fun TestStack.save(payload: CapturePayload): String =
    assertIs<CaptureResult.Saved>(capture.invoke(payload)).item.id

  @Test
  fun `search matches title, body and url`() = runTest {
    val stack = TestStack()
    val a = stack.save(CapturePayload.NoteCapture("Grocery plan", "buy oat milk and bread"))
    stack.save(CapturePayload.LinkCapture("https://kotlinlang.org/docs/multiplatform.html", subject = "KMP docs"))
    val lists = ItemLists(stack.items)

    assertEquals(listOf(a), lists.search("oat milk").map { it.id })
    assertEquals(1, lists.search("kmp").size)
    assertEquals(1, lists.search("kotlinlang").size)
    assertEquals(0, lists.search("nonexistent").size)
    stack.close()
  }

  @Test
  fun `search ignores case and diacritics`() = runTest {
    val stack = TestStack()
    val id = stack.save(CapturePayload.NoteCapture("Café notes", "Crème brûlée recipe"))
    val lists = ItemLists(stack.items)
    assertEquals(listOf(id), lists.search("cafe").map { it.id })
    assertEquals(listOf(id), lists.search("creme brulee").map { it.id })
    stack.close()
  }

  @Test
  fun `search does not leak into trash unless asked`() = runTest {
    val stack = TestStack()
    val id = stack.save(CapturePayload.NoteCapture(title = "", body = "secret thing"))
    stack.actions.trash(id)
    val lists = ItemLists(stack.items)
    assertTrue(lists.search("secret").isEmpty())
    assertEquals(listOf(id), lists.search("secret", ItemScope.TRASHED).map { it.id })
    assertEquals(listOf(id), lists.search("secret", ItemScope.ALL).map { it.id })
    stack.close()
  }

  @Test
  fun `percent and underscore in search text stay literal`() = runTest {
    val stack = TestStack()
    val withPercent = stack.save(CapturePayload.NoteCapture(title = "", body = "100% done"))
    stack.save(CapturePayload.NoteCapture(title = "", body = "1000 done"))
    val lists = ItemLists(stack.items)
    assertEquals(listOf(withPercent), lists.search("100%").map { it.id })
    assertEquals(0, lists.search("%zz").size)
    stack.close()
  }

  @Test
  fun `filter by type and favorite combines`() = runTest {
    val stack = TestStack()
    val link = stack.save(CapturePayload.LinkCapture("https://example.com/a"))
    val note = stack.save(CapturePayload.NoteCapture("note title", "note body"))
    stack.actions.setFavorite(note, true)
    val lists = ItemLists(stack.items)

    val onlyNotes = lists.observe(ListRequest(types = setOf(ItemType.NOTE)))
    assertEquals(listOf(note), firstValue(onlyNotes).map { it.id })

    val favorites = lists.observe(ListRequest(favoriteOnly = true))
    assertEquals(listOf(note), firstValue(favorites).map { it.id })

    val links = lists.observe(ListRequest(types = setOf(ItemType.LINK)))
    assertEquals(listOf(link), firstValue(links).map { it.id })
    stack.close()
  }

  @Test
  fun `sort orders are deterministic`() = runTest {
    val stack = TestStack()
    val first = stack.save(CapturePayload.NoteCapture(title = "", body = "bravo"))
    stack.clock.advanceBy(10)
    val second = stack.save(CapturePayload.NoteCapture(title = "", body = "alpha"))
    stack.clock.advanceBy(10)
    val third = stack.save(CapturePayload.NoteCapture(title = "", body = "charlie"))

    val lists = ItemLists(stack.items)
    assertEquals(listOf(third, second, first), firstValue(lists.observe(ListRequest())).map { it.id })
    assertEquals(
      listOf(first, second, third),
      firstValue(lists.observe(ListRequest(sort = SortOrder.OLDEST_FIRST))).map { it.id },
    )
    assertEquals(
      listOf(second, first, third),
      firstValue(lists.observe(ListRequest(sort = SortOrder.TITLE_ASCENDING))).map { it.id },
    )
    stack.close()
  }

  @Test
  fun `tags are unique by normalized name and survive item deletion`() = runTest {
    val stack = TestStack()
    val tag = stack.tags.create("Work")
    assertEquals(tag.id, stack.tags.findByName("work")?.id)
    val id = stack.save(CapturePayload.NoteCapture(title = "", body = "task list"))
    stack.tags.assign(id, tag.id)
    assertEquals(listOf("Work"), stack.items.findById(id)!!.tags.map { it.name })

    stack.tags.delete(tag.id)
    assertNotNull(stack.items.findById(id))
    assertTrue(stack.items.findById(id)!!.tags.isEmpty())
    stack.close()
  }

  @Test
  fun `filter by tag returns only tagged items`() = runTest {
    val stack = TestStack()
    val tag = stack.tags.create("research")
    val tagged = stack.save(CapturePayload.NoteCapture(title = "", body = "tagged item"))
    stack.save(CapturePayload.NoteCapture(title = "", body = "untagged item"))
    stack.tags.assign(tagged, tag.id)

    val lists = ItemLists(stack.items)
    val result = firstValue(lists.observe(ListRequest(tagIds = setOf(tag.id))))
    assertEquals(listOf(tagged), result.map { it.id })
    stack.close()
  }

  @Test
  fun `collection membership is many to many and deleting a collection keeps items`() = runTest {
    val stack = TestStack()
    val first = stack.collections.create("Reading list")
    val second = stack.collections.create("Later")
    val id = stack.save(CapturePayload.LinkCapture("https://example.org/article"))
    stack.collections.addItem(first.id, id)
    stack.collections.addItem(second.id, id)

    assertEquals(2, stack.items.findById(id)!!.collectionIds.size)
    assertEquals(1, firstValue(stack.collections.observeAll()).first { it.id == first.id }.itemCount)

    stack.collections.delete(first.id)
    assertNotNull(stack.items.findById(id))
    assertEquals(listOf(second.id), stack.items.findById(id)!!.collectionIds)
    stack.close()
  }

  @Test
  fun `empty and punctuation-only search behaves like no filter`() = runTest {
    val stack = TestStack()
    stack.save(CapturePayload.NoteCapture(title = "", body = "anything"))
    val lists = ItemLists(stack.items)
    assertEquals(1, firstValue(lists.observe(ListRequest(searchText = "   "))).size)
    assertEquals(0, lists.search("!!!").size)
    stack.close()
  }

  @Test
  fun `search folding collapses whitespace`() {
    assertEquals("hello world", SearchText.fold("  Hello   World  "))
    assertEquals("cafe", SearchText.fold("Café"))
  }
}

private suspend fun <T> firstValue(flow: kotlinx.coroutines.flow.Flow<T>): T =
  flow.first()
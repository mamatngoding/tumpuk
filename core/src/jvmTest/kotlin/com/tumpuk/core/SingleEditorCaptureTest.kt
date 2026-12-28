package com.tumpuk.core

import com.tumpuk.core.model.CapturePayload
import com.tumpuk.core.model.CaptureRejection
import com.tumpuk.core.model.CaptureResult
import com.tumpuk.core.model.ItemType
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * One editor, three fields, no user-chosen "mode". These tests pin the derivation rules so the
 * stored type always follows what the user actually filled in.
 */
class SingleEditorCaptureTest {

  @Test
  fun `note with only a title is stored as NOTE`() = runTest {
    val stack = TestStack()
    val saved = assertIs<CaptureResult.Saved>(
      stack.capture.invoke(CapturePayload.NoteCapture(title = "Just a title", body = "")),
    )
    assertEquals(ItemType.NOTE, saved.item.type)
    assertEquals("Just a title", saved.item.title)
    stack.close()
  }

  @Test
  fun `note with title and link stays NOTE and keeps the url`() = runTest {
    val stack = TestStack()
    val saved = assertIs<CaptureResult.Saved>(
      stack.capture.invoke(
        CapturePayload.NoteCapture(
          title = "KMP docs",
          body = "Read this later",
          url = "kotlinlang.org/docs",
        ),
      ),
    )
    assertEquals(ItemType.NOTE, saved.item.type)
    assertEquals("https://kotlinlang.org/docs", saved.item.url)
    assertEquals("Read this later", saved.item.content)
    stack.close()
  }

  @Test
  fun `link with no text is stored as LINK`() = runTest {
    val stack = TestStack()
    val saved = assertIs<CaptureResult.Saved>(
      stack.capture.invoke(CapturePayload.NoteCapture(title = "", body = "", url = "https://example.com/a")),
    )
    assertEquals(ItemType.LINK, saved.item.type)
    assertEquals("https://example.com/a", saved.item.title, "a bare link uses the url as its title")
    stack.close()
  }

  @Test
  fun `link plus text is a NOTE because there is text to read`() = runTest {
    val stack = TestStack()
    val saved = assertIs<CaptureResult.Saved>(
      stack.capture.invoke(
        CapturePayload.NoteCapture(title = "Spec", body = "check section 3", url = "https://example.com/spec"),
      ),
    )
    assertEquals(ItemType.NOTE, saved.item.type)
    stack.close()
  }

  @Test
  fun `invalid link is rejected and nothing is stored`() = runTest {
    val stack = TestStack()
    val result = stack.capture.invoke(
      CapturePayload.NoteCapture(title = "t", body = "b", url = "not a link"),
    )
    assertEquals(CaptureResult.Rejected(CaptureRejection.INVALID_URL), result)
    assertEquals(0, stack.items.count())
    stack.close()
  }

  @Test
  fun `completely empty form is rejected`() = runTest {
    val stack = TestStack()
    val result = stack.capture.invoke(CapturePayload.NoteCapture(title = "  ", body = "\n", url = "  "))
    assertEquals(CaptureResult.Rejected(CaptureRejection.EMPTY_PAYLOAD), result)
    stack.close()
  }

  @Test
  fun `text only body derives a title from the first line`() = runTest {
    val stack = TestStack()
    val saved = assertIs<CaptureResult.Saved>(
      stack.capture.invoke(
        CapturePayload.NoteCapture(title = "", body = "Grocery list\n- oat milk\n- bread"),
      ),
    )
    assertEquals("Grocery list", saved.item.title)
    assertEquals(ItemType.NOTE, saved.item.type)
    stack.close()
  }

  @Test
  fun `editing a note to only a link changes its stored type`() = runTest {
    val stack = TestStack()
    val saved = assertIs<CaptureResult.Saved>(
      stack.capture.invoke(CapturePayload.NoteCapture(title = "t", body = "body")),
    )
    assertEquals(ItemType.NOTE, saved.item.type)
    stack.actions.updateContent(saved.item.id, title = "Site", content = "", url = "example.com")
    val edited = stack.items.findById(saved.item.id)!!
    assertEquals(ItemType.LINK, edited.type)
    assertEquals("https://example.com", edited.url)
    assertEquals(null, edited.content)
    stack.close()
  }

  @Test
  fun `editing a link to add text turns it back into a note`() = runTest {
    val stack = TestStack()
    val saved = assertIs<CaptureResult.Saved>(
      stack.capture.invoke(CapturePayload.NoteCapture(title = "", body = "", url = "https://example.com/x")),
    )
    assertEquals(ItemType.LINK, saved.item.type)
    stack.actions.updateContent(saved.item.id, title = "Notes on X", content = "important", url = "https://example.com/x")
    val edited = stack.items.findById(saved.item.id)!!
    assertEquals(ItemType.NOTE, edited.type)
    assertEquals("important", edited.content)
    stack.close()
  }

  @Test
  fun `empty edit is refused instead of blanking the row`() = runTest {
    val stack = TestStack()
    val saved = assertIs<CaptureResult.Saved>(
      stack.capture.invoke(CapturePayload.NoteCapture(title = "keep", body = "content")),
    )
    val ok = stack.actions.updateContent(saved.item.id, title = "  ", content = " ", url = null)
    assertEquals(false, ok)
    assertEquals("content", stack.items.findById(saved.item.id)!!.content)
    stack.close()
  }
}
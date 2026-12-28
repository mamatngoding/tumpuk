package com.tumpuk.core

import com.tumpuk.core.domain.BackupJson
import com.tumpuk.core.domain.BackupMapper
import com.tumpuk.core.domain.BackupValidator
import com.tumpuk.core.domain.ExportBackup
import com.tumpuk.core.domain.ImportBackup
import com.tumpuk.core.domain.ValidationOutcome
import com.tumpuk.core.model.BackupError
import com.tumpuk.core.model.BackupResult
import com.tumpuk.core.model.CapturePayload
import com.tumpuk.core.model.CaptureResult
import com.tumpuk.core.model.ImportMode
import com.tumpuk.core.model.ItemQuery
import com.tumpuk.core.model.ItemScope
import com.tumpuk.core.model.StagedFile
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class BackupTest {

  private fun export(stack: TestStack) = ExportBackup(
    items = stack.items,
    tags = stack.tags,
    collections = stack.collections,
    store = stack.store,
    time = stack.clock,
    appVersion = "0.1.0-test",
  )

  private fun import(stack: TestStack) = ImportBackup(
    items = stack.items,
    tags = stack.tags,
    collections = stack.collections,
    store = stack.store,
    ids = stack.ids,
    time = stack.clock,
  )

  private suspend fun TestStack.seed() {
    val tag = tags.create("work")
    val collection = collections.create("Project", "things for the project")
    assertIs<CaptureResult.Saved>(capture.invoke(CapturePayload.NoteCapture("Meeting", "notes about the release")))
    val link = assertIs<CaptureResult.Saved>(
      capture.invoke(CapturePayload.LinkCapture("https://example.com/spec", subject = "Spec")),
    )
    val staged = StagedFile(
      fileName = "diagram.png",
      mimeType = "image/png",
      relativePath = store.pathFor("seed", "img1", "png"),
      sizeBytes = 21,
      checksum = com.tumpuk.core.domain.Sha256.hashHex("image-bytes"),
    )
    store.write(staged.relativePath, "image-bytes".encodeToByteArray())
    val image = assertIs<CaptureResult.Saved>(capture.invoke(CapturePayload.FileCapture(staged)))
    tags.assign(link.item.id, tag.id)
    collections.addItem(collection.id, image.item.id)
  }

  @Test
  fun `export then import into an empty database restores everything`() = runTest {
    val source = TestStack()
    source.seed()
    val bundle = export(source).bundle()
    val expectedItems = source.items.list(ItemQuery(scope = ItemScope.ALL)).size
    assertEquals(expectedItems, bundle.archive.items.size)
    assertEquals(1, bundle.archive.attachments.size)

    val target = TestStack()
    val result = import(target).invoke(bundle.archive, bundle.attachments, ImportMode.REPLACE)
    assertIs<BackupResult.Success>(result)
    assertEquals(expectedItems, result.itemCount)

    val restored = target.items.list(ItemQuery(scope = ItemScope.ALL))
    assertEquals(expectedItems, restored.size)
    val restoredImage = restored.first { it.type == com.tumpuk.core.model.ItemType.IMAGE }
    val bytes = target.store.read(restoredImage.attachments.first().localPath)
    assertEquals("image-bytes", bytes?.decodeToString())
    assertEquals(1, target.tags.listAll().size)
    assertEquals(1, target.collections.listAll().size)

    target.close()
    source.close()
  }

  @Test
  fun `merge skips items that already exist instead of duplicating`() = runTest {
    val source = TestStack()
    source.seed()
    val bundle = export(source).bundle()

    val target = TestStack()
    import(target).invoke(bundle.archive, bundle.attachments, ImportMode.REPLACE)
    val before = target.items.list(ItemQuery(scope = ItemScope.ALL)).size
    val second = import(target).invoke(bundle.archive, bundle.attachments, ImportMode.MERGE)
    assertIs<BackupResult.Success>(second)
    assertEquals(0, second.itemCount)
    assertEquals(before, target.items.list(ItemQuery(scope = ItemScope.ALL)).size)
    target.close()
    source.close()
  }

  @Test
  fun `replace clears previous content`() = runTest {
    val source = TestStack()
    source.seed()
    val bundle = export(source).bundle()

    val target = TestStack()
    assertIs<CaptureResult.Saved>(target.capture.invoke(CapturePayload.NoteCapture(title = "local only", body = "")))
    assertEquals(1, target.items.count())
    import(target).invoke(bundle.archive, bundle.attachments, ImportMode.REPLACE)
    val titles = target.items.list(ItemQuery(scope = ItemScope.ALL)).map { it.title }
    assertTrue("local only" !in titles)
    target.close()
    source.close()
  }

  @Test
  fun `corrupted item data fails validation before any write`() = runTest {
    val source = TestStack()
    source.seed()
    val bundle = export(source).bundle()

    val corrupted = bundle.archive.copy(
      items = bundle.archive.items.map { it.copy(type = "UNKNOWN_TYPE") },
    )
    val target = TestStack()
    val result = import(target).invoke(corrupted, bundle.attachments, ImportMode.REPLACE)
    val failure = assertIs<BackupResult.Failure>(result)
    assertEquals(BackupError.INVALID_ITEM, failure.error)
    assertEquals(0, target.items.count())
    target.close()
    source.close()
  }

  @Test
  fun `checksum mismatch is detected`() = runTest {
    val source = TestStack()
    source.seed()
    val bundle = export(source).bundle()
    val tampered = bundle.archive.copy(
      items = bundle.archive.items.mapIndexed { index, item ->
        if (index == 0) item.copy(title = "tampered") else item
      },
    )
    val outcome = BackupValidator.validate(tampered) { bytes -> bundle.attachments[bytes.archivePath] }
    assertEquals(BackupError.CHECKSUM_MISMATCH, assertIs<ValidationOutcome.Invalid>(outcome).error)
    source.close()
  }

  @Test
  fun `missing attachment file is rejected`() = runTest {
    val source = TestStack()
    source.seed()
    val bundle = export(source).bundle()
    val outcome = BackupValidator.validate(bundle.archive) { null }
    assertEquals(BackupError.ATTACHMENT_MISSING, assertIs<ValidationOutcome.Invalid>(outcome).error)
    source.close()
  }

  @Test
  fun `path traversal in attachment paths is rejected`() = runTest {
    val source = TestStack()
    source.seed()
    val bundle = source.store.files.keys.first()
    assertTrue(BackupValidator.isSafeRelativePath(bundle))
    assertTrue(!BackupValidator.isSafeRelativePath("../../etc/passwd"))
    assertTrue(!BackupValidator.isSafeRelativePath("/abs/path"))
    assertTrue(!BackupValidator.isSafeRelativePath("attachments/../../x"))
    source.close()
  }

  @Test
  fun `unsupported format version is rejected`() = runTest {
    val source = TestStack()
    source.seed()
    val bundle = export(source).bundle()
    val older = bundle.archive.copy(manifest = bundle.archive.manifest.copy(formatVersion = 99))
    val outcome = BackupValidator.validate(older) { bytes -> bundle.attachments[bytes.archivePath] }
    assertEquals(BackupError.UNSUPPORTED_VERSION, assertIs<ValidationOutcome.Invalid>(outcome).error)
    source.close()
  }

  @Test
  fun `json round trip preserves the archive`() = runTest {
    val source = TestStack()
    source.seed()
    val bundle = export(source).bundle()
    val decoded = BackupJson.decode(bundle.json).getOrThrow()
    assertEquals(bundle.archive.manifest.dataChecksum, decoded.manifest.dataChecksum)
    assertEquals(bundle.archive.items.size, decoded.items.size)
    source.close()
  }

  @Test
  fun `manifest counts must match content`() = runTest {
    val source = TestStack()
    source.seed()
    val bundle = export(source).bundle()
    val broken = bundle.archive.copy(manifest = bundle.archive.manifest.copy(itemCount = 99))
    val outcome = BackupValidator.validate(broken) { bytes -> bundle.attachments[bytes.archivePath] }
    assertEquals(BackupError.CORRUPT_DATA, assertIs<ValidationOutcome.Invalid>(outcome).error)
    source.close()
  }

  @Test
  fun `archive names never escape the attachments directory`() {
    assertEquals("etc_passwd", BackupMapper.safeArchiveName("../../etc/passwd"))
    assertTrue(!BackupMapper.safeArchiveName("a/b\\c").contains('/'))
  }
}
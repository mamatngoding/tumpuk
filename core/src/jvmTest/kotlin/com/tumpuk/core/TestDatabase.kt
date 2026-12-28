package com.tumpuk.core

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.tumpuk.core.data.database.TumpukDatabase
import com.tumpuk.core.data.database.TumpukDatabaseConstructor
import com.tumpuk.core.data.repository.RoomCollectionRepository
import com.tumpuk.core.data.repository.RoomItemRepository
import com.tumpuk.core.data.repository.RoomTagRepository
import com.tumpuk.core.data.storage.AttachmentStore
import com.tumpuk.core.data.storage.AttachmentDraft
import com.tumpuk.core.data.storage.StoredFile
import com.tumpuk.core.domain.CaptureItem
import com.tumpuk.core.domain.ItemActions
import com.tumpuk.core.domain.ItemAttachments
import com.tumpuk.core.domain.Sha256
import com.tumpuk.core.model.FixedTimeSource
import com.tumpuk.core.model.IdGenerator
import com.tumpuk.core.model.SequentialIdGenerator
import kotlinx.coroutines.Dispatchers

/** In-memory Room database over the real bundled SQLite driver. */
fun createTestDatabase(): TumpukDatabase =
  Room.inMemoryDatabaseBuilder<TumpukDatabase>(factory = TumpukDatabaseConstructor::initialize)
    .setDriver(BundledSQLiteDriver())
    .setQueryCoroutineContext(Dispatchers.IO)
    .build()

/** In-memory attachment store: same contract, no filesystem. */
class FakeAttachmentStore : AttachmentStore {
  val files = mutableMapOf<String, ByteArray>()

  override suspend fun stagingDirectory(): String = "staging"
  override suspend fun write(relativePath: String, bytes: ByteArray): StoredFile {
    files[relativePath] = bytes
    return StoredFile(relativePath, bytes.size.toLong(), Sha256.hashHex(bytes))
  }
  override suspend fun importFile(draft: AttachmentDraft): StoredFile {
    val bytes = draft.sourceRef.encodeToByteArray()
    return write(draft.sourceRef, bytes)
  }
  override suspend fun read(relativePath: String): ByteArray? = files[relativePath]
  override suspend fun delete(relativePath: String): Boolean = files.remove(relativePath) != null
  override suspend fun exists(relativePath: String): Boolean = files.containsKey(relativePath)
  override suspend fun totalManagedBytes(): Long = files.values.sumOf { it.size.toLong() }
  override suspend fun deleteAllManaged() { files.clear() }
  override suspend fun listManagedPaths(): List<String> = files.keys.toList()
  override fun absolutePath(relativePath: String): String = "/fake/$relativePath"
  override fun pathFor(itemId: String, attachmentId: String, extension: String): String =
    "attachments/$itemId/$attachmentId.$extension"
}

/** Wires the whole core stack against an in-memory database for behavior tests. */
class TestStack(
  val database: TumpukDatabase = createTestDatabase(),
  val clock: FixedTimeSource = FixedTimeSource(1_700_000_000_000),
  val ids: IdGenerator = SequentialIdGenerator("t"),
  val store: FakeAttachmentStore = FakeAttachmentStore(),
) {
  val items = RoomItemRepository(database)
  val tags = RoomTagRepository(database, ids, clock)
  val collections = RoomCollectionRepository(database, ids, clock)
  val capture = CaptureItem(items, tags, store, ids, clock)
  val actions = ItemActions(items, clock)
  val attachments = ItemAttachments(items, store, ids, clock)
}

suspend fun TestStack.close() {
  database.close()
}

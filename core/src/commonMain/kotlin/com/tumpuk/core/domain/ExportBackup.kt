package com.tumpuk.core.domain

import com.tumpuk.core.data.repository.CollectionRepository
import com.tumpuk.core.data.repository.ItemRepository
import com.tumpuk.core.data.repository.TagRepository
import com.tumpuk.core.data.storage.AttachmentStore
import com.tumpuk.core.model.BackupArchive
import com.tumpuk.core.model.BackupError
import com.tumpuk.core.model.BackupResult
import com.tumpuk.core.model.ItemQuery
import com.tumpuk.core.model.ItemScope
import com.tumpuk.core.model.TimeSource
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Serialized archive plus its attachment bytes, ready for a platform-specific sink. */
data class BackupBundle(
  val archive: BackupArchive,
  val json: String,
  val attachments: Map<String, ByteArray>,
)

/**
 * Builds a complete backup (BAK-001): manifest, items, tags, collections, attachment metadata and
 * the attachment bytes themselves. Nothing is written to a user-visible destination here — the
 * platform layer decides where the archive lands.
 */
class ExportBackup(
  private val items: ItemRepository,
  private val tags: TagRepository,
  private val collections: CollectionRepository,
  private val store: AttachmentStore,
  private val time: TimeSource,
  private val appVersion: String,
) {

  suspend fun invoke(): BackupResult {
    val allItems = items.list(ItemQuery(scope = ItemScope.ALL))
    val allTags = tags.listAll()
    val allCollections = collections.listAll()
    val archive = BackupMapper.toArchive(
      items = allItems,
      tags = allTags,
      collections = allCollections,
      appVersion = appVersion,
      exportedAt = time.nowMillis(),
    )
    val attachmentBytes = mutableMapOf<String, ByteArray>()
    for (attachment in archive.attachments) {
      val bytes = store.read(attachment.localPath)
        ?: return BackupResult.Failure(BackupError.ATTACHMENT_MISSING, attachment.localPath)
      if (bytes.size.toLong() != attachment.sizeBytes) {
        return BackupResult.Failure(BackupError.ATTACHMENT_CHECKSUM_MISMATCH, attachment.localPath)
      }
      if (Sha256.hashHex(bytes) != attachment.checksum) {
        return BackupResult.Failure(BackupError.ATTACHMENT_CHECKSUM_MISMATCH, attachment.localPath)
      }
      attachmentBytes[attachment.archivePath] = bytes
    }
    return BackupResult.Success(archive.items.size, archive.attachments.size)
  }

  /** Builds the bundle for the platform sink to write. Kept separate so [invoke] stays cheap to test. */
  suspend fun bundle(): BackupBundle {
    val allItems = items.list(ItemQuery(scope = ItemScope.ALL))
    val archive = BackupMapper.toArchive(
      items = allItems,
      tags = tags.listAll(),
      collections = collections.listAll(),
      appVersion = appVersion,
      exportedAt = time.nowMillis(),
    )
    val attachmentBytes = buildMap {
      for (attachment in archive.attachments) {
        val bytes = store.read(attachment.localPath) ?: continue
        put(attachment.archivePath, bytes)
      }
    }
    return BackupBundle(
      archive = archive,
      json = BackupJson.encode(archive),
      attachments = attachmentBytes,
    )
  }
}

/** One JSON configuration for export and import so the two can never drift apart. */
object BackupJson {
  private val json = Json {
    encodeDefaults = true
    ignoreUnknownKeys = true
    isLenient = false
  }

  fun encode(archive: BackupArchive): String = json.encodeToString(archive)

  fun decode(text: String): Result<BackupArchive> = runCatching { json.decodeFromString<BackupArchive>(text) }
}

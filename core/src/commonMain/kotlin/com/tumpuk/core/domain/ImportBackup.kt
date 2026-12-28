package com.tumpuk.core.domain

import com.tumpuk.core.data.repository.CollectionRepository
import com.tumpuk.core.data.repository.ItemRepository
import com.tumpuk.core.data.repository.TagRepository
import com.tumpuk.core.data.storage.AttachmentStore
import com.tumpuk.core.data.storage.StoredFile
import com.tumpuk.core.model.Attachment
import com.tumpuk.core.model.BackupArchive
import com.tumpuk.core.model.BackupAttachment
import com.tumpuk.core.model.BackupError
import com.tumpuk.core.model.BackupResult
import com.tumpuk.core.model.Collection
import com.tumpuk.core.model.IdGenerator
import com.tumpuk.core.model.ImportMode
import com.tumpuk.core.model.Item
import com.tumpuk.core.model.Tag
import com.tumpuk.core.domain.BackupMapper.toDomain
import com.tumpuk.core.model.TimeSource

/**
 * Validates and applies a backup (BAK-002 / BAK-003).
 *
 * Strategy: validation happens entirely before any write, and the chosen [ImportMode] is explicit:
 *  * [ImportMode.REPLACE] clears existing content first (the UI must confirm this),
 *  * [ImportMode.MERGE] keeps existing rows and skips items whose id is already present.
 */
class ImportBackup(
  private val items: ItemRepository,
  private val tags: TagRepository,
  private val collections: CollectionRepository,
  private val store: AttachmentStore,
  private val ids: IdGenerator,
  private val time: TimeSource,
) {

  suspend fun invoke(
    archive: BackupArchive,
    attachmentBytes: Map<String, ByteArray>,
    mode: ImportMode,
  ): BackupResult {
    val validation = BackupValidator.validate(archive) { attachment ->
      attachmentBytes[attachment.archivePath]
    }
    if (validation is ValidationOutcome.Invalid) {
      return BackupResult.Failure(validation.error, validation.detail)
    }

    val existingItemIds = if (mode == ImportMode.MERGE) {
      items.list(com.tumpuk.core.model.ItemQuery(scope = com.tumpuk.core.model.ItemScope.ALL))
        .map { it.id }.toSet()
    } else {
      emptySet()
    }

    if (mode == ImportMode.REPLACE) {
      clearExisting()
    }

    val existingTags = tags.listAll().associateBy { it.id }
    val existingCollections = collections.listAll().associateBy { it.id }

    // Tags and collections first so item links resolve.
    for (tag in archive.tags) {
      if (existingTags.containsKey(tag.id)) continue
      runCatching { tags.importTag(BackupMapper.run { tag.toDomain() }) }
    }
    for (collection in archive.collections) {
      if (existingCollections.containsKey(collection.id)) continue
      runCatching { collections.importCollection(BackupMapper.run { collection.toDomain() }) }
    }

    var importedItems = 0
    var importedAttachments = 0

    for (backupItem in archive.items) {
      if (backupItem.id in existingItemIds) continue
      val itemAttachments = mutableListOf<Attachment>()
      for (attachment in archive.attachments.filter { it.itemId == backupItem.id }) {
        val bytes = attachmentBytes[attachment.archivePath]
        if (bytes == null) {
          return BackupResult.Failure(BackupError.ATTACHMENT_MISSING, attachment.archivePath)
        }
        val relativePath = store.pathFor(backupItem.id, attachment.id, extensionOf(attachment.fileName))
        val stored: StoredFile = store.write(relativePath, bytes)
        itemAttachments.add(
          Attachment(
            id = attachment.id,
            itemId = backupItem.id,
            fileName = attachment.fileName,
            mimeType = attachment.mimeType,
            localPath = stored.relativePath,
            sizeBytes = stored.sizeBytes,
            checksum = stored.checksum,
            createdAt = attachment.createdAt,
          ),
        )
        importedAttachments++
      }
      val item = BackupMapper.run { backupItem.toDomain(itemAttachments) }.copy(
        tags = archive.tags.filter { it.id in backupItem.tagIds }.map { tag -> BackupMapper.run { tag.toDomain() } },
        collectionIds = backupItem.collectionIds,
      )
      val inserted = runCatching { items.insert(item) }.getOrDefault(false)
      if (!inserted) {
        itemAttachments.forEach { store.delete(it.localPath) }
        return BackupResult.Failure(BackupError.IO_FAILURE, backupItem.id)
      }
      importedItems++
    }

    return BackupResult.Success(itemCount = importedItems, attachmentCount = importedAttachments)
  }

  private suspend fun clearExisting() {
    val existing = items.list(com.tumpuk.core.model.ItemQuery(scope = com.tumpuk.core.model.ItemScope.ALL))
    existing.forEach { item ->
      item.attachments.forEach { store.delete(it.localPath) }
    }
    items.deletePermanently(existing.map { it.id })
    tags.listAll().forEach { tags.delete(it.id) }
    collections.listAll().forEach { collections.delete(it.id) }
    store.deleteAllManaged()
  }

  private fun extensionOf(fileName: String): String {
    val dot = fileName.lastIndexOf('.')
    if (dot <= 0 || dot == fileName.lastIndex) return "bin"
    val ext = fileName.substring(dot + 1).lowercase()
    return if (ext.length in 1..8 && ext.all { it.isLetterOrDigit() }) ext else "bin"
  }
}
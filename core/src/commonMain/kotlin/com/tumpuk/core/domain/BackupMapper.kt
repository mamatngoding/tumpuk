package com.tumpuk.core.domain

import com.tumpuk.core.model.Attachment
import com.tumpuk.core.model.BackupArchive
import com.tumpuk.core.model.BackupAttachment
import com.tumpuk.core.model.BackupCollection
import com.tumpuk.core.model.BackupItem
import com.tumpuk.core.model.BackupManifest
import com.tumpuk.core.model.BackupTag
import com.tumpuk.core.model.Collection
import com.tumpuk.core.model.Item
import com.tumpuk.core.model.ItemType
import com.tumpuk.core.model.Tag

/** Converts domain models into the versioned, database-independent backup DTOs. */
object BackupMapper {

  fun toArchive(
    items: List<Item>,
    tags: List<Tag>,
    collections: List<Collection>,
    appVersion: String,
    exportedAt: Long,
  ): BackupArchive {
    val backupItems = items.map { it.toBackupItem() }
    val backupTags = tags.map { BackupTag(it.id, it.name, it.color, it.createdAt, it.updatedAt) }
    val backupCollections = collections.map {
      BackupCollection(it.id, it.name, it.description, it.createdAt, it.updatedAt)
    }
    val backupAttachments = items.flatMap { item ->
      item.attachments.map { it.toBackupAttachment(item.id) }
    }
    val draft = BackupArchive(
      manifest = BackupManifest(
        appVersion = appVersion,
        exportedAt = exportedAt,
        itemCount = backupItems.size,
        attachmentCount = backupAttachments.size,
        tagCount = backupTags.size,
        collectionCount = backupCollections.size,
        dataChecksum = "",
      ),
      items = backupItems,
      tags = backupTags,
      collections = backupCollections,
      attachments = backupAttachments,
    )
    val checksum = BackupValidator.computeDataChecksum(draft)
    return draft.copy(manifest = draft.manifest.copy(dataChecksum = checksum))
  }

  fun Item.toBackupItem(): BackupItem = BackupItem(
    id = id,
    type = type.name,
    title = title,
    content = content,
    url = url,
    isFavorite = isFavorite,
    createdAt = createdAt,
    updatedAt = updatedAt,
    archivedAt = archivedAt,
    deletedAt = deletedAt,
    contentHash = contentHash,
    sourceApp = sourceApp,
    tagIds = tags.map { it.id },
    collectionIds = collectionIds,
  )

  fun Attachment.toBackupAttachment(itemId: String): BackupAttachment = BackupAttachment(
    id = id,
    itemId = itemId,
    fileName = fileName,
    mimeType = mimeType,
    localPath = localPath,
    sizeBytes = sizeBytes,
    checksum = checksum,
    createdAt = createdAt,
    archivePath = "attachments/$id-" + safeArchiveName(fileName),
  )

  fun BackupItem.toDomain(attachments: List<Attachment>): Item = Item(
    id = id,
    type = ItemType.fromStorage(type) ?: ItemType.NOTE,
    title = title,
    content = content,
    url = url,
    isFavorite = isFavorite,
    createdAt = createdAt,
    updatedAt = updatedAt,
    archivedAt = archivedAt,
    deletedAt = deletedAt,
    contentHash = contentHash,
    sourceApp = sourceApp,
    attachments = attachments,
  )

  fun BackupTag.toDomain(): Tag = Tag(id, name, color, createdAt, updatedAt)

  fun BackupCollection.toDomain(): Collection = Collection(
    id = id,
    name = name,
    description = description,
    createdAt = createdAt,
    updatedAt = updatedAt,
  )

  /** Keeps only characters that are safe inside an archive entry name. */
  fun safeArchiveName(fileName: String): String {
    val cleaned = fileName.map { ch ->
      when {
        ch.isLetterOrDigit() || ch == '.' || ch == '-' || ch == '_' -> ch
        else -> '_'
      }
    }.joinToString("")
    val trimmed = cleaned.trim('.', '_')
    return if (trimmed.isEmpty()) "attachment" else trimmed.take(120)
  }
}
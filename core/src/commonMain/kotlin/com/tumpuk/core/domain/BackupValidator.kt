package com.tumpuk.core.domain

import com.tumpuk.core.model.BackupArchive
import com.tumpuk.core.model.BackupAttachment
import com.tumpuk.core.model.BackupError
import com.tumpuk.core.model.BackupItem
import com.tumpuk.core.model.BackupManifest
import com.tumpuk.core.model.ItemType
import com.tumpuk.core.model.UrlNormalizer

/** Result of validating an archive before any live data is touched. */
sealed interface ValidationOutcome {
  data class Valid(val archive: BackupArchive, val dataChecksum: String) : ValidationOutcome
  data class Invalid(val error: BackupError, val detail: String? = null) : ValidationOutcome
}

/**
 * Pure validation of a parsed [BackupArchive]. Implements BAK-002: nothing is imported unless the
 * structure, manifest, item types, references, sizes and checksums all agree.
 */
object BackupValidator {

  /** Files above this are rejected before being read into memory. */
  const val MAX_ATTACHMENT_BYTES = 50L * 1024 * 1024
  const val MAX_ITEMS = 100_000

  fun validate(archive: BackupArchive, attachmentBytes: (BackupAttachment) -> ByteArray?): ValidationOutcome {
    val manifest = archive.manifest
    if (manifest.format != BackupManifest.FORMAT_NAME) {
      return ValidationOutcome.Invalid(BackupError.UNSUPPORTED_FORMAT, manifest.format)
    }
    if (manifest.formatVersion != BackupManifest.FORMAT_VERSION) {
      return ValidationOutcome.Invalid(BackupError.UNSUPPORTED_VERSION, manifest.formatVersion.toString())
    }
    if (archive.items.size > MAX_ITEMS) {
      return ValidationOutcome.Invalid(BackupError.FILE_TOO_LARGE)
    }
    if (archive.items.size != manifest.itemCount ||
      archive.attachments.size != manifest.attachmentCount ||
      archive.tags.size != manifest.tagCount ||
      archive.collections.size != manifest.collectionCount
    ) {
      return ValidationOutcome.Invalid(BackupError.CORRUPT_DATA, "manifest counts do not match content")
    }

    val itemIds = HashSet<String>(archive.items.size)
    for (item in archive.items) {
      if (!validateItem(item, itemIds)) {
        return ValidationOutcome.Invalid(BackupError.INVALID_ITEM, item.id)
      }
    }

    val tagIds = HashSet<String>(archive.tags.size)
    for (tag in archive.tags) {
      if (tag.id.isBlank() || tag.name.isBlank() || !tagIds.add(tag.id)) {
        return ValidationOutcome.Invalid(BackupError.INVALID_TAG, tag.id)
      }
    }
    val collectionIds = HashSet<String>(archive.collections.size)
    for (collection in archive.collections) {
      if (collection.id.isBlank() || collection.name.isBlank() || !collectionIds.add(collection.id)) {
        return ValidationOutcome.Invalid(BackupError.INVALID_COLLECTION, collection.id)
      }
    }
    for (item in archive.items) {
      if (item.tagIds.any { it !in tagIds }) {
        return ValidationOutcome.Invalid(BackupError.INVALID_ITEM, "unknown tag on ${item.id}")
      }
      if (item.collectionIds.any { it !in collectionIds }) {
        return ValidationOutcome.Invalid(BackupError.INVALID_ITEM, "unknown collection on ${item.id}")
      }
    }

    val attachmentIds = HashSet<String>(archive.attachments.size)
    for (attachment in archive.attachments) {
      if (!validateAttachment(attachment, itemIds, attachmentIds)) {
        return ValidationOutcome.Invalid(BackupError.INVALID_ATTACHMENT, attachment.id)
      }
      val bytes = attachmentBytes(attachment)
        ?: return ValidationOutcome.Invalid(BackupError.ATTACHMENT_MISSING, attachment.archivePath)
      if (bytes.size.toLong() > MAX_ATTACHMENT_BYTES) {
        return ValidationOutcome.Invalid(BackupError.FILE_TOO_LARGE, attachment.archivePath)
      }
      if (Sha256.hashHex(bytes) != attachment.checksum) {
        return ValidationOutcome.Invalid(BackupError.ATTACHMENT_CHECKSUM_MISMATCH, attachment.archivePath)
      }
    }

    val checksum = computeDataChecksum(archive)
    if (checksum != manifest.dataChecksum) {
      return ValidationOutcome.Invalid(BackupError.CHECKSUM_MISMATCH)
    }
    return ValidationOutcome.Valid(archive, checksum)
  }

  private fun validateItem(item: BackupItem, seen: MutableSet<String>): Boolean {
    if (item.id.isBlank() || !seen.add(item.id)) return false
    if (ItemType.fromStorage(item.type) == null) return false
    if (item.createdAt <= 0 || item.updatedAt < item.createdAt) return false
    if (item.deletedAt != null && item.archivedAt != null) return false
    if (item.url != null && UrlNormalizer.normalizeOrNull(item.url) == null) return false
    if (item.tagIds.size != item.tagIds.distinct().size) return false
    if (item.collectionIds.size != item.collectionIds.distinct().size) return false
    if (item.title.length > MAX_TITLE && item.title.isNotEmpty()) return false
    return true
  }

  private fun validateAttachment(attachment: BackupAttachment, itemIds: Set<String>, seen: MutableSet<String>): Boolean {
    if (attachment.id.isBlank() || !seen.add(attachment.id)) return false
    if (attachment.itemId !in itemIds) return false
    if (attachment.fileName.isBlank() || attachment.mimeType.isBlank()) return false
    if (attachment.sizeBytes < 0 || attachment.sizeBytes > MAX_ATTACHMENT_BYTES) return false
    if (attachment.checksum.length != 64) return false
    // Reject traversal or absolute paths coming from an archive.
    if (!isSafeRelativePath(attachment.localPath)) return false
    if (!isSafeRelativePath(attachment.archivePath)) return false
    return true
  }

  /** Accepts only a normalized relative path with no `..`, drive letter, or leading slash. */
  fun isSafeRelativePath(path: String): Boolean {
    if (path.isBlank() || path.startsWith("/") || path.startsWith("\\")) return false
    if (path.contains("://") || path.contains(":\\")) return false
    if (path.contains('\u0000')) return false
    val segments = path.split('/')
    if (segments.any { it.isEmpty() || it == "." || it == ".." }) return false
    return true
  }

  /** Deterministic checksum of the archive data, excluding the manifest itself. */
  fun computeDataChecksum(archive: BackupArchive): String {
    val builder = StringBuilder()
    builder.append("v").append(BackupManifest.FORMAT_VERSION).append('\n')
    archive.tags.sortedBy { it.id }.forEach { tag ->
      builder.append("T|").append(tag.id).append('|').append(tag.name).append('|')
        .append(tag.color ?: "").append('|').append(tag.createdAt).append('|').append(tag.updatedAt).append('\n')
    }
    archive.collections.sortedBy { it.id }.forEach { collection ->
      builder.append("C|").append(collection.id).append('|').append(collection.name).append('|')
        .append(collection.description ?: "").append('|').append(collection.createdAt).append('|')
        .append(collection.updatedAt).append('\n')
    }
    archive.items.sortedBy { it.id }.forEach { item ->
      builder.append("I|").append(item.id).append('|').append(item.type).append('|').append(item.title)
        .append('|').append(item.content ?: "").append('|').append(item.url ?: "").append('|')
        .append(item.isFavorite).append('|').append(item.createdAt).append('|').append(item.updatedAt)
        .append('|').append(item.archivedAt ?: "").append('|').append(item.deletedAt ?: "").append('|')
        .append(item.contentHash ?: "").append('|').append(item.sourceApp ?: "").append('|')
        .append(item.tagIds.sorted().joinToString(",")).append('|')
        .append(item.collectionIds.sorted().joinToString(",")).append('\n')
    }
    archive.attachments.sortedBy { it.id }.forEach { attachment ->
      builder.append("A|").append(attachment.id).append('|').append(attachment.itemId).append('|')
        .append(attachment.fileName).append('|').append(attachment.mimeType).append('|')
        .append(attachment.localPath).append('|').append(attachment.sizeBytes).append('|')
        .append(attachment.checksum).append('|').append(attachment.createdAt).append('|')
        .append(attachment.archivePath).append('\n')
    }
    return Sha256.hashHex(builder.toString())
  }

  private const val MAX_TITLE = 2_000
}

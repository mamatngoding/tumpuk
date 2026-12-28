package com.tumpuk.core.model

import kotlinx.serialization.Serializable

/**
 * Versioned, database-independent backup format (BAK-001/BAK-002).
 *
 * The format is intentionally separate from Room entities: the schema can change without breaking
 * old archives, and the importer validates every field before touching live data.
 */
@Serializable
data class BackupManifest(
  val format: String = FORMAT_NAME,
  val formatVersion: Int = FORMAT_VERSION,
  val appVersion: String,
  val exportedAt: Long,
  val itemCount: Int,
  val attachmentCount: Int,
  val tagCount: Int,
  val collectionCount: Int,
  /** SHA-256 over the canonical JSON of [BackupArchive.items] and related data, excluding attachments. */
  val dataChecksum: String,
) {
  companion object {
    const val FORMAT_NAME = "tumpuk-backup"
    const val FORMAT_VERSION = 1
  }
}

@Serializable
data class BackupArchive(
  val manifest: BackupManifest,
  val items: List<BackupItem>,
  val tags: List<BackupTag>,
  val collections: List<BackupCollection>,
  val attachments: List<BackupAttachment>,
)

@Serializable
data class BackupItem(
  val id: String,
  val type: String,
  val title: String,
  val content: String? = null,
  val url: String? = null,
  val isFavorite: Boolean = false,
  val createdAt: Long,
  val updatedAt: Long,
  val archivedAt: Long? = null,
  val deletedAt: Long? = null,
  val contentHash: String? = null,
  val sourceApp: String? = null,
  val tagIds: List<String> = emptyList(),
  val collectionIds: List<String> = emptyList(),
)

@Serializable
data class BackupTag(
  val id: String,
  val name: String,
  val color: Long? = null,
  val createdAt: Long,
  val updatedAt: Long,
)

@Serializable
data class BackupCollection(
  val id: String,
  val name: String,
  val description: String? = null,
  val createdAt: Long,
  val updatedAt: Long,
)

@Serializable
data class BackupAttachment(
  val id: String,
  val itemId: String,
  val fileName: String,
  val mimeType: String,
  val localPath: String,
  val sizeBytes: Long,
  val checksum: String,
  val createdAt: Long,
  /** File name inside the archive's `attachments/` directory. */
  val archivePath: String,
)

/** How an import treats data that is already present. */
enum class ImportMode { REPLACE, MERGE }

/** Validation failures. Every case maps to a user-visible explanation. */
enum class BackupError {
  NOT_AN_ARCHIVE,
  UNSUPPORTED_FORMAT,
  UNSUPPORTED_VERSION,
  CORRUPT_DATA,
  CHECKSUM_MISMATCH,
  INVALID_ITEM,
  INVALID_TAG,
  INVALID_COLLECTION,
  INVALID_ATTACHMENT,
  ATTACHMENT_MISSING,
  ATTACHMENT_CHECKSUM_MISMATCH,
  UNSUPPORTED_ITEM_TYPE,
  FILE_TOO_LARGE,
  IO_FAILURE,
}

sealed interface BackupResult {
  data class Success(val itemCount: Int, val attachmentCount: Int) : BackupResult
  data class Failure(val error: BackupError, val detail: String? = null) : BackupResult
}

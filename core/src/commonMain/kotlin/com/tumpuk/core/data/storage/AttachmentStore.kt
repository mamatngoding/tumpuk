package com.tumpuk.core.data.storage

import com.tumpuk.core.model.Attachment

/**
 * File storage for attachments. Implementations must keep every path under an app-controlled root
 * and must never accept an absolute path from an external app (AGENT.md section 6).
 */
interface AttachmentStore {

  /** Where a staged file lives before it is attached to an item. */
  suspend fun stagingDirectory(): String

  /**
   * Writes [bytes] as the attachment for [attachmentLocalPath] and returns the stored size and
   * checksum. Implementations stream to disk; they must not buffer unbounded input in memory.
   */
  suspend fun write(relativePath: String, bytes: ByteArray): StoredFile

  /** Copies a platform file into app-private storage and returns the verified stored metadata. */
  suspend fun importFile(draft: AttachmentDraft): StoredFile

  suspend fun read(relativePath: String): ByteArray?
  suspend fun delete(relativePath: String): Boolean
  suspend fun exists(relativePath: String): Boolean
  suspend fun totalManagedBytes(): Long
  suspend fun deleteAllManaged()
  suspend fun listManagedPaths(): List<String>

  /** Resolves an app-relative path to an absolute path for platform display (never for storage). */
  fun absolutePath(relativePath: String): String

  /** Builds the canonical relative path for a new attachment. */
  fun pathFor(itemId: String, attachmentId: String, extension: String): String
}

data class StoredFile(val relativePath: String, val sizeBytes: Long, val checksum: String)

/** Incoming attachment data, before it is copied into managed storage. */
data class AttachmentDraft(
  val fileName: String,
  val mimeType: String,
  val sizeBytes: Long?,
  /** Platform-specific handle: an Android content URI string, or an absolute path on JVM. */
  val sourceRef: String,
)


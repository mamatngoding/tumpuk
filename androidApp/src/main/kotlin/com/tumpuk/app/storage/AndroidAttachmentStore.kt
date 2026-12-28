package com.tumpuk.app.storage

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tumpuk.core.data.storage.AttachmentDraft
import com.tumpuk.core.data.storage.AttachmentStore
import com.tumpuk.core.data.storage.StoredFile
import com.tumpuk.core.domain.Sha256
import java.io.File
import java.io.IOException

/**
 * Attachment storage rooted at `filesDir/attachments`.
 *
 * Every path handed in is treated as untrusted: it is normalized, then rejected unless it stays
 * inside the managed root. Incoming `content://` URIs are copied while the grant is still valid.
 */
class AndroidAttachmentStore(
  context: Context,
  private val maxBytes: Long = DEFAULT_MAX_BYTES,
) : AttachmentStore {

  private val appContext = context.applicationContext
  private val root: File = File(appContext.filesDir, ROOT_DIR).apply { mkdirs() }

  override suspend fun stagingDirectory(): String = STAGING_DIR

  override suspend fun write(relativePath: String, bytes: ByteArray): StoredFile {
    val file = resolveSafely(relativePath)
    file.parentFile?.mkdirs()
    file.writeBytes(bytes)
    return StoredFile(
      relativePath = relativize(file),
      sizeBytes = bytes.size.toLong(),
      checksum = Sha256.hashHex(bytes),
    )
  }

  override suspend fun importFile(draft: AttachmentDraft): StoredFile {
    val uri = Uri.parse(draft.sourceRef)
    val resolver = appContext.contentResolver
    val displayName = draft.fileName.ifBlank { queryDisplayName(uri) ?: "attachment" }
    val mimeType = draft.mimeType.ifBlank { resolver.getType(uri) ?: "application/octet-stream" }
    val declaredSize = draft.sizeBytes

    val target = resolveSafely(pathFor(STAGED_ITEM, newStagedName(), extensionFor(displayName)))
    target.parentFile?.mkdirs()

    var total = 0L
    val digestBytes = java.io.ByteArrayOutputStream()
    resolver.openInputStream(uri)?.use { input ->
      target.outputStream().use { output ->
        val buffer = ByteArray(DEFAULT_BUFFER)
        while (true) {
          val read = input.read(buffer)
          if (read <= 0) break
          total += read
          if (total > maxBytes) {
            target.delete()
            throw IOException("Attachment exceeds the $maxBytes byte limit")
          }
          output.write(buffer, 0, read)
          digestBytes.write(buffer, 0, read)
        }
      }
    } ?: throw IOException("Could not open the shared file")

    if (declaredSize != null && declaredSize >= 0 && declaredSize != total) {
      // The provider lied or the file changed under us; keep the bytes we actually verified.
      target.delete()
      throw IOException("Shared file size did not match its metadata")
    }

    return StoredFile(
      relativePath = relativize(target),
      sizeBytes = total,
      checksum = Sha256.hashHex(digestBytes.toByteArray()),
    )
  }

  override suspend fun read(relativePath: String): ByteArray? {
    val file = runCatching { resolveSafely(relativePath) }.getOrNull() ?: return null
    return if (file.isFile) file.readBytes() else null
  }

  override suspend fun delete(relativePath: String): Boolean {
    val file = runCatching { resolveSafely(relativePath) }.getOrNull() ?: return false
    return file.isFile && file.delete()
  }

  override suspend fun exists(relativePath: String): Boolean {
    val file = runCatching { resolveSafely(relativePath) }.getOrNull() ?: return false
    return file.isFile
  }

  override suspend fun totalManagedBytes(): Long =
    root.walkTopDown().filter { it.isFile }.sumOf { it.length() }

  override suspend fun deleteAllManaged() {
    root.listFiles()?.forEach { child -> child.deleteRecursively() }
  }

  override suspend fun listManagedPaths(): List<String> =
    root.walkTopDown()
      .filter { it.isFile }
      .map { relativize(it) }
      .toList()

  override fun absolutePath(relativePath: String): String =
    runCatching { resolveSafely(relativePath).absolutePath }.getOrDefault("")

  override fun pathFor(itemId: String, attachmentId: String, extension: String): String {
    val safeItem = sanitizeSegment(itemId)
    val safeAttachment = sanitizeSegment(attachmentId)
    val suffix = extension.lowercase().filter { it.isLetterOrDigit() }.take(8).ifEmpty { "bin" }
    return "$ROOT_DIR/$safeItem/$safeAttachment.$suffix"
  }

  private fun newStagedName(): String = "staged-${System.currentTimeMillis()}"

  /** Resolves [relativePath] and guarantees the result stays inside [root]. */
  private fun resolveSafely(relativePath: String): File {
    if (relativePath.isBlank()) throw IOException("Empty attachment path")
    if (relativePath.startsWith("/") || relativePath.contains("..")) {
      throw IOException("Refusing an unsafe attachment path")
    }
    val file = File(appContext.filesDir, relativePath).canonicalFile
    val rootCanonical = root.canonicalFile
    if (!file.path.startsWith(rootCanonical.path + File.separator)) {
      throw IOException("Attachment path escaped the managed root")
    }
    return file
  }

  private fun relativize(file: File): String {
    val base = appContext.filesDir.canonicalFile
    return file.canonicalFile.relativeTo(base).path.replace(File.separatorChar, '/')
  }

  private fun queryDisplayName(uri: Uri): String? {
    if (uri.scheme == "file") return uri.lastPathSegment
    return runCatching {
      appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
  }

  private fun extensionFor(fileName: String): String {
    val dot = fileName.lastIndexOf('.')
    if (dot <= 0 || dot == fileName.lastIndex) return "bin"
    return fileName.substring(dot + 1).lowercase()
  }

  private fun sanitizeSegment(value: String): String {
    val cleaned = value.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
    return cleaned.ifEmpty { "item" }.take(64)
  }

  companion object {
    const val ROOT_DIR = "attachments"
    const val STAGING_DIR = "attachments/staging"
    const val DEFAULT_MAX_BYTES = 25L * 1024 * 1024
    private const val STAGED_ITEM = "staging"
    private const val DEFAULT_BUFFER = 8 * 1024
  }
}

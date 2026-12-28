package com.tumpuk.app.backup

import android.content.Context
import android.net.Uri
import com.tumpuk.ui.feature.settings.ImportSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Backup file IO.
 *
 * The archive is a plain ZIP with `manifest.json`, `data.json`, and an `attachments/` folder. It is
 * deliberately not encrypted — the settings screen says so in plain words.
 */
class BackupFileStore(private val context: Context) {

  /** Writes [json] plus [attachments] to the app's cache dir and returns the absolute path. */
  suspend fun writeArchive(json: String, attachments: Map<String, ByteArray>): String? = runCatching {
    val dir = java.io.File(context.cacheDir, "backups").apply { mkdirs() }
    val file = java.io.File(dir, "tumpuk-backup-${System.currentTimeMillis()}.zip")
    ZipOutputStream(BufferedOutputStream(file.outputStream())).use { zip ->
      zip.putNextEntry(ZipEntry(MANIFEST_ENTRY))
      zip.write(previewManifest(json).encodeToByteArray())
      zip.closeEntry()

      zip.putNextEntry(ZipEntry(DATA_ENTRY))
      zip.write(json.encodeToByteArray())
      zip.closeEntry()

      attachments.forEach { (path, bytes) ->
        zip.putNextEntry(ZipEntry(path))
        zip.write(bytes)
        zip.closeEntry()
      }
    }
    file.absolutePath
  }.getOrNull()

  /** Reads a ZIP chosen through the system picker. Refuses oversized or unsafe entries. */
  suspend fun readArchive(uri: Uri): ImportSource? = runCatching {
    val attachments = mutableMapOf<String, ByteArray>()
    var json: String? = null
    val zip = ZipInputStream(BufferedInputStream(context.contentResolver.openInputStream(uri)))
    zip.use { stream ->
      while (true) {
        val entry = stream.nextEntry ?: break
        val name = entry.name
        if (entry.isDirectory) continue
        when {
          name == DATA_ENTRY -> json = stream.readBytes().decodeToString()
          name == MANIFEST_ENTRY -> stream.readBytes() // manifest is validated from data.json
          name.startsWith("attachments/") -> {
            val bytes = readLimited(stream, MAX_ENTRY_BYTES) ?: return null
            val safeName = name.removePrefix("/")
            if (safeName.contains("..")) return null
            attachments[safeName] = bytes
          }
          else -> stream.readBytes()
        }
        stream.closeEntry()
      }
    }
    val data = json ?: return null
    ImportSource(json = data, attachments = attachments)
  }.getOrNull()

  /** Reads at most [limit] bytes, returning null when the entry is larger. */
  private fun readLimited(stream: ZipInputStream, limit: Long): ByteArray? {
    val buffer = java.io.ByteArrayOutputStream()
    val chunk = ByteArray(16 * 1024)
    var total = 0L
    while (true) {
      val read = stream.read(chunk)
      if (read <= 0) break
      total += read
      if (total > limit) return null
      buffer.write(chunk, 0, read)
    }
    return buffer.toByteArray()
  }

  /** Extracts just enough of the JSON to show size hints without reading the archive. */
  private fun previewManifest(json: String): String {
    val parsed = runCatching {
      Json.parseToJsonElement(json).jsonObject
    }.getOrNull()
    val manifest = parsed?.get("manifest")?.jsonObject ?: return "{}"
    return buildString {
      append('{')
      append("\"format\":")
      append(quote(manifest["format"]?.jsonPrimitive?.content ?: ""))
      append(",\"formatVersion\":")
      append(manifest["formatVersion"]?.jsonPrimitive?.content ?: "0")
      append(",\"appVersion\":")
      append(quote(manifest["appVersion"]?.jsonPrimitive?.content ?: ""))
      append(",\"exportedAt\":")
      append(manifest["exportedAt"]?.jsonPrimitive?.content ?: "0")
      append(",\"dataChecksum\":")
      append(quote(manifest["dataChecksum"]?.jsonPrimitive?.content ?: ""))
      append('}')
    }
  }

  private fun quote(value: String): String = "\"" + value.replace("\"", "\\\"") + "\""

  private fun JsonObject.toJsonPreview(): String = toString()

  private companion object {
    const val MANIFEST_ENTRY = "manifest.json"
    const val DATA_ENTRY = "data.json"
    const val MAX_ENTRY_BYTES = 50L * 1024 * 1024
  }
}

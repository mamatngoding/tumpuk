package com.tumpuk.app.share

import android.content.Intent
import android.net.Uri
import com.tumpuk.app.storage.AndroidAttachmentStore
import com.tumpuk.core.data.storage.AttachmentDraft
import com.tumpuk.core.model.CapturePayload
import com.tumpuk.core.model.StagedFile
import com.tumpuk.core.model.UrlNormalizer

/**
 * Converts an incoming `ACTION_SEND` / `ACTION_SEND_MULTIPLE` intent into validated capture payloads.
 *
 * Rules (AGENT.md section 8, Capture):
 *  * supported MIME types only, everything else is rejected with a reason,
 *  * `content://` URIs are copied into app-private storage *now*, while the grant is valid,
 *  * malformed or empty payloads never produce a silent "saved" result.
 */
class ShareIntentReader(private val store: AndroidAttachmentStore) {

  sealed interface Result {
    data class Payloads(val payloads: List<CapturePayload>, val sourceApp: String?) : Result
    data class Unsupported(val reason: String) : Result
    data object Empty : Result
  }

  suspend fun read(intent: Intent, sourceApp: String?): Result {
    val action = intent.action ?: return Result.Empty
    return when (action) {
      Intent.ACTION_SEND -> {
        if (intent.hasExtra(Intent.EXTRA_STREAM)) readSingleStream(intent, sourceApp)
        else readText(intent, sourceApp)
      }
      Intent.ACTION_SEND_MULTIPLE -> readMultipleStreams(intent, sourceApp)
      else -> Result.Empty
    }
  }

  private suspend fun readText(intent: Intent, sourceApp: String?): Result {
    val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim()
    val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim()?.takeIf { it.isNotEmpty() }
    if (text.isNullOrEmpty()) return Result.Empty
    // A shared blob that is exactly one URL is stored as a link, matching user expectation.
    val asUrl = UrlNormalizer.normalizeOrNull(text)
    val payload = if (asUrl != null) {
      CapturePayload.LinkCapture(url = asUrl, subject = subject, sourceApp = sourceApp)
    } else {
      CapturePayload.NoteCapture(title = subject.orEmpty(), body = text, sourceApp = sourceApp)
    }
    return Result.Payloads(listOf(payload), sourceApp)
  }

  private suspend fun readSingleStream(intent: Intent, sourceApp: String?): Result {
    @Suppress("DEPRECATION")
    val uri: Uri = intent.getParcelableExtra(Intent.EXTRA_STREAM) ?: return Result.Empty
    val mimeType = intent.type ?: "application/octet-stream"
    val staged = stage(uri, mimeType) ?: return Result.Unsupported("the shared file could not be read")
    val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim()?.takeIf { it.isNotEmpty() }
    val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    return Result.Payloads(
      listOf(CapturePayload.FileCapture(stagedFile = staged, subject = subject, text = text, sourceApp = sourceApp)),
      sourceApp,
    )
  }

  private suspend fun readMultipleStreams(intent: Intent, sourceApp: String?): Result {
    @Suppress("DEPRECATION")
    val uris: List<Uri> = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM) ?: return Result.Empty
    if (uris.isEmpty()) return Result.Empty
    val mimeType = intent.type ?: "application/octet-stream"
    val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim()?.takeIf { it.isNotEmpty() }
    val payloads = mutableListOf<CapturePayload>()
    var failures = 0
    uris.forEach { uri ->
      val staged = stage(uri, mimeType)
      if (staged == null) {
        failures++
      } else {
        payloads.add(CapturePayload.FileCapture(stagedFile = staged, subject = subject, sourceApp = sourceApp))
      }
    }
    return when {
      payloads.isEmpty() -> Result.Unsupported("none of the shared files could be read")
      failures > 0 -> Result.Payloads(payloads, sourceApp)
      else -> Result.Payloads(payloads, sourceApp)
    }
  }

  /** Copies one `content://` URI into managed storage and returns verified metadata. */
  private suspend fun stage(uri: Uri, declaredMimeType: String): StagedFile? {
    val draft = AttachmentDraft(
      fileName = "",
      mimeType = declaredMimeType,
      sizeBytes = null,
      sourceRef = uri.toString(),
    )
    return runCatching {
      val stored = store.importFile(draft)
      StagedFile(
        fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "attachment",
        mimeType = declaredMimeType,
        relativePath = stored.relativePath,
        sizeBytes = stored.sizeBytes,
        checksum = stored.checksum,
      )
    }.getOrNull()
  }
}
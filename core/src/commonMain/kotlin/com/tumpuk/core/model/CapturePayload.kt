package com.tumpuk.core.model

/**
 * A validated, platform-independent capture request. Android's Intent extras and content URIs are
 * converted into this shape before any persistence happens (see AGENT.md section 8, Capture).
 */
sealed interface CapturePayload {

  /**
   * A note written inside Tumpuk, or text shared from another app.
   *
   * There is exactly one user-facing shape: title, optional link, text. The stored [ItemType] is
   * derived from what is filled in ([ItemType.derive]) — the user never picks a "mode".
   */
  data class NoteCapture(
    val title: String,
    val body: String,
    val url: String? = null,
    val sourceApp: String? = null,
  ) : CapturePayload

  /** A URL shared with nothing else; stored as a link. */
  data class LinkCapture(
    val url: String,
    val subject: String? = null,
    val text: String? = null,
    val sourceApp: String? = null,
  ) : CapturePayload

  /**
   * A file already copied into app-private storage. The platform layer owns the copy; the domain
   * only sees a valid, verified [stagedFile].
   */
  data class FileCapture(
    val stagedFile: StagedFile,
    val subject: String? = null,
    val text: String? = null,
    val sourceApp: String? = null,
  ) : CapturePayload
}

/** A file that has already been copied out of a `content://` URI into app-private storage. */
data class StagedFile(
  val fileName: String,
  val mimeType: String,
  val relativePath: String,
  val sizeBytes: Long,
  val checksum: String,
)

/** Result of a capture attempt. Failures are explicit; nothing ever reports a fake success. */
sealed interface CaptureResult {
  data class Saved(val item: Item, val deduplicated: Boolean = false) : CaptureResult
  data class Rejected(val reason: CaptureRejection) : CaptureResult
}

enum class CaptureRejection {
  EMPTY_PAYLOAD,
  UNSUPPORTED_TYPE,
  INVALID_URL,
  FILE_UNAVAILABLE,
  FILE_TOO_LARGE,
  STORAGE_UNAVAILABLE,
  UNKNOWN,
}

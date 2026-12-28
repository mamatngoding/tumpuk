package com.tumpuk.ui.feature.settings

import androidx.compose.runtime.staticCompositionLocalOf
import com.tumpuk.core.data.settings.AppSettings

/**
 * Settings snapshot available to the whole composition. The host collects the settings flow once and
 * provides it here, so screens don't each open their own subscription.
 */
val LocalAppSettings = staticCompositionLocalOf { AppSettings() }

/** Platform hooks the shared UI needs. Android supplies an implementation; other targets can stub it. */
interface PlatformActions {
  fun openUrl(url: String)
  fun shareText(text: String, subject: String?)
  fun copyToClipboard(text: String)

  /**
   * Opens the system file picker and returns one draft per picked file (empty when the user
   * cancels). Must be called from the main thread; the platform impl suspends until the picker
   * returns. Files stay where they are — the domain copies them into managed storage.
   */
  suspend fun pickFiles(): List<com.tumpuk.core.data.storage.AttachmentDraft>

  /**
   * Decodes a managed image (by its app-relative path) into a small bitmap for inline preview, or
   * null when the file is missing or not decodable. Implementations must downsample: an attachment
   * can be a 20 MB photo.
   */
  fun loadImagePreview(relativePath: String): androidx.compose.ui.graphics.ImageBitmap?

  /**
   * Fetches the latest published release metadata (GitHub "latest release" JSON) or null when
   * offline / rate limited. Must run off the main thread; the caller parses it with
   * [com.tumpuk.core.domain.UpdateCheckParser].
   */
  suspend fun fetchLatestRelease(): String?

  /** Opens the system share sheet with a managed file (by app-relative path). */
  fun shareFile(relativePath: String, mimeType: String, title: String)

  /** Opens a managed file in whatever external app handles its MIME type. */
  fun openFile(relativePath: String, mimeType: String)

  /** Byte-size limit for a single attachment, enforced by the platform copy step too. */
  val maxAttachmentBytes: Long

  companion object {
    val Noop = object : PlatformActions {
      override fun openUrl(url: String) = Unit
      override fun shareText(text: String, subject: String?) = Unit
      override fun copyToClipboard(text: String) = Unit
      override suspend fun pickFiles(): List<com.tumpuk.core.data.storage.AttachmentDraft> = emptyList()
      override fun loadImagePreview(relativePath: String): androidx.compose.ui.graphics.ImageBitmap? = null
      override suspend fun fetchLatestRelease(): String? = null
      override fun shareFile(relativePath: String, mimeType: String, title: String) = Unit
      override fun openFile(relativePath: String, mimeType: String) = Unit
      override val maxAttachmentBytes: Long = 50L * 1024 * 1024
    }
  }
}

val LocalPlatformActions = staticCompositionLocalOf<PlatformActions> { PlatformActions.Noop }
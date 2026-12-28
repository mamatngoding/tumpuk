package com.tumpuk.app

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.tumpuk.app.share.ShareIntentReader
import com.tumpuk.core.data.storage.AttachmentDraft
import com.tumpuk.ui.app.TumpukApp
import com.tumpuk.ui.designsystem.TumpukTheme
import com.tumpuk.ui.feature.settings.ImportSource
import com.tumpuk.ui.feature.settings.LocalPlatformActions
import com.tumpuk.ui.feature.settings.PlatformActions
import kotlinx.coroutines.launch

/**
 * Single activity host.
 *
 * It owns the Android-specific pieces the shared UI cannot: share-intent intake, the file picker
 * for backup import/export, and the system share/clipboard helpers.
 */
class MainActivity : ComponentActivity() {

  private var pendingImport: ((ImportSource?) -> Unit)? = null
  private var pendingExportPath: String? = null
  private var pendingFilePick: ((List<AttachmentDraft>) -> Unit)? = null

  /**
   * Multi-file picker. `OpenMultipleDocuments` keeps the read grant alive for the picked URIs long
   * enough for the domain to copy them; the drafts carry the URI plus the display name and MIME type
   * so the editor can show a real filename.
   */
  private val filePicker = registerForActivityResult(
    androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments(),
  ) { uris ->
    val callback = pendingFilePick
    pendingFilePick = null
    if (uris.isNullOrEmpty()) {
      callback?.invoke(emptyList())
      return@registerForActivityResult
    }
    val drafts = uris.map { uri ->
      AttachmentDraft(
        fileName = queryName(uri) ?: uri.lastPathSegment?.substringAfterLast('/') ?: "attachment",
        mimeType = contentResolver.getType(uri) ?: "application/octet-stream",
        sizeBytes = querySize(uri),
        sourceRef = uri.toString(),
      )
    }
    callback?.invoke(drafts)
  }

  private val importPicker = registerForActivityResult(
    androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
  ) { uri ->
    val callback = pendingImport
    pendingImport = null
    if (uri == null) {
      callback?.invoke(null)
      return@registerForActivityResult
    }
    lifecycleScope.launch {
      callback?.invoke(app.backupFileStore.readArchive(uri))
    }
  }

  private val exportLauncher = registerForActivityResult(
    androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip"),
  ) { uri ->
    val path = pendingExportPath
    pendingExportPath = null
    if (uri == null || path == null) return@registerForActivityResult
    lifecycleScope.launch {
      runCatching {
        contentResolver.openOutputStream(uri)?.use { output ->
          java.io.File(path).inputStream().use { input -> input.copyTo(output) }
        }
      }
    }
  }

  private val app: TumpukApplication get() = TumpukApplication.from(this)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    handleShareIntent(intent)

    setContent {
      val settings by app.container.settings.settings.collectAsStateWithLifecycle(
        initialValue = com.tumpuk.core.data.settings.AppSettings(),
      )
      CompositionLocalProvider(LocalPlatformActions provides platformActions()) {
        TumpukTheme(themeMode = settings.themeMode, dynamicColor = settings.dynamicColor) {
          TumpukApp(
            container = app.container,
            shareIntake = app.shareIntake,
            writeExport = { json, attachments ->
              val path = app.backupFileStore.writeArchive(json, attachments)
              if (path != null) {
                pendingExportPath = path
                runOnUiThread { runCatching { exportLauncher.launch("tumpuk-backup.zip") } }
              }
              path
            },
            readImport = { readImportFromPicker() },
            startOnOnboarding = !settings.onboardingCompleted,
          )
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleShareIntent(intent)
  }

  /** Reads a share intent and hands validated payloads to the shared intake. */
  private fun handleShareIntent(intent: Intent?) {
    if (intent == null) return
    val action = intent.action ?: return
    if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) return

    val sourceApp = intent.`package`?.let { pkg ->
      runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
      }.getOrNull()
    }

    lifecycleScope.launch {
      when (val result = app.shareIntentReader.read(intent, sourceApp)) {
        is ShareIntentReader.Result.Payloads -> app.shareIntake.submitAll(result.payloads)
        is ShareIntentReader.Result.Unsupported -> app.shareIntake.reportUnsupported()
        ShareIntentReader.Result.Empty -> Unit
      }
    }
  }

  /** Suspends until the user picks a file, then returns the parsed archive (or null). */
  private suspend fun readImportFromPicker(): ImportSource? =
    kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
      pendingImport = { source -> continuation.resumeWith(Result.success(source)) }
      runCatching { importPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
        .onFailure {
          pendingImport = null
          continuation.resumeWith(Result.success(null))
        }
    }

  private fun platformActions(): PlatformActions = object : PlatformActions {
    override fun openUrl(url: String) {
      runCatching {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
      }
    }

    override fun shareText(text: String, subject: String?) {
      val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
        subject?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
      }
      runCatching { startActivity(Intent.createChooser(send, null)) }
    }

    override fun copyToClipboard(text: String) {
      val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
      clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Tumpuk", text))
    }

    override suspend fun pickFiles(): List<AttachmentDraft> =
      kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
        pendingFilePick = { drafts -> continuation.resumeWith(Result.success(drafts)) }
        runCatching { filePicker.launch(arrayOf("*/*")) }.onFailure {
          pendingFilePick = null
          continuation.resumeWith(Result.success(emptyList()))
        }
      }

    override fun loadImagePreview(relativePath: String): ImageBitmap? {
      val file = java.io.File(app.attachmentStore.absolutePath(relativePath))
      if (!file.isFile) return null
      return runCatching {
        // Decode bounds first, then sample down to ~512 px so a 20 MB photo stays cheap.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (longest / sample > 512) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
      }.getOrNull()
    }

    override val maxAttachmentBytes: Long = 25L * 1024 * 1024
  }

  /** Display name from the provider's `OpenableColumns`, or null when it does not expose one. */
  private fun queryName(uri: Uri): String? = runCatching {
    contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
      ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
  }.getOrNull()

  /** Size from `OpenableColumns`, or null when unknown (the copy step enforces the real limit). */
  private fun querySize(uri: Uri): Long? = runCatching {
    contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)
      ?.use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null }
  }.getOrNull()
}
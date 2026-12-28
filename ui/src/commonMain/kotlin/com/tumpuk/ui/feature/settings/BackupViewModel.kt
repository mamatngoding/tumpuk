package com.tumpuk.ui.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tumpuk.core.domain.BackupJson
import com.tumpuk.core.domain.BackupValidator
import com.tumpuk.core.model.BackupArchive
import com.tumpuk.core.model.BackupError
import com.tumpuk.core.model.BackupResult
import com.tumpuk.core.model.ImportMode
import com.tumpuk.ui.core.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What a pending import will do, shown for explicit confirmation (BAK-003). */
data class PendingImport(
  val archive: BackupArchive,
  val attachmentBytes: Map<String, ByteArray>,
  val itemCount: Int,
  val attachmentCount: Int,
  val exportedAt: Long,
)

data class BackupUiState(
  val isBusy: Boolean = false,
  val progressLabel: String? = null,
  val pendingImport: PendingImport? = null,
  val message: String? = null,
  val error: String? = null,
  val lastExportPath: String? = null,
) {
  val hasPendingImport: Boolean get() = pendingImport != null
}

/**
 * Export and import orchestration. Platform IO is injected as lambdas so this class never touches
 * Android APIs and stays unit-testable.
 */
class BackupViewModel(
  private val container: AppContainer,
  private val writeExport: suspend (json: String, attachments: Map<String, ByteArray>) -> String?,
  private val readImport: suspend () -> ImportSource?,
) : ViewModel() {

  private val internal = MutableStateFlow(BackupUiState())
  val state: StateFlow<BackupUiState> = internal.asStateFlow()

  fun export() {
    viewModelScope.launch {
      internal.update { it.copy(isBusy = true, progressLabel = "Preparing archive", error = null, message = null) }
      val bundle = runCatching { container.exportBackup.bundle() }.getOrElse { error ->
        internal.update { it.copy(isBusy = false, progressLabel = null, error = "Could not read data: ${error.message}") }
        return@launch
      }
      internal.update { it.copy(progressLabel = "Writing archive") }
      val path = runCatching { writeExport(bundle.json, bundle.attachments) }.getOrNull()
      if (path == null) {
        internal.update {
          it.copy(isBusy = false, progressLabel = null, error = "Could not write the backup file")
        }
        return@launch
      }
      internal.update {
        it.copy(
          isBusy = false,
          progressLabel = null,
          lastExportPath = path,
          message = "Backup saved: ${bundle.archive.items.size} item(s), ${bundle.archive.attachments.size} file(s)",
        )
      }
    }
  }

  fun chooseImport() {
    viewModelScope.launch {
      val source = runCatching { readImport() }.getOrNull() ?: return@launch
      internal.update { it.copy(isBusy = true, progressLabel = "Validating archive", error = null, message = null) }
      val parsed = BackupJson.decode(source.json).getOrElse {
        internal.update { it.copy(isBusy = false, progressLabel = null, error = "That file is not a Tumpuk backup") }
        return@launch
      }
      when (val outcome = BackupValidator.validate(parsed) { attachment -> source.attachments[attachment.archivePath] }) {
        is com.tumpuk.core.domain.ValidationOutcome.Invalid -> {
          internal.update {
            it.copy(isBusy = false, progressLabel = null, error = outcome.error.explain())
          }
        }
        is com.tumpuk.core.domain.ValidationOutcome.Valid -> {
          internal.update {
            it.copy(
              isBusy = false,
              progressLabel = null,
              pendingImport = PendingImport(
                archive = outcome.archive,
                attachmentBytes = source.attachments,
                itemCount = outcome.archive.items.size,
                attachmentCount = outcome.archive.attachments.size,
                exportedAt = outcome.archive.manifest.exportedAt,
              ),
            )
          }
        }
      }
    }
  }

  fun confirmImport(mode: ImportMode) {
    val pending = internal.value.pendingImport ?: return
    viewModelScope.launch {
      internal.update { it.copy(isBusy = true, progressLabel = "Restoring items", pendingImport = null) }
      val result = container.importBackup.invoke(pending.archive, pending.attachmentBytes, mode)
      internal.update {
        when (result) {
          is BackupResult.Success -> it.copy(
            isBusy = false,
            progressLabel = null,
            message = "Restored ${result.itemCount} item(s) and ${result.attachmentCount} file(s)",
          )
          is BackupResult.Failure -> it.copy(
            isBusy = false,
            progressLabel = null,
            error = result.error.explain(),
          )
        }
      }
    }
  }

  fun cancelImport() = internal.update { it.copy(pendingImport = null) }

  fun dismissMessages() = internal.update { it.copy(message = null, error = null) }
}

/** Archive bytes handed over by a platform file picker. */
data class ImportSource(val json: String, val attachments: Map<String, ByteArray>)

internal fun BackupError.explain(): String = when (this) {
  BackupError.NOT_AN_ARCHIVE -> "That file is not a Tumpuk backup."
  BackupError.UNSUPPORTED_FORMAT -> "This file was made by a different app."
  BackupError.UNSUPPORTED_VERSION -> "This backup comes from a newer Tumpuk version."
  BackupError.CORRUPT_DATA -> "The backup is incomplete or damaged."
  BackupError.CHECKSUM_MISMATCH -> "The backup was modified after it was created."
  BackupError.INVALID_ITEM, BackupError.INVALID_TAG, BackupError.INVALID_COLLECTION, BackupError.INVALID_ATTACHMENT ->
    "The backup contains invalid data."
  BackupError.ATTACHMENT_MISSING -> "A file referenced by the backup is missing."
  BackupError.ATTACHMENT_CHECKSUM_MISMATCH -> "A file in the backup is damaged."
  BackupError.UNSUPPORTED_ITEM_TYPE -> "The backup contains an item type this version cannot read."
  BackupError.FILE_TOO_LARGE -> "The backup is larger than Tumpuk can restore."
  BackupError.IO_FAILURE -> "Could not write the restored data. Nothing else was changed."
}

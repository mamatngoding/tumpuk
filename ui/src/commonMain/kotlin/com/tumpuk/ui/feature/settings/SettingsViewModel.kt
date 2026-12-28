package com.tumpuk.ui.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tumpuk.core.data.settings.AppSettings
import com.tumpuk.core.data.settings.DefaultSort
import com.tumpuk.core.data.settings.ThemeMode
import com.tumpuk.ui.core.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
  val settings: AppSettings = AppSettings(),
  val itemCount: Int = 0,
  val trashedCount: Int = 0,
  val archivedCount: Int = 0,
  val managedBytes: Long = 0,
  val appVersion: String = "",
  val message: String? = null,
  val isBusy: Boolean = false,
  /** Result of the manual "check for updates" action. */
  val updateCheck: com.tumpuk.core.domain.UpdateCheck? = null,
  val isCheckingUpdate: Boolean = false,
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

  private val transient = MutableStateFlow(SettingsUiState(appVersion = container.appVersion))

  val state: StateFlow<SettingsUiState> = combine(
    container.settings.settings,
    container.storeTotalBytesFlow(),
    transient,
  ) { settings, bytes, state ->
    state.copy(settings = settings, managedBytes = bytes)
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState(appVersion = container.appVersion))

  init {
    refreshCounts()
  }

  fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { container.settings.setThemeMode(mode) }

  fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { container.settings.setDynamicColor(enabled) }

  fun setDefaultSort(sort: DefaultSort) = viewModelScope.launch { container.settings.setDefaultSort(sort) }

  fun setGridView(enabled: Boolean) = viewModelScope.launch { container.settings.setGridView(enabled) }

  fun setShowLinkPreviews(enabled: Boolean) =
    viewModelScope.launch { container.settings.setShowLinkPreviews(enabled) }

  /** Recomputes storage and lifecycle counts. Cheap enough to run on open. */
  fun refreshCounts() {
    viewModelScope.launch {
      val all = container.items.list(com.tumpuk.core.model.ItemQuery(scope = com.tumpuk.core.model.ItemScope.ALL))
      transient.update {
        it.copy(
          itemCount = all.count { item -> item.deletedAt == null },
          trashedCount = all.count { item -> item.deletedAt != null },
          archivedCount = all.count { item -> item.deletedAt == null && item.archivedAt != null },
          managedBytes = container.store.totalManagedBytes(),
        )
      }
    }
  }

  fun emptyTrash() {
    viewModelScope.launch {
      transient.update { it.copy(isBusy = true) }
      val trashed = container.itemLists.trashed()
      trashed.forEach { item ->
        container.items.deletePermanently(listOf(item.id))
        if (container.items.findById(item.id) == null) {
          item.attachments.forEach { container.store.delete(it.localPath) }
        }
      }
      transient.update { it.copy(isBusy = false, message = "${trashed.size} item(s) permanently deleted") }
      refreshCounts()
    }
  }

  fun cleanOrphanAttachments() {
    viewModelScope.launch {
      transient.update { it.copy(isBusy = true) }
      val referenced = container.items.list(com.tumpuk.core.model.ItemQuery(scope = com.tumpuk.core.model.ItemScope.ALL))
        .flatMap { item -> item.attachments.map { it.localPath } }
        .toSet()
      var removed = 0
      container.store.listManagedPaths().forEach { path ->
        if (path !in referenced) {
          if (container.store.delete(path)) removed++
        }
      }
      transient.update { it.copy(isBusy = false, message = "$removed unused file(s) removed") }
      refreshCounts()
    }
  }

  fun dismissMessage() = transient.update { it.copy(message = null) }

  /**
   * Asks GitHub for the newest published release and compares it with the running build. Opt-in
   * only: Tumpuk makes no network calls on its own (PRD: offline-first, no account), so this runs
   * when the user taps the row and never in the background.
   */
  fun checkForUpdates(platform: PlatformActions) {
    if (transient.value.isCheckingUpdate) return
    viewModelScope.launch {
      transient.update { it.copy(isCheckingUpdate = true, updateCheck = null) }
      val body = runCatching { platform.fetchLatestRelease() }.getOrNull()
      val result = if (body == null) {
        com.tumpuk.core.domain.UpdateCheck.Failed("Could not reach GitHub. Check your connection.")
      } else {
        com.tumpuk.core.domain.UpdateCheckParser.parse(
          body = body,
          currentVersion = container.appVersion,
          // A build with a suffix (0.2.0-rc1) is on the pre-release channel and may see RCs.
          channel = if (container.appVersion.contains('-')) {
            com.tumpuk.core.domain.UpdateCheckParser.Channel.PRE_RELEASE
          } else {
            com.tumpuk.core.domain.UpdateCheckParser.Channel.STABLE
          },
        )
      }
      transient.update { it.copy(isCheckingUpdate = false, updateCheck = result) }
    }
  }

  fun dismissUpdate() = transient.update { it.copy(updateCheck = null) }

  private fun AppContainer.storeTotalBytesFlow() = kotlinx.coroutines.flow.flow {
    emit(store.totalManagedBytes())
  }
}

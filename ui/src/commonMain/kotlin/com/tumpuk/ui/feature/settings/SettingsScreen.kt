package com.tumpuk.ui.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tumpuk.core.data.settings.DefaultSort
import com.tumpuk.core.data.settings.ThemeMode
import com.tumpuk.core.model.ImportMode
import com.tumpuk.ui.core.Formatting
import com.tumpuk.ui.designsystem.SectionHeader
import com.tumpuk.ui.designsystem.Spacing
import com.tumpuk.ui.designsystem.TumpukCard

/** Appearance, storage, backup, privacy, and app info. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  viewModel: SettingsViewModel,
  backupViewModel: BackupViewModel,
  onOpenTags: () -> Unit,
  onOpenArchive: () -> Unit,
  onOpenTrash: () -> Unit,
  onOpenOnboarding: () -> Unit,
  platformActions: PlatformActions = LocalPlatformActions.current,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val backup by backupViewModel.state.collectAsStateWithLifecycle()
  val snackbar = remember { SnackbarHostState() }

  LaunchedEffect(state.message) {
    val message = state.message ?: return@LaunchedEffect
    snackbar.showSnackbar(message)
    viewModel.dismissMessage()
  }
  LaunchedEffect(backup.message, backup.error) {
    val message = backup.error ?: backup.message ?: return@LaunchedEffect
    snackbar.showSnackbar(message)
    backupViewModel.dismissMessages()
  }

  Scaffold(
    modifier = modifier,
    snackbarHost = { SnackbarHost(snackbar) },
    topBar = { TopAppBar(title = { Text("Settings") }) },
  ) { padding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
      SectionHeader("Appearance")
      TumpukCard(Modifier.fillMaxWidth().padding(horizontal = Spacing.lg)) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
          Text("Theme", style = MaterialTheme.typography.titleSmall)
          Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ThemeMode.entries.forEach { mode ->
              FilterChip(
                selected = state.settings.themeMode == mode,
                onClick = { viewModel.setThemeMode(mode) },
                label = { Text(mode.label()) },
              )
            }
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
              Text("Dynamic colour", style = MaterialTheme.typography.titleSmall)
              Text(
                "Use the device wallpaper palette where supported",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = state.settings.dynamicColor,
              onCheckedChange = viewModel::setDynamicColor,
            )
          }
        }
      }

      SectionHeader("Lists")
      TumpukCard(Modifier.fillMaxWidth().padding(horizontal = Spacing.lg)) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
          Text("Default sort", style = MaterialTheme.typography.titleSmall)
          Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            DefaultSort.entries.forEach { sort ->
              FilterChip(
                selected = state.settings.defaultSort == sort,
                onClick = { viewModel.setDefaultSort(sort) },
                label = { Text(sort.label()) },
              )
            }
          }
        }
      }

      SectionHeader("Organize")
      TumpukCard(Modifier.fillMaxWidth().padding(horizontal = Spacing.lg)) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
          SettingRow("Tags", "${state.itemCount} item(s) in your inbox") { onOpenTags() }
          SettingRow("Archive", "${state.archivedCount} item(s)") { onOpenArchive() }
          SettingRow("Trash", "${state.trashedCount} item(s)") { onOpenTrash() }
        }
      }

      SectionHeader("Storage")
      TumpukCard(Modifier.fillMaxWidth().padding(horizontal = Spacing.lg)) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
          Text(
            "Managed attachments: ${Formatting.bytes(state.managedBytes)}",
            style = MaterialTheme.typography.bodyMedium,
          )
          Text(
            "Files are stored only inside this app's private storage.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            OutlinedButton(onClick = viewModel::cleanOrphanAttachments, enabled = !state.isBusy) {
              Text("Clean unused files")
            }
            OutlinedButton(onClick = viewModel::emptyTrash, enabled = !state.isBusy) {
              Text("Empty Trash")
            }
          }
        }
      }

      SectionHeader("Backup")
      TumpukCard(Modifier.fillMaxWidth().padding(horizontal = Spacing.lg)) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
          Text(
            "Exports are plain files. They are not encrypted — store them somewhere you trust.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Button(onClick = backupViewModel::export, enabled = !backup.isBusy) { Text("Export data") }
            OutlinedButton(onClick = backupViewModel::chooseImport, enabled = !backup.isBusy) {
              Text("Import data")
            }
          }
          if (backup.isBusy) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            backup.progressLabel?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
          }
          backup.lastExportPath?.let {
            Text(
              "Last export: $it",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      SectionHeader("Privacy")
      TumpukCard(Modifier.fillMaxWidth().padding(horizontal = Spacing.lg)) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
          Text("On-device only", style = MaterialTheme.typography.titleSmall)
          Text(
            "Tumpuk has no account, no ads, and no analytics. Nothing leaves this device unless " +
              "you export it yourself. Link previews stay off unless you turn them on.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
              Text("Link previews", style = MaterialTheme.typography.titleSmall)
              Text(
                "Future feature — off in this build",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = state.settings.showLinkPreviews,
              onCheckedChange = viewModel::setShowLinkPreviews,
              enabled = false,
            )
          }
        }
      }

      SectionHeader("About")
      TumpukCard(Modifier.fillMaxWidth().padding(horizontal = Spacing.lg)) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
          Text("Tumpuk ${state.appVersion}", style = MaterialTheme.typography.titleSmall)
          Text(
            "Save now. Organize later. Find anytime.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          TextButton(onClick = onOpenOnboarding) { Text("How Tumpuk works") }
          TextButton(
            onClick = { viewModel.checkForUpdates(platformActions) },
            enabled = !state.isCheckingUpdate,
          ) {
            Text(if (state.isCheckingUpdate) "Checking…" else "Check for updates")
          }
          val update = state.updateCheck
          if (update != null) {
            Text(
              text = when (update) {
                is com.tumpuk.core.domain.UpdateCheck.Available ->
                  "Version ${update.info.version} is available" +
                    if (update.info.isPreRelease) " (pre-release)" else ""
                com.tumpuk.core.domain.UpdateCheck.UpToDate -> "You are on the latest version"
                is com.tumpuk.core.domain.UpdateCheck.Failed -> update.message
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (update is com.tumpuk.core.domain.UpdateCheck.Available) {
              Row {
                TextButton(onClick = { platformActions.openUrl(update.info.releaseUrl) }) {
                  Text("Open release")
                }
                val download = update.info.downloadUrl
                if (download != null) {
                  TextButton(onClick = { platformActions.openUrl(download) }) { Text("Download APK") }
                }
              }
            }
          }
        }
      }
    }
  }

  val pending = backup.pendingImport
  if (pending != null) {
    AlertDialog(
      onDismissRequest = backupViewModel::cancelImport,
      title = { Text("Restore this backup?") },
      text = {
        Text(
          "${pending.itemCount} item(s) and ${pending.attachmentCount} file(s), exported " +
            "${Formatting.timestamp(pending.exportedAt)}.\n\n" +
            "Merge keeps what you already have. Replace deletes current content first.",
        )
      },
      confirmButton = {
        Button(onClick = { backupViewModel.confirmImport(ImportMode.MERGE) }) { Text("Merge") }
      },
      dismissButton = {
        Row {
          TextButton(onClick = backupViewModel::cancelImport) { Text("Cancel") }
          TextButton(onClick = { backupViewModel.confirmImport(ImportMode.REPLACE) }) {
            Text("Replace")
          }
        }
      },
    )
  }
}

@Composable
private fun SettingRow(title: String, subtitle: String, onClick: () -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleSmall)
      Text(
        subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    IconButton(onClick = onClick) {
      Icon(com.tumpuk.ui.designsystem.TumpukIcons.FolderOpen, contentDescription = "Open $title")
    }
  }
}

private fun ThemeMode.label(): String = when (this) {
  ThemeMode.SYSTEM -> "System"
  ThemeMode.LIGHT -> "Light"
  ThemeMode.DARK -> "Dark"
}

private fun DefaultSort.label(): String = when (this) {
  DefaultSort.NEWEST_FIRST -> "Newest"
  DefaultSort.OLDEST_FIRST -> "Oldest"
  DefaultSort.TITLE_ASCENDING -> "A–Z"
  DefaultSort.TITLE_DESCENDING -> "Z–A"
}

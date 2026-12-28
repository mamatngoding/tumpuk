package com.tumpuk.ui.feature.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tumpuk.ui.designsystem.Spacing
import com.tumpuk.ui.feature.settings.LocalPlatformActions
import com.tumpuk.ui.designsystem.StatusBanner
import com.tumpuk.ui.designsystem.TumpukIcons

/**
 * The one and only note editor.
 *
 * Opening "add" lands here full screen with three sections in a fixed order — Title, Link
 * (optional, collapsed behind a text button), Text. Editing an existing item opens the exact same
 * screen prefilled, so nothing moves around between "create" and "edit".
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalComposeUiApi::class)
@Composable
fun NoteEditorScreen(
  viewModel: NoteEditorViewModel,
  onClose: () -> Unit,
  onSaved: (String) -> Unit,
  onDeleted: () -> Unit,
  onOpenAttachment: (path: String, fileName: String, mimeType: String) -> Unit = { _, _, _ -> },
  modifier: Modifier = Modifier,
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val snackbar = remember { SnackbarHostState() }
  val platformActions = LocalPlatformActions.current
  var tagsExpanded by remember { mutableStateOf(false) }

  // Closing (X or system back) never throws away typed text without asking first.
  val attemptClose: () -> Unit = {
    if (!viewModel.requestClose()) {
      viewModel.discardStagedAttachments()
      onClose()
    }
  }
  BackHandler(enabled = true) { attemptClose() }

  LaunchedEffect(state.allAttachments) {
    viewModel.loadPreviews(platformActions)
  }

  LaunchedEffect(state.savedItemId) {
    val id = state.savedItemId ?: return@LaunchedEffect
    viewModel.consumeSaved()
    onSaved(id)
  }
  LaunchedEffect(state.closesAfterSave) {
    if (state.closesAfterSave) onClose()
  }
  LaunchedEffect(state.message) {
    val message = state.message ?: return@LaunchedEffect
    snackbar.showSnackbar(message)
    viewModel.dismissMessage()
  }

  Scaffold(
    modifier = modifier,
    snackbarHost = { SnackbarHost(snackbar) },
    topBar = {
      TopAppBar(
        title = { Text(if (state.isNew) "New note" else "Edit note") },
        navigationIcon = {
          IconButton(onClick = attemptClose) {
            Icon(TumpukIcons.Close, contentDescription = "Close without saving")
          }
        },
        actions = {
          if (state.isSaving) {
            CircularProgressIndicator(
              modifier = Modifier.padding(end = Spacing.lg).heightIn(max = 22.dp),
              strokeWidth = 2.dp,
            )
          } else {
            TextButton(onClick = viewModel::save, enabled = state.canSave) {
              Text("Save", style = MaterialTheme.typography.titleMedium)
            }
          }
        },
      )
    },
  ) { padding ->
    if (state.notFound) {
      Column(
        modifier = Modifier.fillMaxSize().padding(padding).padding(Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
      ) {
        Text("This item no longer exists", style = MaterialTheme.typography.titleMedium)
        Text(
          "It may have been deleted from Trash.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = onClose) { Text("Close") }
      }
      return@Scaffold
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = Spacing.lg),
      verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
      if (state.validationError != null) {
        StatusBanner(message = state.validationError.orEmpty(), isError = true)
      }

      // 1 — Title
      OutlinedTextField(
        value = state.title,
        onValueChange = viewModel::setTitle,
        label = { Text("Title") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
      )

      // 2 — Link (optional). Hidden until asked for, so a plain note stays a two-field form.
      if (state.showLinkField) {
        OutlinedTextField(
          value = state.url,
          onValueChange = viewModel::setUrl,
          label = { Text("Link") },
          supportingText = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text("Optional", style = MaterialTheme.typography.labelSmall)
              Spacer(Modifier.weight(1f))
              TextButton(onClick = viewModel::clearLink) { Text("Remove link") }
            }
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
          modifier = Modifier.fillMaxWidth(),
        )
      } else {
        TextButton(
          onClick = viewModel::showLinkField,
          modifier = Modifier.padding(start = 0.dp),
        ) {
          Icon(TumpukIcons.Link, contentDescription = null)
          Text("  Add link (optional)")
        }
      }

      // 3 — Text
      OutlinedTextField(
        value = state.text,
        onValueChange = viewModel::setText,
        label = { Text("Text") },
        placeholder = { Text("Write something…") },
        minLines = 6,
        maxLines = 20,
        modifier = Modifier.fillMaxWidth(),
      )

      if (state.isNew) {
        Text(
          text = state.derivedTypeHint,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      // Attachments: available before saving too (files are staged until the item gets an id).
      Text("Attachments", style = MaterialTheme.typography.titleSmall)
      state.attachmentNotice?.let { notice ->
        StatusBanner(
          message = notice,
          isError = state.attachmentNoticeIsError,
          action = {
            TextButton(onClick = viewModel::dismissAttachmentNotice) { Text("OK") }
          },
        )
      }
      state.allAttachments.forEach { attachment ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
          val preview = state.previews[attachment.localPath]
          if (preview != null) {
            androidx.compose.foundation.Image(
              bitmap = preview,
              contentDescription = attachment.fileName,
              modifier = Modifier
                .size(48.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(com.tumpuk.ui.designsystem.Shapes.sm))
                .clickable { onOpenAttachment(attachment.localPath, attachment.fileName, attachment.mimeType) },
              contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            )
          } else {
            Icon(
              if (attachment.mimeType.startsWith("image/")) TumpukIcons.Image else TumpukIcons.File,
              contentDescription = null,
            )
          }
          Column(Modifier.weight(1f)) {
            Text(attachment.fileName, style = MaterialTheme.typography.bodyMedium)
            Text(
              buildString {
                append(attachment.mimeType)
                append(" · ")
                append(com.tumpuk.core.domain.Formatting.bytes(attachment.sizeBytes))
                if (attachment in state.stagedAttachments) append(" · not saved yet")
              },
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(onClick = { viewModel.removeAttachment(attachment) }) {
            Icon(TumpukIcons.Close, contentDescription = "Remove ${attachment.fileName}")
          }
        }
      }
      OutlinedButton(
        onClick = { viewModel.pickAttachments(platformActions) },
        enabled = !state.isPicking,
        modifier = Modifier.padding(top = Spacing.xs),
      ) {
        Icon(TumpukIcons.Upload, contentDescription = null)
        Text(if (state.isPicking) "  Choosing…" else "  Add file")
      }

      // Tags: optional, collapsed by default — saving never waits for them.
      TextButton(onClick = { tagsExpanded = !tagsExpanded }) {
        Text(if (tagsExpanded) "Hide tags" else "Tags (optional)")
      }
      if (tagsExpanded) {
        OutlinedTextField(
          value = state.tagQuery,
          onValueChange = viewModel::setTagQuery,
          label = { Text("Find or create a tag") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
          verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
          state.tagChoices.forEach { choice ->
            FilterChip(
              selected = choice.selected,
              onClick = { viewModel.toggleTag(choice.tag.id) },
              label = { Text("#${choice.tag.name}") },
            )
          }
          if (state.canCreateTag) {
            Button(onClick = viewModel::createAndSelectTag) {
              Text("Create “${state.tagQuery.trim()}”")
            }
          }
        }
      }

      // Collections and lifecycle only make sense once the item exists.
      if (!state.isNew) {
        Text("Collections", style = MaterialTheme.typography.titleSmall)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
          verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
          if (state.allCollections.isEmpty()) {
            Text(
              "No collections yet.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          state.allCollections.forEach { collection ->
            FilterChip(
              selected = collection.id in state.collectionIds,
              onClick = { viewModel.toggleCollection(collection.id) },
              label = { Text(collection.name) },
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
          horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
          when {
            state.isTrashed -> {
              Button(onClick = viewModel::restore) { Text("Restore") }
              OutlinedButton(onClick = onDeleted) { Text("Delete permanently") }
            }
            state.isArchived -> {
              Button(onClick = viewModel::unarchive) { Text("Move to Inbox") }
              OutlinedButton(onClick = viewModel::trash) { Text("Move to Trash") }
            }
            else -> {
              OutlinedButton(onClick = viewModel::archive) { Text("Archive") }
              OutlinedButton(onClick = viewModel::trash) { Text("Move to Trash") }
            }
          }
        }
      }

      Spacer(Modifier.padding(bottom = Spacing.xxxl))
    }
  }

  if (state.confirmingDiscard) {
    androidx.compose.material3.AlertDialog(
      onDismissRequest = viewModel::cancelDiscard,
      title = { Text("Discard changes?") },
      text = { Text("Your edits to this note have not been saved.") },
      confirmButton = {
        TextButton(onClick = {
          viewModel.cancelDiscard()
          viewModel.discardStagedAttachments()
          onClose()
        }) { Text("Discard") }
      },
      dismissButton = {
        TextButton(onClick = viewModel::cancelDiscard) { Text("Keep editing") }
      },
    )
  }
}
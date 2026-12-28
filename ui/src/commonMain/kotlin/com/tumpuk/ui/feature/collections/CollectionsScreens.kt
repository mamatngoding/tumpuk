package com.tumpuk.ui.feature.collections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tumpuk.ui.designsystem.EmptyState
import com.tumpuk.ui.designsystem.Shapes
import com.tumpuk.ui.designsystem.Spacing
import com.tumpuk.ui.designsystem.TumpukCard
import com.tumpuk.ui.designsystem.TumpukIcons
import com.tumpuk.ui.feature.common.ItemRow

/** Collections list with create/rename/delete. Deleting a collection never deletes its items. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionsScreen(
  viewModel: CollectionsViewModel,
  onOpenCollection: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.state.collectAsStateWithLifecycle()

  Scaffold(
    modifier = modifier,
    topBar = {
      TopAppBar(
        title = { Text("Collections") },
        actions = {
          IconButton(onClick = viewModel::openCreate) {
            Icon(TumpukIcons.Add, contentDescription = "New collection")
          }
        },
      )
    },
  ) { padding ->
    Column(Modifier.fillMaxSize().padding(padding)) {
      if (state.isEmpty) {
        EmptyState(
          title = "No collections yet",
          message = "Group related items — a reading list, a project, a trip.",
          action = { Button(onClick = viewModel::openCreate) { Text("New collection") } },
        )
      } else {
        LazyColumn(contentPadding = PaddingValues(bottom = Spacing.xxl)) {
          items(state.collections, key = { it.id }) { collection ->
            TumpukCard(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg, vertical = Spacing.xs),
            ) {
              Row(
                modifier = Modifier.padding(Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
              ) {
                Icon(TumpukIcons.Folder, contentDescription = null)
                Column(
                  modifier = Modifier.weight(1f).padding(start = Spacing.xs),
                ) {
                  Text(collection.name, style = MaterialTheme.typography.titleMedium)
                  val subtitle = buildString {
                    append("${collection.itemCount} item")
                    if (collection.itemCount != 1) append("s")
                    if (!collection.description.isNullOrBlank()) append(" · ${collection.description}")
                  }
                  Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                  )
                }
                IconButton(onClick = { viewModel.openEdit(collection) }) {
                  Icon(TumpukIcons.Edit, contentDescription = "Edit ${collection.name}")
                }
                IconButton(onClick = { viewModel.delete(collection.id) }) {
                  Icon(TumpukIcons.Delete, contentDescription = "Delete ${collection.name}")
                }
              }
            }
          }
        }
      }
    }
  }

  if (state.editorOpen) {
    AlertDialog(
      onDismissRequest = viewModel::closeEditor,
      title = { Text(if (state.editingId == null) "New collection" else "Edit collection") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
          OutlinedTextField(
            value = state.draftName,
            onValueChange = viewModel::setName,
            label = { Text("Name") },
            singleLine = true,
            isError = state.error != null,
            supportingText = state.error?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = state.draftDescription,
            onValueChange = viewModel::setDescription,
            label = { Text("Description (optional)") },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(onClick = viewModel::submit, enabled = state.canSubmit) {
          Text(if (state.editingId == null) "Create" else "Save")
        }
      },
      dismissButton = { TextButton(onClick = viewModel::closeEditor) { Text("Cancel") } },
    )
  }
}

/** Items inside one collection. Removal detaches the item; it never deletes it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionDetailScreen(
  viewModel: CollectionDetailViewModel,
  nowMillis: Long,
  onBack: () -> Unit,
  onOpenItem: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val snackbar = remember { SnackbarHostState() }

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
        title = { Text(state.collection?.name ?: "Collection") },
        navigationIcon = {
          IconButton(onClick = onBack) { Icon(TumpukIcons.Back, contentDescription = "Back") }
        },
      )
    },
  ) { padding ->
    Column(Modifier.fillMaxSize().padding(padding)) {
      state.collection?.description?.takeIf { it.isNotBlank() }?.let { description ->
        Text(
          description,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.xs),
        )
      }
      if (state.isEmpty) {
        EmptyState(
          title = "Nothing in this collection",
          message = "Open an item and add it here from the Collections section.",
        )
      } else {
        LazyColumn(contentPadding = PaddingValues(bottom = Spacing.xxl)) {
          items(state.items, key = { it.id }) { item ->
            Column {
              ItemRow(
                item = item,
                nowMillis = nowMillis,
                onClick = { onOpenItem(item.id) },
                onToggleFavorite = {},
              )
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
                horizontalArrangement = Arrangement.End,
              ) {
                OutlinedButton(
                  onClick = { viewModel.removeItem(item.id) },
                  shape = RoundedCornerShape(Shapes.pill),
                ) { Text("Remove from collection") }
              }
            }
          }
        }
      }
    }
  }
}

package com.tumpuk.ui.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.tumpuk.core.model.ItemScope
import com.tumpuk.core.model.TimeSource
import com.tumpuk.ui.core.AppContainer
import com.tumpuk.ui.core.ShareIntake
import com.tumpuk.ui.designsystem.Spacing
import com.tumpuk.ui.designsystem.TumpukIcons
import com.tumpuk.ui.feature.collections.CollectionDetailViewModel
import com.tumpuk.ui.feature.collections.CollectionDetailScreen
import com.tumpuk.ui.feature.collections.CollectionsScreen
import com.tumpuk.ui.feature.collections.CollectionsViewModel
import com.tumpuk.ui.feature.editor.NoteEditorScreen
import com.tumpuk.ui.feature.editor.NoteEditorViewModel
import com.tumpuk.ui.feature.inbox.InboxViewModel
import com.tumpuk.ui.feature.inbox.ItemListScreen
import com.tumpuk.ui.feature.onboarding.OnboardingScreen
import com.tumpuk.ui.feature.search.SearchScreen
import com.tumpuk.ui.feature.search.SearchViewModel
import com.tumpuk.ui.feature.settings.BackupViewModel
import com.tumpuk.ui.feature.settings.LocalPlatformActions
import com.tumpuk.ui.feature.viewer.ImageViewerScreen
import com.tumpuk.ui.feature.settings.SettingsScreen
import com.tumpuk.ui.feature.settings.SettingsViewModel
import com.tumpuk.ui.feature.tags.TagsScreen
import com.tumpuk.ui.feature.tags.TagsViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Top-level destinations shown in the bottom navigation bar (PRD section 7). */
private enum class TopDestination(val route: String, val label: String, val icon: ImageVector) {
  Inbox("inbox", "Inbox", TumpukIcons.Inbox),
  Collections("collections", "Collections", TumpukIcons.Collections),
  Search("search", "Search", TumpukIcons.Search),
  Settings("settings", "Settings", TumpukIcons.Settings),
}

object Routes {
  const val EDITOR = "editor?itemId={itemId}"
  const val COLLECTION = "collection/{collectionId}"
  const val TAGS = "tags"
  const val ARCHIVE = "archive"
  const val TRASH = "trash"
  const val ONBOARDING = "onboarding"

  /** Full-screen attachment viewer: `viewer?path=<encoded>&name=<encoded>&mime=<encoded>`. */
  const val VIEWER = "viewer?path={path}&name={name}&mime={mime}"

  fun viewer(path: String, name: String, mime: String): String =
    "viewer?path=${encode(path)}&name=${encode(name)}&mime=${encode(mime)}"

  private fun encode(value: String): String =
    kotlin.io.encoding.Base64.UrlSafe.encode(value.encodeToByteArray())

  fun editor(itemId: String? = null) =
    if (itemId == null) "editor" else "editor?itemId=$itemId"

  fun collection(id: String) = "collection/$id"
}

/**
 * Root of the shared UI. The platform host supplies the [AppContainer], the [ShareIntake], and the
 * export/import IO hooks; everything below this point is identical on every target.
 *
 * Navigation rule: one editor route serves both creating and editing. Tapping the add button or
 * tapping an item lands on the same full-screen form.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TumpukApp(
  container: AppContainer,
  shareIntake: ShareIntake,
  writeExport: suspend (json: String, attachments: Map<String, ByteArray>) -> String?,
  readImport: suspend () -> com.tumpuk.ui.feature.settings.ImportSource?,
  modifier: Modifier = Modifier,
  startOnOnboarding: Boolean = false,
) {
  val navController = rememberNavController()
  val scope = rememberCoroutineScope()
  val snackbar = remember { SnackbarHostState() }
  val uriHandler = LocalUriHandler.current

  var nowMillis by remember { mutableStateOf(TimeSource.System.nowMillis()) }
  LaunchedEffect(Unit) {
    while (true) {
      delay(30_000)
      nowMillis = TimeSource.System.nowMillis()
    }
  }

  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: TopDestination.Inbox.route

  // Share results are reported once, wherever the user happens to be.
  val shareOutcome by shareIntake.outcome.collectAsStateWithLifecycle()
  LaunchedEffect(shareOutcome?.id) {
    val outcome = shareOutcome ?: return@LaunchedEffect
    snackbar.showSnackbar(outcome.message)
    shareIntake.consume()
  }

  val platformActions = LocalPlatformActions.current

  Scaffold(
    modifier = modifier.fillMaxSize(),
    snackbarHost = { SnackbarHost(snackbar) },
    bottomBar = {
      if (currentRoute in TopDestination.entries.map { it.route }) {
        NavigationBar {
          TopDestination.entries.forEach { destination ->
            NavigationBarItem(
              selected = currentRoute == destination.route,
              onClick = {
                navController.navigate(destination.route) {
                  popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                  launchSingleTop = true
                  restoreState = true
                }
              },
              icon = { Icon(destination.icon, contentDescription = destination.label) },
              label = { Text(destination.label) },
            )
          }
        }
      }
    },
  ) { padding ->
    Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
      NavHost(
        navController = navController,
        startDestination = if (startOnOnboarding) Routes.ONBOARDING else TopDestination.Inbox.route,
      ) {
        composable(TopDestination.Inbox.route) {
          val viewModel: InboxViewModel = viewModel(
            key = "inbox-active",
            factory = viewModelFactory { initializer { InboxViewModel(container, ItemScope.ACTIVE) } },
          )
          ItemListScreen(
            viewModel = viewModel,
            title = "Inbox",
            nowMillis = nowMillis,
            onOpenItem = { navController.navigate(Routes.editor(it)) },
            onAdd = { navController.navigate(Routes.editor()) },
          )
        }

        composable(TopDestination.Collections.route) {
          val viewModel: CollectionsViewModel = viewModel(
            factory = viewModelFactory { initializer { CollectionsViewModel(container) } },
          )
          CollectionsScreen(
            viewModel = viewModel,
            onOpenCollection = { navController.navigate(Routes.collection(it)) },
          )
        }

        composable(TopDestination.Search.route) {
          val searchViewModel: SearchViewModel = viewModel(
            factory = viewModelFactory { initializer { SearchViewModel(container) } },
          )
          val inboxViewModel: InboxViewModel = viewModel(
            key = "inbox-active",
            factory = viewModelFactory { initializer { InboxViewModel(container, ItemScope.ACTIVE) } },
          )
          SearchScreen(
            viewModel = searchViewModel,
            inboxViewModel = inboxViewModel,
            nowMillis = nowMillis,
            onOpenItem = { navController.navigate(Routes.editor(it)) },
          )
        }

        composable(TopDestination.Settings.route) {
          val settingsViewModel: SettingsViewModel = viewModel(
            factory = viewModelFactory { initializer { SettingsViewModel(container) } },
          )
          val backupViewModel: BackupViewModel = viewModel(
            factory = viewModelFactory {
              initializer { BackupViewModel(container, writeExport, readImport) }
            },
          )
          SettingsScreen(
            viewModel = settingsViewModel,
            backupViewModel = backupViewModel,
            onOpenTags = { navController.navigate(Routes.TAGS) },
            onOpenArchive = { navController.navigate(Routes.ARCHIVE) },
            onOpenTrash = { navController.navigate(Routes.TRASH) },
            onOpenOnboarding = { navController.navigate(Routes.ONBOARDING) },
          )
        }

        composable(Routes.ARCHIVE) {
          val viewModel: InboxViewModel = viewModel(
            key = "inbox-archive",
            factory = viewModelFactory { initializer { InboxViewModel(container, ItemScope.ARCHIVED) } },
          )
          ItemListScreen(
            viewModel = viewModel,
            title = "Archive",
            nowMillis = nowMillis,
            onOpenItem = { navController.navigate(Routes.editor(it)) },
            onAdd = { navController.navigate(Routes.editor()) },
            emptyTitle = "Archive is empty",
            emptyMessage = "Items you archive land here and stay searchable.",
          )
        }

        composable(Routes.TRASH) {
          val viewModel: InboxViewModel = viewModel(
            key = "inbox-trash",
            factory = viewModelFactory { initializer { InboxViewModel(container, ItemScope.TRASHED) } },
          )
          ItemListScreen(
            viewModel = viewModel,
            title = "Trash",
            nowMillis = nowMillis,
            onOpenItem = { navController.navigate(Routes.editor(it)) },
            onAdd = { navController.navigate(Routes.editor()) },
            emptyTitle = "Trash is empty",
            emptyMessage = "Deleted items wait here until you empty Trash.",
          )
        }

        composable(Routes.TAGS) {
          val viewModel: TagsViewModel = viewModel(
            factory = viewModelFactory { initializer { TagsViewModel(container) } },
          )
          TagsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }

        composable(Routes.EDITOR) { entry ->
          val itemId = entry.arguments?.getString("itemId")?.takeIf { it.isNotBlank() }
          val viewModel: NoteEditorViewModel = viewModel(
            key = "editor-${itemId ?: "new"}",
            factory = viewModelFactory { initializer { NoteEditorViewModel(container, itemId) } },
          )
          NoteEditorScreen(
            viewModel = viewModel,
            onClose = { navController.popBackStack() },
            onSaved = { savedId ->
              // A brand-new note becomes a real item: swap the "new" entry for that item's editor so
              // back returns to the list, not to an empty form.
              navController.navigate(Routes.editor(savedId)) {
                popUpTo(Routes.EDITOR) { inclusive = true }
              }
            },
            onOpenAttachment = { path, name, mime ->
              navController.navigate(Routes.viewer(path, name, mime))
            },
            onDeleted = {
              val id = viewModel.state.value.itemId
              if (id != null) {
                scope.launch {
                  val item = container.items.findById(id)
                  if (item != null) {
                    container.items.deletePermanently(listOf(id))
                    item.attachments.forEach { attachment -> container.store.delete(attachment.localPath) }
                    snackbar.showSnackbar("Deleted permanently")
                  }
                }
              }
              navController.popBackStack()
            },
          )
        }

        composable(Routes.COLLECTION) { entry ->
          val collectionId = entry.arguments?.getString("collectionId").orEmpty()
          val viewModel: CollectionDetailViewModel = viewModel(
            key = "collection-$collectionId",
            factory = viewModelFactory {
              initializer { CollectionDetailViewModel(container, collectionId) }
            },
          )
          CollectionDetailScreen(
            viewModel = viewModel,
            nowMillis = nowMillis,
            onBack = { navController.popBackStack() },
            onOpenItem = { navController.navigate(Routes.editor(it)) },
          )
        }

        composable(
          route = Routes.VIEWER,
          arguments = listOf(
            androidx.navigation.navArgument("path") { defaultValue = "" },
            androidx.navigation.navArgument("name") { defaultValue = "" },
            androidx.navigation.navArgument("mime") { defaultValue = "" },
          ),
        ) { entry ->
          val path = decodeArg(entry.arguments?.getString("path"))
          val name = decodeArg(entry.arguments?.getString("name"))
          val mime = decodeArg(entry.arguments?.getString("mime"))
          val bitmap = remember(path) {
            runCatching { platformActions.loadImagePreview(path) }.getOrNull()
          }
          ImageViewerScreen(
            fileName = name.ifBlank { "Image" },
            bitmap = bitmap,
            onClose = { navController.popBackStack() },
            onShare = { platformActions.shareFile(path, mime.ifBlank { "image/*" }, name) },
            onOpenExternally = { platformActions.openFile(path, mime.ifBlank { "image/*" }) },
          )
        }

        composable(Routes.ONBOARDING) {
          OnboardingScreen(
            onStart = {
              // Persist the choice: without this every cold start re-shows onboarding.
              scope.launch { container.settings.setOnboardingCompleted(true) }
              if (navController.previousBackStackEntry != null) {
                navController.popBackStack()
              } else {
                navController.navigate(TopDestination.Inbox.route) {
                  popUpTo(Routes.ONBOARDING) { inclusive = true }
                }
              }
            },
            onBack = if (navController.previousBackStackEntry != null) {
              { navController.popBackStack() }
            } else {
              null
            },
          )
        }
      }
    }
  }
}

/** Reverses [Routes.encode]: navigation arguments are base64url so paths and names stay safe. */
private fun decodeArg(raw: String?): String {
  if (raw.isNullOrBlank()) return ""
  return runCatching {
    kotlin.io.encoding.Base64.UrlSafe.decode(raw).decodeToString()
  }.getOrDefault("")
}

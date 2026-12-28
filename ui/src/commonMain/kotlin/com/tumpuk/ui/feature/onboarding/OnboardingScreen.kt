package com.tumpuk.ui.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tumpuk.ui.designsystem.Spacing
import com.tumpuk.ui.designsystem.TumpukCard
import com.tumpuk.ui.designsystem.TumpukIcons

/** First-run explanation: what Tumpuk does, what it stores, and what it never does. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
  onStart: () -> Unit,
  onBack: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier,
    topBar = {
      TopAppBar(
        title = { Text("How Tumpuk works") },
        navigationIcon = {
          if (onBack != null) {
            IconButton(onClick = onBack) { Icon(TumpukIcons.Back, contentDescription = "Back") }
          }
        },
      )
    },
  ) { padding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = Spacing.lg),
      verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
      Text("Save now. Organize later.", style = MaterialTheme.typography.displaySmall)
      Text(
        "Tumpuk is one inbox for the links, notes, images, and files you pick up all day.",
        style = MaterialTheme.typography.bodyLarge,
      )

      Principle(
        icon = TumpukIcons.Add,
        title = "Capture in two taps",
        body = "Share from any app or open Quick Save. Nothing asks you to pick a folder first.",
      )
      Principle(
        icon = TumpukIcons.Search,
        title = "Find it later",
        body = "Search titles, text, and links. Filter by type or favorite. Archive keeps the Inbox short.",
      )
      Principle(
        icon = TumpukIcons.Shield,
        title = "Stays on this device",
        body = "No account, no ads, no analytics SDKs. Attachments live in app-private storage. " +
          "You control exports.",
      )
      Principle(
        icon = TumpukIcons.Upload,
        title = "Your data is portable",
        body = "Export a single file you can inspect, and restore it with validation on the way back in.",
      )

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Button(onClick = onStart) { Text("Start saving") }
      }
      Text(
        "Trash keeps deleted items until you empty it. Nothing is discarded behind your back.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = Spacing.xxl),
      )
    }
  }
}

@Composable
private fun Principle(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  body: String,
) {
  TumpukCard(Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.padding(Spacing.md),
      horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
      verticalAlignment = Alignment.Top,
    ) {
      Icon(icon, contentDescription = null, modifier = Modifier.padding(end = Spacing.xs))
      Column {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
          body,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(top = Spacing.xxs),
        )
      }
    }
  }
}

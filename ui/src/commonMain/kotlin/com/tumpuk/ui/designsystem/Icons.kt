package com.tumpuk.ui.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Note
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Single place where Tumpuk's icon choices live. Using a named object keeps icon swaps to one file
 * and guarantees every icon-only control has a companion label or content description.
 */
object TumpukIcons {
  val Inbox: ImageVector = Icons.Filled.Inbox
  val Collections: ImageVector = Icons.AutoMirrored.Filled.List
  val Search: ImageVector = Icons.Filled.Search
  val Settings: ImageVector = Icons.Filled.Settings

  val Add: ImageVector = Icons.Filled.Add
  val Back: ImageVector = Icons.AutoMirrored.Filled.ArrowBack
  val Close: ImageVector = Icons.Filled.Close
  val More: ImageVector = Icons.Filled.MoreVert
  val Check: ImageVector = Icons.Filled.Check
  val CheckCircle: ImageVector = Icons.Filled.CheckCircle
  val Warning: ImageVector = Icons.Filled.Warning
  val Error: ImageVector = Icons.Filled.ErrorOutline
  val Info: ImageVector = Icons.Filled.Info
  val Refresh: ImageVector = Icons.Filled.Refresh
  val Offline: ImageVector = Icons.Filled.CloudOff

  val Link: ImageVector = Icons.Filled.Link
  val Note: ImageVector = Icons.Filled.Note
  val Text: ImageVector = Icons.Filled.TextFields
  val Image: ImageVector = Icons.Filled.Image
  val File: ImageVector = Icons.Filled.Description

  val Favorite: ImageVector = Icons.Filled.Favorite
  val FavoriteBorder: ImageVector = Icons.Filled.FavoriteBorder
  val Archive: ImageVector = Icons.Filled.Archive
  val Unarchive: ImageVector = Icons.Filled.Unarchive
  val Delete: ImageVector = Icons.Filled.Delete
  val Edit: ImageVector = Icons.Filled.Edit
  val OpenInNew: ImageVector = Icons.Filled.OpenInNew
  val Share: ImageVector = Icons.Filled.Share

  val Tag: ImageVector = Icons.AutoMirrored.Filled.Label
  val Folder: ImageVector = Icons.Filled.Folder
  val FolderOpen: ImageVector = Icons.Filled.FolderOpen
  val Sort: ImageVector = Icons.AutoMirrored.Filled.Sort
  val Grid: ImageVector = Icons.Filled.GridView

  val Palette: ImageVector = Icons.Filled.Palette
  val Storage: ImageVector = Icons.Filled.Storage
  val Shield: ImageVector = Icons.Filled.Shield
  val Upload: ImageVector = Icons.Filled.Upload
  val Person: ImageVector = Icons.Filled.Person
}

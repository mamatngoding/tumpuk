package com.tumpuk.ui.core

import com.tumpuk.core.data.repository.CollectionRepository
import com.tumpuk.core.data.repository.ItemRepository
import com.tumpuk.core.data.repository.TagRepository
import com.tumpuk.core.data.settings.SettingsRepository
import com.tumpuk.core.data.storage.AttachmentStore
import com.tumpuk.core.domain.BulkActions
import com.tumpuk.core.domain.CaptureItem
import com.tumpuk.core.domain.ExportBackup
import com.tumpuk.core.domain.ImportBackup
import com.tumpuk.core.domain.ItemActions
import com.tumpuk.core.domain.ItemAttachments
import com.tumpuk.core.domain.ItemLists
import com.tumpuk.core.model.IdGenerator
import com.tumpuk.core.model.TimeSource

/**
 * Manual dependency container for the shared app. The platform host builds one and passes it to
 * [com.tumpuk.ui.app.TumpukApp]. Keeping it explicit avoids a DI framework while still letting tests
 * swap every collaborator (AGENT.md 4.1: UI never touches the database directly).
 */
class AppContainer(
  val items: ItemRepository,
  val tags: TagRepository,
  val collections: CollectionRepository,
  val store: AttachmentStore,
  val settings: SettingsRepository,
  val ids: IdGenerator,
  val time: TimeSource,
  val appVersion: String,
) {
  val capture: CaptureItem by lazy { CaptureItem(items, tags, store, ids, time) }
  val itemActions: ItemActions by lazy { ItemActions(items, time) }
  val itemLists: ItemLists by lazy { ItemLists(items) }
  val bulkActions: BulkActions by lazy { BulkActions(items, tags, time) }
  val exportBackup: ExportBackup by lazy {
    ExportBackup(items, tags, collections, store, time, appVersion)
  }
  val importBackup: ImportBackup by lazy {
    ImportBackup(items, tags, collections, store, ids, time)
  }
  val itemAttachments: ItemAttachments by lazy {
    ItemAttachments(items, store, ids, time, maxAttachmentBytes)
  }

  /** Platform limit for one attachment; the picker and the domain check must agree. */
  var maxAttachmentBytes: Long = ItemAttachments.DEFAULT_MAX_FILE_BYTES
}

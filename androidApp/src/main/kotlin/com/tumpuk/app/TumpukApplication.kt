package com.tumpuk.app

import android.app.Application
import android.content.Context
import com.tumpuk.app.backup.BackupFileStore
import com.tumpuk.app.settings.DataStoreSettingsRepository
import com.tumpuk.app.share.ShareIntentReader
import com.tumpuk.app.storage.AndroidAttachmentStore
import com.tumpuk.app.storage.DatabaseFactory
import com.tumpuk.core.data.repository.RoomCollectionRepository
import com.tumpuk.core.data.repository.RoomItemRepository
import com.tumpuk.core.data.repository.RoomTagRepository
import com.tumpuk.core.model.TimeSource
import com.tumpuk.core.model.UuidGenerator
import com.tumpuk.ui.core.AppContainer
import com.tumpuk.ui.core.ShareIntake
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Process-wide wiring. One database, one attachment store, one settings store, one share intake.
 *
 * The Room instance is created lazily so answering a share intent never blocks the main thread on
 * database open or migration.
 */
class TumpukApplication : Application() {

  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  lateinit var container: AppContainer
    private set

  lateinit var shareIntake: ShareIntake
    private set

  lateinit var attachmentStore: AndroidAttachmentStore
    private set

  lateinit var shareIntentReader: ShareIntentReader
    private set

  lateinit var backupFileStore: BackupFileStore
    private set

  override fun onCreate() {
    super.onCreate()
    val database by lazy { DatabaseFactory.create(this) }
    attachmentStore = AndroidAttachmentStore(this)
    backupFileStore = BackupFileStore(this)
    shareIntentReader = ShareIntentReader(attachmentStore)

    val clock = TimeSource.System
    val ids = UuidGenerator
    container = AppContainer(
      items = RoomItemRepository(database),
      tags = RoomTagRepository(database, ids, clock),
      collections = RoomCollectionRepository(database, ids, clock),
      store = attachmentStore,
      settings = DataStoreSettingsRepository(this),
      ids = ids,
      time = clock,
      appVersion = BuildConfig.VERSION_NAME,
    )
    shareIntake = ShareIntake(container, appScope)
  }

  companion object {
    fun from(context: Context): TumpukApplication = context.applicationContext as TumpukApplication
  }
}

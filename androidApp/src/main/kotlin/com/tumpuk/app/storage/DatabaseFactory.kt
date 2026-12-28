package com.tumpuk.app.storage

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.tumpuk.core.data.database.TumpukDatabase
import com.tumpuk.core.data.database.TumpukDatabaseConstructor
import com.tumpuk.core.data.database.TumpukMigrations
import kotlinx.coroutines.Dispatchers

/**
 * Builds the single Room database instance.
 *
 * Migrations are explicit and destructive fallbacks are never registered (AGENT.md section 5), so a
 * missing migration fails loudly instead of wiping user data.
 */
object DatabaseFactory {

  fun create(context: Context): TumpukDatabase {
    val builder = Room.databaseBuilder<TumpukDatabase>(
      context = context.applicationContext,
      name = TumpukDatabase.FILE_NAME,
      factory = TumpukDatabaseConstructor::initialize,
    )
      .setDriver(BundledSQLiteDriver())
      .setQueryCoroutineContext(Dispatchers.IO)
    if (TumpukMigrations.ALL.isNotEmpty()) {
      builder.addMigrations(*TumpukMigrations.ALL)
    }
    return builder.build()
  }
}

package com.tumpuk.core.data.database

import androidx.room.migration.Migration

/**
 * Every schema change ships with a migration and a test that proves existing rows survive
 * (AGENT.md section 5). Destructive fallbacks are never registered.
 */
object TumpukMigrations {
  val ALL: Array<Migration> = emptyArray()
}

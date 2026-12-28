package com.tumpuk.core.data.database

import androidx.room.RoomDatabase
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection

/**
 * Runs [block] in a single immediate (write-locked) transaction.
 *
 * Room 2.7 removed the old `RoomDatabase.withTransaction` extension; the supported KMP path is the
 * writer connection plus an explicit transaction type.
 */
suspend fun <R> TumpukDatabase.writeTransaction(block: suspend () -> R): R =
  useWriterConnection { transactor -> transactor.immediateTransaction { block() } }

package com.quickify.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * The device-local database. Currently one table: the outbox of service requests
 * that have not reached the API yet.
 *
 * exportSchema is off because there is no migration history to track yet - the
 * app ships at version 1. Turn it on before the first schema change.
 */
@Database(
    entities = [PendingRequestEntity::class],
    version = 2,
    exportSchema = false
)
abstract class QuickifyDatabase : RoomDatabase() {
    abstract fun pendingRequestDao(): PendingRequestDao
}

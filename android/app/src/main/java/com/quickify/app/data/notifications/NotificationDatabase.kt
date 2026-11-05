package com.quickify.app.data.notifications

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [StoredNotification::class], version = 1, exportSchema = false)
abstract class NotificationDatabase : RoomDatabase() {
    abstract fun notificationDao(): NotificationDao
}

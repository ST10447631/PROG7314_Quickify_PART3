package com.quickify.app.data.notifications

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(notification: StoredNotification): Long

    @Query("SELECT * FROM notifications WHERE ownerUid = :uid ORDER BY receivedAt DESC")
    fun observe(uid: String): Flow<List<StoredNotification>>
}

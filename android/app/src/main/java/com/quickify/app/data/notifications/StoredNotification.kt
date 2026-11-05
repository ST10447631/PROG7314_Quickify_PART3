package com.quickify.app.data.notifications

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "notifications", indices = [Index("ownerUid")])
data class StoredNotification(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val title: String,
    val body: String,
    val requestId: String?,
    val receivedAt: Long
)

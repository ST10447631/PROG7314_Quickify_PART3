package com.quickify.app.data.notifications

import com.quickify.app.push.PushPayload
import com.quickify.app.ui.notifications.NotificationEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationRepository @Inject constructor(
    private val dao: NotificationDao
) {
    suspend fun record(id: String, uid: String, payload: PushPayload, receivedAt: Long): Boolean =
        dao.insert(
            StoredNotification(
                id = id,
                ownerUid = uid,
                title = payload.title,
                body = payload.body,
                requestId = payload.requestId,
                receivedAt = receivedAt
            )
        ) != ALREADY_STORED

    fun observe(uid: String): Flow<List<NotificationEvent>> =
        dao.observe(uid).map { rows ->
            rows.map {
                NotificationEvent(
                    id = it.id,
                    title = it.title,
                    description = it.body,
                    requestId = it.requestId,
                    timestampMillis = it.receivedAt
                )
            }
        }

    private companion object {
        const val ALREADY_STORED = -1L
    }
}

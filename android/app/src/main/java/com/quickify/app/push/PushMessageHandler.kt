package com.quickify.app.push

import com.quickify.app.auth.AuthRepository
import com.quickify.app.data.notifications.NotificationRepository
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PushMessageHandler @Inject constructor(
    private val authRepository: AuthRepository,
    private val notifications: NotificationRepository,
    private val notifier: PushNotifier
) {
    suspend fun handle(messageId: String?, payload: PushPayload?) {
        val uid = authRepository.currentUser?.uid ?: return
        if (payload == null) return
        val id = messageId ?: UUID.randomUUID().toString()
        val isNew = notifications.record(id, uid, payload, System.currentTimeMillis())
        if (isNew) notifier.show(id, payload)
    }
}

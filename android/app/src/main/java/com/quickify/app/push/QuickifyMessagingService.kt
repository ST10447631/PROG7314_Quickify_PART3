package com.quickify.app.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

@AndroidEntryPoint
class QuickifyMessagingService : FirebaseMessagingService() {

    @Inject
    lateinit var handler: PushMessageHandler

    @Inject
    lateinit var tokenSync: PushTokenSync

    override fun onNewToken(token: String) {
        tokenSync.upload(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val payload = PushPayload.from(message.data, message.notification?.title, message.notification?.body)
        runBlocking { handler.handle(message.messageId, payload) }
    }
}

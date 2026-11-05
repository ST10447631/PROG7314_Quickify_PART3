package com.quickify.app.di

import android.content.Context
import androidx.room.Room
import com.quickify.app.data.notifications.NotificationDao
import com.quickify.app.data.notifications.NotificationDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NotificationModule {

    @Provides
    @Singleton
    fun provideNotificationDatabase(@ApplicationContext context: Context): NotificationDatabase =
        Room.databaseBuilder(context, NotificationDatabase::class.java, "quickify_notifications.db").build()

    @Provides
    fun provideNotificationDao(database: NotificationDatabase): NotificationDao =
        database.notificationDao()
}

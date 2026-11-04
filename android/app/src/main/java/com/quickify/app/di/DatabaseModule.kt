package com.quickify.app.di

import android.content.Context
import androidx.room.Room
import com.quickify.app.data.local.PendingRequestDao
import com.quickify.app.data.local.QuickifyDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): QuickifyDatabase =
        Room.databaseBuilder(context, QuickifyDatabase::class.java, "quickify.db")
            // The outbox is a transient queue, not a record of truth: if a future
            // schema change makes the old table unreadable, losing undrained rows
            // is better than crashing on launch.
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun providePendingRequestDao(database: QuickifyDatabase): PendingRequestDao =
        database.pendingRequestDao()
}

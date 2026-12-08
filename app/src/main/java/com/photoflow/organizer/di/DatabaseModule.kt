package com.photoflow.organizer.di

import android.content.Context
import androidx.room.Room
import com.photoflow.organizer.data.dao.ActionHistoryDao
import com.photoflow.organizer.data.dao.AlbumDao
import com.photoflow.organizer.data.dao.PhotoDao
import com.photoflow.organizer.data.dao.SimilarGroupDao
import com.photoflow.organizer.data.database.PhotoFlowDatabase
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
    fun providePhotoFlowDatabase(
        @ApplicationContext context: Context
    ): PhotoFlowDatabase {
        return Room.databaseBuilder(
            context,
            PhotoFlowDatabase::class.java,
            PhotoFlowDatabase.DATABASE_NAME
        )
            .fallbackToDestructiveMigrationOnDowngrade()
            .build()
    }

    @Provides
    fun providePhotoDao(database: PhotoFlowDatabase): PhotoDao = database.photoDao()

    @Provides
    fun provideAlbumDao(database: PhotoFlowDatabase): AlbumDao = database.albumDao()

    @Provides
    fun provideActionHistoryDao(database: PhotoFlowDatabase): ActionHistoryDao =
        database.actionHistoryDao()

    @Provides
    fun provideSimilarGroupDao(database: PhotoFlowDatabase): SimilarGroupDao =
        database.similarGroupDao()
}

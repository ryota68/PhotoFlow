package com.photoflow.organizer.di

import com.photoflow.organizer.data.repository.AlbumRepositoryImpl
import com.photoflow.organizer.data.repository.OrganizeRepositoryImpl
import com.photoflow.organizer.data.repository.PhotoRepositoryImpl
import com.photoflow.organizer.data.repository.SettingsRepositoryImpl
import com.photoflow.organizer.data.repository.SimilarRepositoryImpl
import com.photoflow.organizer.data.repository.TrashRepositoryImpl
import com.photoflow.organizer.domain.repository.AlbumRepository
import com.photoflow.organizer.domain.repository.OrganizeRepository
import com.photoflow.organizer.domain.repository.PhotoRepository
import com.photoflow.organizer.domain.repository.SettingsRepository
import com.photoflow.organizer.domain.repository.SimilarRepository
import com.photoflow.organizer.domain.repository.TrashRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(
        impl: SettingsRepositoryImpl
    ): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindPhotoRepository(
        impl: PhotoRepositoryImpl
    ): PhotoRepository

    @Binds
    @Singleton
    abstract fun bindAlbumRepository(
        impl: AlbumRepositoryImpl
    ): AlbumRepository

    @Binds
    @Singleton
    abstract fun bindOrganizeRepository(
        impl: OrganizeRepositoryImpl
    ): OrganizeRepository

    @Binds
    @Singleton
    abstract fun bindTrashRepository(
        impl: TrashRepositoryImpl
    ): TrashRepository

    @Binds
    @Singleton
    abstract fun bindSimilarRepository(
        impl: SimilarRepositoryImpl
    ): SimilarRepository
}

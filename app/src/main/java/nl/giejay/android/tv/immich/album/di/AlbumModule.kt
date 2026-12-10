package nl.giejay.android.tv.immich.album.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import nl.giejay.android.tv.immich.album.AlbumRepository
import nl.giejay.android.tv.immich.album.ImmichAlbumRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AlbumModule {

    @Binds
    @Singleton
    abstract fun bindAlbumRepository(impl: ImmichAlbumRepository): AlbumRepository
}

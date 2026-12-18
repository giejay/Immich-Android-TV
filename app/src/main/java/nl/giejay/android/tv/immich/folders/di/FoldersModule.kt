package nl.giejay.android.tv.immich.folders.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import nl.giejay.android.tv.immich.folders.FoldersRepository
import nl.giejay.android.tv.immich.folders.ImmichFoldersRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class FoldersModule {

    @Binds
    @Singleton
    abstract fun bindFoldersRepository(impl: ImmichFoldersRepository): FoldersRepository
}

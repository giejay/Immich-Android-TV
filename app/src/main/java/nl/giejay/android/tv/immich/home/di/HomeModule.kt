package nl.giejay.android.tv.immich.home.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import nl.giejay.android.tv.immich.home.HomeRepository
import nl.giejay.android.tv.immich.home.ImmichHomeRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class HomeModule {

    @Binds
    @Singleton
    abstract fun bindHomeRepository(impl: ImmichHomeRepository): HomeRepository
}

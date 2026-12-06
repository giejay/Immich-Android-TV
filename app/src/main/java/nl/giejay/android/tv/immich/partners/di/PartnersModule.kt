package nl.giejay.android.tv.immich.partners.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import nl.giejay.android.tv.immich.partners.ImmichPartnersRepository
import nl.giejay.android.tv.immich.partners.PartnersRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PartnersModule {

    @Binds
    @Singleton
    abstract fun bindPartnersRepository(impl: ImmichPartnersRepository): PartnersRepository
}

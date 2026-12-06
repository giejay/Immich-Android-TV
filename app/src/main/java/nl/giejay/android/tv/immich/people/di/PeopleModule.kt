package nl.giejay.android.tv.immich.people.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import nl.giejay.android.tv.immich.people.ImmichPeopleRepository
import nl.giejay.android.tv.immich.people.PeopleRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PeopleModule {

    @Binds
    @Singleton
    abstract fun bindPeopleRepository(impl: ImmichPeopleRepository): PeopleRepository
}

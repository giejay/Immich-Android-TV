package nl.giejay.android.tv.immich.timeline.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import nl.giejay.android.tv.immich.timeline.ImmichTimelineRepository
import nl.giejay.android.tv.immich.timeline.TimelineRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class TimelineModule {

    @Binds
    @Singleton
    abstract fun bindTimelineRepository(impl: ImmichTimelineRepository): TimelineRepository
}

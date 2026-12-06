package nl.giejay.android.tv.immich.assets.feed.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import nl.giejay.android.tv.immich.assets.feed.AssetFeedRepository
import nl.giejay.android.tv.immich.assets.feed.ImmichAssetFeedRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AssetFeedModule {

    @Binds
    @Singleton
    abstract fun bindAssetFeedRepository(impl: ImmichAssetFeedRepository): AssetFeedRepository
}

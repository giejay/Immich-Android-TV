package nl.giejay.android.tv.immich.slider.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import nl.giejay.android.tv.immich.slider.ImmichPhotoDetailsRepository
import nl.giejay.android.tv.immich.slider.PhotoDetailsRepository

@Module
@InstallIn(SingletonComponent::class)
abstract class SliderModule {

    @Binds
    abstract fun bindPhotoDetailsRepository(impl: ImmichPhotoDetailsRepository): PhotoDetailsRepository
}

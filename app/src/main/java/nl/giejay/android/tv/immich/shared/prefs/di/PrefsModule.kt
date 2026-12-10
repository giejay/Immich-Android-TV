package nl.giejay.android.tv.immich.shared.prefs.di

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.SharedAppPreferences
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PrefsBindingsModule {
    @Binds
    @Singleton
    abstract fun bindAppPreferences(impl: SharedAppPreferences): AppPreferences
}

@Module
@InstallIn(SingletonComponent::class)
object PrefsModule {
    @Provides
    @Singleton
    fun provideSharedPreferences(@ApplicationContext context: Context): SharedPreferences =
        PreferenceManager.getDefaultSharedPreferences(context)
}

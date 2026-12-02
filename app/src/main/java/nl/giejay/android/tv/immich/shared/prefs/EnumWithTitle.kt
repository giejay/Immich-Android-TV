package nl.giejay.android.tv.immich.shared.prefs

import android.content.Context
import androidx.annotation.StringRes

interface EnumWithTitle {
    @get:StringRes
    val titleRes: Int

    fun getTitle(context: Context): String = context.getString(titleRes)
}

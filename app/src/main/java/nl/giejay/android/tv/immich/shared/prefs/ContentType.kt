package nl.giejay.android.tv.immich.shared.prefs

import androidx.annotation.StringRes
import nl.giejay.android.tv.immich.R

enum class ContentType(@StringRes override val titleRes: Int) : EnumWithTitle {
    ALL(R.string.content_type_all),
    IMAGE(R.string.content_type_image),
    VIDEO(R.string.content_type_video),
}

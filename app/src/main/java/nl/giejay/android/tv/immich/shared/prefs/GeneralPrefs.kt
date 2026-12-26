// Pref data objects intentionally use constant-style UPPER_SNAKE_CASE names whose lowercase
// simpleName forms the persisted SharedPreferences key contract.
@file:Suppress("ClassNaming")

package nl.giejay.android.tv.immich.shared.prefs

import android.app.AlertDialog
import android.content.SharedPreferences
import android.view.LayoutInflater
import android.widget.ImageView
import android.widget.TextView
import com.github.alexzhirkevich.customqrgenerator.QrData
import com.github.alexzhirkevich.customqrgenerator.vector.QrCodeDrawable
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.security.ApiKeyCipher

data object DISABLE_SSL_VERIFICATION : BooleanPref(
    defaultValue = false,
    titleRes = R.string.disable_ssl,
    summaryRes = R.string.disable_ssl_text,
) {
    override fun key(): String = "disableSSLVerification"
}

data object API_KEY : StringPref(
    defaultValue = "",
    titleRes = R.string.api_key_text,
    summaryRes = R.string.api_key_text,
) {
    override fun key(): String = "apiKey"

    // Encrypted at rest via ApiKeyCipher; fromPrefValue also needs the override since
    // PreferenceManager's eager subscription reads raw values through it, bypassing getValue().
    // Legacy-plaintext migration happens once in PreferenceManager.init(), not here - this stays
    // a pure decrypt so it's safe to call from a reactive callback.
    override fun getValue(sharedPreferences: SharedPreferences): String =
        fromPrefValue(sharedPreferences.getString(key(), defaultValue) ?: defaultValue)

    override fun fromPrefValue(prefValue: String): String = ApiKeyCipher.decryptOrAdoptLegacy(prefValue)

    override fun save(sharedPreferences: SharedPreferences, value: String) {
        super.save(sharedPreferences, toPrefValue(value))
    }

    override fun toPrefValue(value: String): String = ApiKeyCipher.encrypt(value)
}

// Id of the API key currently stored under API_KEY, when the companion minted it
// (OAuth sign-in). Empty when unknown: manual entry, demo mode, password-flow
// companions, and pre-Task-7 installs. An id alone cannot authenticate, so unlike
// the secret it is stored plain. Internal only — not shown in settings screens.
data object API_KEY_ID : StringPref(
    defaultValue = "",
) {
    override fun key(): String = "apiKeyId"
}

data object HOST_NAME : StringPref(
    defaultValue = "",
    titleRes = R.string.server_url_text,
    summaryRes = R.string.server_url_text,
) {
    override fun key(): String = "hostName"

    override fun save(sharedPreferences: SharedPreferences, value: String) {
        super.save(sharedPreferences, value.replace(Regex("/$"), ""))
    }
}

data object DEBUG_MODE : BooleanPref(
    defaultValue = false,
    titleRes = R.string.enable_debug_mode,
    summaryRes = R.string.enable_debug_mode_desc,
)

data object LOAD_BACKGROUND_IMAGE : BooleanPref(
    defaultValue = true,
    titleRes = R.string.load_selected_item_as_background,
    summaryRes = R.string.load_selected_item_as_background_desc,
)

// Glide's own default, so installs that never touch the setting keep their current behaviour.
const val DEFAULT_IMAGE_CACHE_SIZE_MB = 250

data object IMAGE_CACHE_SIZE_MB : IntListPref(
    defaultValue = DEFAULT_IMAGE_CACHE_SIZE_MB,
    titleRes = R.string.image_cache_size,
    summaryRes = R.string.image_cache_size_desc,
    titlesResourceId = R.array.image_cache_size_titles,
    valuesResourceId = R.array.image_cache_size_values,
)

data object HIDDEN_HOME_ITEMS : StringSetPref(defaultValue = emptySet())

data object USER_ID : ActionPref(
    keyOverride = null,
    titleRes = R.string.user_id,
    summaryRes = R.string.user_id_desc,
    onClick = { context, _ ->
        val userId = PreferenceManager.get(USER_ID)
        if (userId.isNotEmpty()) {
            val view = LayoutInflater.from(context).inflate(R.layout.dialog_user_id_qr, null)
            val qrImageView = view.findViewById<ImageView>(R.id.qrCode)
            val userIdTextView = view.findViewById<TextView>(R.id.userIdText)

            userIdTextView.text = userId
            qrImageView.setImageDrawable(QrCodeDrawable(QrData.Text(userId)))

            AlertDialog.Builder(context)
                .setView(view)
                .setPositiveButton(R.string.close) { dialog, _ -> dialog.dismiss() }
                .show()
        }
        true
    },
) {
    override fun key(): String = "user_id"

    override fun getValue(sharedPreferences: SharedPreferences): String =
        sharedPreferences.getString(key(), "") ?: ""

    override fun save(sharedPreferences: SharedPreferences, value: String) {
        sharedPreferences.edit().putString(key(), value).apply()
    }
}

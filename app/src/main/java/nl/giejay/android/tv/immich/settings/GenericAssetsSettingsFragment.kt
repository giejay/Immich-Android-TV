package nl.giejay.android.tv.immich.settings

import android.os.Bundle
import android.view.View
import androidx.preference.ListPreference
import androidx.preference.Preference
import arrow.core.Either
import nl.giejay.android.tv.immich.shared.prefs.ALL_ASSETS_SORTING
import nl.giejay.android.tv.immich.shared.prefs.FILTER_CONTENT_TYPE
import nl.giejay.android.tv.immich.shared.prefs.GenericAssetsSettingsScreen
import nl.giejay.android.tv.immich.shared.prefs.PrefScreen
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager

class GenericAssetsSettingsFragment : SettingsScreenFragment() {
    override fun getFragment(): SettingsInnerFragment = GenericAssetsInnerSettingsFragment()
}

class GenericAssetsInnerSettingsFragment : SettingsScreenFragment.SettingsInnerFragment() {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val context = requireContext()
        val sortingTitle = ALL_ASSETS_SORTING.getValue(PreferenceManager.sharedPreference).getTitle(context)
        val filterTitle = FILTER_CONTENT_TYPE.getValue(PreferenceManager.sharedPreference).getTitle(context)
        findPreference<ListPreference>(ALL_ASSETS_SORTING.key())!!.summary = sortingTitle
        findPreference<ListPreference>(FILTER_CONTENT_TYPE.key())!!.summary = filterTitle
    }

    override fun getLayout(): Either<Int, PrefScreen> = Either.Right(GenericAssetsSettingsScreen)

    override fun handlePreferenceClick(preference: Preference?): Boolean = false
}

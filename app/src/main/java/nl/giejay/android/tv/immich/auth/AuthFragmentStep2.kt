package nl.giejay.android.tv.immich.auth

import android.graphics.drawable.Drawable
import android.os.Bundle
import android.text.InputType
import android.widget.Toast
import androidx.leanback.app.GuidedStepSupportFragment
import androidx.leanback.widget.GuidanceStylist
import androidx.leanback.widget.GuidedAction
import androidx.leanback.widget.GuidedActionEditText
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.shared.guidedstep.GuidedStepUtil.addAction
import nl.giejay.android.tv.immich.shared.guidedstep.GuidedStepUtil.addCheckedAction
import nl.giejay.android.tv.immich.shared.guidedstep.GuidedStepUtil.addEditableAction
import nl.giejay.android.tv.immich.shared.prefs.API_KEY
import nl.giejay.android.tv.immich.shared.prefs.API_KEY_ID
import nl.giejay.android.tv.immich.shared.prefs.DEBUG_MODE
import nl.giejay.android.tv.immich.shared.prefs.DISABLE_SSL_VERIFICATION
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ALBUMS
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_PEOPLE
import nl.giejay.android.tv.immich.shared.prefs.normalizeHostName
import timber.log.Timber
import kotlin.collections.emptySet


data class AuthSettings(val hostName: String, val apiKey: String) {
    fun isValid(): Boolean {
        return PreferenceManager.isValid(hostName, apiKey)
    }
}

class AuthFragmentStep2 : GuidedStepSupportFragment() {
    private val ACTION_NAME = 0L
    private val ACTION_API_KEY = 1L
    private val ACTION_CHECK_CERTS = 2L
    private val ACTION_DEBUG_MODE = 3L
    private val ACTION_CONTINUE = 4L
    private val pinger = ServerPinger()
    private var serverCheck: Job? = null

    override fun onCreateGuidance(savedInstanceState: Bundle?): GuidanceStylist.Guidance {
        val icon: Drawable = requireContext().getDrawable(R.drawable.icon)!!
        return GuidanceStylist.Guidance(
            getString(R.string.app_name),
            getString(R.string.login_immich_description),
            "",
            icon
        )
    }

    override fun onCreateActions(actions: MutableList<GuidedAction>, savedInstanceState: Bundle?) {
        addEditableAction(
            actions,
            ACTION_NAME,
            getString(R.string.server_url_hint),
            PreferenceManager.hostName,
            InputType.TYPE_CLASS_TEXT
        )
        addEditableAction(
            actions,
            ACTION_API_KEY,
            getString(R.string.api_key_text),
            PreferenceManager.get(API_KEY),
            InputType.TYPE_CLASS_TEXT
        )
        addCheckedAction(
            actions,
            ACTION_CHECK_CERTS,
            getString(R.string.disable_ssl_verification),
            getString(R.string.disable_ssl_verification_desc),
            PreferenceManager.get(DISABLE_SSL_VERIFICATION)
        )
        addCheckedAction(
            actions,
            ACTION_DEBUG_MODE,
            getString(R.string.debug_mode),
            getString(R.string.debug_mode_desc),
            PreferenceManager.get(DEBUG_MODE)
        )
    }

    override fun onCreateButtonActions(
        actions: MutableList<GuidedAction>,
        savedInstanceState: Bundle?
    ) {
        super.onCreateButtonActions(actions, savedInstanceState)
        addAction(actions, ACTION_CONTINUE, getString(R.string.submit), "")
    }

    override fun onGuidedActionClicked(action: GuidedAction) {
        super.onGuidedActionClicked(action)
        val entry = AuthSettings(getState(ACTION_NAME), getState(ACTION_API_KEY))
        Timber.i("Clicked on ${action.title} in step 2, entry valid: ${entry.isValid()}")
        if (action.id == ACTION_CONTINUE) {
            if (entry.isValid()) {
                checkServerThenSignIn(entry)
            } else if (entry.hostName.isEmpty()) {
                Toast.makeText(activity, getString(R.string.enter_server_url), Toast.LENGTH_SHORT)
                    .show()
            } else if (entry.apiKey.isEmpty()) {
                Toast.makeText(
                    activity,
                    getString(R.string.enter_api_key),
                    Toast.LENGTH_LONG
                ).show()
            } else {
                Toast.makeText(activity, getString(R.string.enter_valid_server_url), Toast.LENGTH_SHORT)
                    .show()
            }
        }
    }

    private fun checkServerThenSignIn(entry: AuthSettings) {
        if (serverCheck?.isActive == true) return
        val disableSsl = findActionById(ACTION_CHECK_CERTS)?.isChecked == true
        val debugMode = findActionById(ACTION_DEBUG_MODE)?.isChecked == true
        val hostName = normalizeHostName(entry.hostName)
        showMessage(getString(R.string.server_check_in_progress))
        serverCheck = viewLifecycleOwner.lifecycleScope.launch {
            when (val result = pinger.check(hostName, disableSsl)) {
                ServerCheck.Reachable -> signIn(entry.copy(hostName = hostName), disableSsl, debugMode)
                is ServerCheck.Failed -> showMessage(serverCheckMessage(result))
            }
        }
    }

    // The guidance text stays on screen until the next attempt; a toast is easy to miss on a TV.
    private fun showMessage(message: String) {
        guidanceStylist.descriptionView?.text = message
    }

    private fun serverCheckMessage(result: ServerCheck.Failed): String = when (result) {
        ServerCheck.InvalidAddress -> getString(R.string.enter_valid_server_url)
        ServerCheck.NotImmich -> getString(R.string.server_check_not_immich)
        is ServerCheck.HttpError -> getString(R.string.server_check_http_error, result.code)
        ServerCheck.Unreachable -> getString(R.string.server_check_unreachable)
    }

    private fun signIn(entry: AuthSettings, disableSsl: Boolean, debugMode: Boolean) {
        PreferenceManager.save(SCREENSAVER_ALBUMS, emptySet())
        PreferenceManager.save(SCREENSAVER_PEOPLE, emptySet())
        PreferenceManager.save(API_KEY, entry.apiKey)
        PreferenceManager.save(HOST_NAME, entry.hostName)
        // Manually entered key was not minted by the companion: its id is unknown.
        PreferenceManager.save(API_KEY_ID, "")
        PreferenceManager.save(DISABLE_SSL_VERIFICATION, disableSsl)
        PreferenceManager.save(DEBUG_MODE, debugMode)
        findNavController().navigate(
            AuthFragmentStep2Directions.actionGlobalHomeFragment(),
            NavOptions.Builder().setPopUpTo(R.id.authFragment, true).build(),
        )
    }

    private fun getState(actionId: Long): String {
        // there really does not seem to be a better way to handle hardware keyboard input or for example: adb shell input text myText
        // https://github.com/giejay/Immich-Android-TV/issues/4
        val position = findActionPositionById(actionId)
        return getActionItemView(position)?.findViewById<GuidedActionEditText>(R.id.guidedactions_item_description)?.text.toString()
    }
}

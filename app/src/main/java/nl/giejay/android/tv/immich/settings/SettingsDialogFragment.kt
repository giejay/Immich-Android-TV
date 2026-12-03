package nl.giejay.android.tv.immich.settings

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.RelativeLayout
import androidx.activity.ComponentDialog
import androidx.fragment.app.DialogFragment
import dagger.hilt.android.AndroidEntryPoint
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.overlay.OverlayEditorFragment


@AndroidEntryPoint
class SettingsDialogFragment : DialogFragment() {

    override fun onCreateView(inflater: LayoutInflater,
                              container: ViewGroup?,
                              savedInstanceState: Bundle?): View {
        val args = SettingsDialogFragmentArgs.fromBundle(requireArguments())
        val settingsType = args.settingsType
        val v: View = inflater.inflate(R.layout.fragment_dialog, container, false)
        val fragment = when (settingsType) {
            TYPE_ALBUM_DETAILS -> {
                val frag = AlbumDetailsSettingsFragment()
                frag.arguments = requireArguments()
                frag
            }
            TYPE_GENERIC_ASSET_SETTINGS -> {
                GenericAssetsSettingsFragment()
            }
            TYPE_OVERLAY_EDITOR -> {
                val dialogArgs = requireArguments()
                OverlayEditorFragment().apply {
                    arguments = dialogArgs
                }
            }
            TYPE_APPEARANCE -> AppearanceFragment()
            else -> {
                val frag = PrefSettingsFragment()
                frag.arguments = requireArguments()
                frag
            }
        }
        if (args.fullscreen) {
            val holder = v.findViewById<View>(R.id.fragment_settings_holder)
            val params = holder.layoutParams ?: ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT)
            params.width = ViewGroup.LayoutParams.MATCH_PARENT
            holder.layoutParams = params
        }
        if (savedInstanceState == null) {
            childFragmentManager.beginTransaction().add(R.id.fragment_settings_holder, fragment)
                .commit()
        }
        return v
    }

    companion object {
        const val TYPE_ALBUM_DETAILS = "album_details"
        const val TYPE_GENERIC_ASSET_SETTINGS = "generic_asset_settings"
        const val TYPE_OVERLAY_EDITOR = "meta_data_customizer"
        const val TYPE_APPEARANCE = "appearance"
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {

        // the content
        val root = RelativeLayout(activity)
//        root.layoutParams = ViewGroup.LayoutParams(
//            200,
//            ViewGroup.LayoutParams.MATCH_PARENT
//        )

        // Use ComponentDialog so ComposeView children find ViewTreeLifecycleOwner & SavedStateRegistryOwner.
        val dialog = ComponentDialog(requireContext(), theme)
        val dialogWindow: Window? = dialog.window
        dialog.setContentView(root)
        dialogWindow!!.setBackgroundDrawable(ColorDrawable(Color.BLACK))
//        val params: WindowManager.LayoutParams = dialogWindow.attributes
//        params.height = ViewGroup.LayoutParams.MATCH_PARENT
//        dialogWindow.attributes = params
        dialogWindow.setGravity(Gravity.END)
        return dialog
    }

    override fun onStart() {
        super.onStart()
        val args = SettingsDialogFragmentArgs.fromBundle(requireArguments())
        if (args.fullscreen) {
            dialog?.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
    }
}

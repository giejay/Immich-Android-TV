package nl.giejay.android.tv.immich.home

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import nl.giejay.android.tv.immich.R

private const val SECTION_TAG_PREFIX = "shell_section_"

/**
 * Attaches the View-based section fragments (albums, folders, ...) to the container that the
 * Compose home screen hosts at `R.id.shell_section_container`.
 *
 * The container only exists while the home screen is composed, so no section fragment may outlive
 * it: a fragment left in [fragmentManager] is restored into a missing container when the home view
 * is recreated (coming back from another screen), which crashes. Callers must [removeAll] when the
 * view is destroyed.
 */
class SectionFragmentHost(private val fragmentManager: FragmentManager) {

    /** Shows [sectionId]'s fragment unless it is already attached. Immediate, not posted. */
    fun show(sectionId: String) {
        val tag = SECTION_TAG_PREFIX + sectionId
        if (fragmentManager.isStateSaved || fragmentManager.findFragmentByTag(tag) != null) return
        val fragment = createFragment(sectionId) ?: return
        fragmentManager.beginTransaction()
            .replace(R.id.shell_section_container, fragment, tag)
            .commitNowAllowingStateLoss()
    }

    /** Removes the attached section fragment, e.g. when a non-fragment destination is selected. */
    fun clear() {
        if (!fragmentManager.isStateSaved) removeAll()
    }

    /** Removes every section fragment, whatever the state; used when the container goes away. */
    fun removeAll() {
        val sections = fragmentManager.fragments.filter { it.tag?.startsWith(SECTION_TAG_PREFIX) == true }
        if (sections.isEmpty()) return
        fragmentManager.beginTransaction()
            .apply { sections.forEach { remove(it) } }
            .commitNowAllowingStateLoss()
    }

    private fun createFragment(sectionId: String): Fragment? =
        HomeSection.entries
            .firstOrNull { it.name == sectionId && it != HomeSection.SETTINGS }
            ?.createFragment()
}

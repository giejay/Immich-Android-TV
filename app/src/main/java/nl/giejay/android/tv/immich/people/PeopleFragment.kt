package nl.giejay.android.tv.immich.people

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.fragment.findNavController
import arrow.core.Either
import dagger.hilt.android.AndroidEntryPoint
import nl.giejay.android.tv.immich.album.SelectionType
import nl.giejay.android.tv.immich.api.ApiClient
import nl.giejay.android.tv.immich.api.model.Person
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.card.Card
import nl.giejay.android.tv.immich.home.HomeFragmentDirections
import nl.giejay.android.tv.immich.shared.fragment.VerticalCardGridFragment
import nl.giejay.android.tv.immich.shared.prefs.ACCENT_COLOR
import nl.giejay.android.tv.immich.shared.prefs.ALBUMS_SORTING
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.AppPreferences
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_PEOPLE
import nl.giejay.android.tv.immich.shared.prefs.StringSetPref
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeId
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import timber.log.Timber
import javax.inject.Inject

@AndroidEntryPoint
class PeopleFragment : VerticalCardGridFragment<Person>() {

    @Inject
    lateinit var appPreferences: AppPreferences

    private val peopleViewModel: PeopleViewModel by viewModels()
    private lateinit var selectionTypeKey: StringSetPref
    private val selectionType: SelectionType
        get() = arguments
            ?.getString("selectionType")
            ?.let { SelectionType.valueOf(it) }
            ?: SelectionType.SET_SCREENSAVER

    private val useComposePicker: Boolean
        get() = selectionMode && PreferenceManager.get(APP_THEME) != ThemeId.CLASSIC

    override fun fetchInitialItems() {
        if (!useComposePicker) super.fetchInitialItems()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        if (!useComposePicker) return super.onCreateView(inflater, container, savedInstanceState)
        peopleViewModel.configureSelection(selectionType)
        return createPeoplePickerComposeView(
            fragment = this,
            appPreferences = appPreferences,
            peopleViewModel = peopleViewModel,
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        if (useComposePicker) return
        super.onViewCreated(view, savedInstanceState)
        selectionTypeKey = SCREENSAVER_PEOPLE
        PreferenceManager.subscribe(ALBUMS_SORTING) {
            resortItems()
        }
    }

    override fun sortItems(items: List<Person>): List<Person> {
        if (selectionMode) {
            val sorted = items.sortedBy { it.name }
            val selected = sorted.filter { PreferenceManager.get(selectionTypeKey).contains(it.id.toString()) }
            val unselected = sorted.filter { !selected.contains(it) }
            return selected + unselected
        }
        return try {
            items.sortedBy { it.name }
        } catch (e: IllegalArgumentException) {
            Timber.e(e, "Could not sort using sorting order: name")
            items
        }
    }

    override suspend fun loadItems(
        apiClient: ApiClient,
        page: Int,
        pageCount: Int,
    ): Either<String, List<Person>> {
        if (page == startPage) {
            // no pagination possible yet!
            return apiClient.listPeople()
        }
        return Either.Right(emptyList())
    }

    override fun onItemSelected(card: Card, indexOf: Int) {
        val currentPeople = PreferenceManager.get(selectionTypeKey)
        if (card.selected) {
            PreferenceManager.save(selectionTypeKey, currentPeople + card.id)
        } else {
            PreferenceManager.save(selectionTypeKey, currentPeople - card.id)
        }
    }

    override fun onItemClicked(card: Card) {
        findNavController().navigate(
            HomeFragmentDirections.actionHomeFragmentToPersonAssetsFragment(
                card.id,
                card.title,
            ),
        )
    }

    override fun getBackgroundPicture(it: Person): String? {
        return null
    }

    override fun createCard(a: Person): Card {
        return Card(
            a.name ?: "Unknown",
            "",
            a.id.toString(),
            ApiUtil.getPersonThumbnail(a.id),
            ApiUtil.getPersonThumbnail(a.id),
            if (selectionMode) PreferenceManager.get(selectionTypeKey).contains(a.id.toString()) else false,
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (this.selectionMode) {
            val returnTo = arguments?.getString("returnTo")
            if (!returnTo.isNullOrBlank()) {
                findNavController().navigate(
                    HomeFragmentDirections.actionGlobalToSettingsDialog(returnTo),
                )
            }
        }
    }
}

private fun createPeoplePickerComposeView(
    fragment: PeopleFragment,
    appPreferences: AppPreferences,
    peopleViewModel: PeopleViewModel,
): View = ComposeView(fragment.requireContext()).apply {
    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
    setContent {
        val state by peopleViewModel.uiState.collectAsStateWithLifecycle()
        val themeId by appPreferences.observe(APP_THEME)
            .collectAsStateWithLifecycle(initialValue = appPreferences.get(APP_THEME))
        val accent by appPreferences.observe(ACCENT_COLOR)
            .collectAsStateWithLifecycle(initialValue = appPreferences.get(ACCENT_COLOR))
        ImmichTvTheme(theme = ThemeRegistry.resolve(themeId, accent)) {
            PeopleScreen(
                state = state,
                onAction = { action ->
                    if (action is PeopleAction.ToggleSelection) {
                        peopleViewModel.toggleSelection(action.personId)
                    } else {
                        peopleViewModel.onAction(action)
                    }
                },
                onOpenPerson = { _, _ -> },
            )
        }
    }
}

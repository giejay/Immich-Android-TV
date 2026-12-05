package nl.giejay.android.tv.immich.home

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.leanback.app.BrowseSupportFragment
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.ClassPresenterSelector
import androidx.leanback.widget.DividerPresenter
import androidx.leanback.widget.DividerRow
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRowPresenter
import androidx.leanback.widget.PageRow
import androidx.leanback.widget.PresenterSelector
import androidx.leanback.widget.Row
import androidx.leanback.widget.RowHeaderPresenter
import androidx.leanback.widget.SectionRow
import nl.giejay.android.tv.immich.ImmichApplication
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.shared.fragment.GridFragment
import nl.giejay.android.tv.immich.shared.prefs.HIDDEN_HOME_ITEMS
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import timber.log.Timber

class ClassicHomeFragment : BrowseSupportFragment() {
    private lateinit var mRowsAdapter: ArrayObjectAdapter
    private lateinit var rows: List<PageRow>
    val immichRowPresenter = ImmichRowPresenter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Timber.i("Loaded Classic Home")

        setupUi()
        loadData()

        mainFragmentRegistry.registerFragment(PageRow::class.java, PageRowFragmentFactory())
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        headersSupportFragment.setOnHeaderViewSelectedListener { _, row ->
            selectedPosition = row?.let { mRowsAdapter.indexOf(it) } ?: 0
            val name = row?.headerItem?.name ?: "-"
            if (name == getString(R.string.timeline)) {
                title = ""
                showTitle(false)
            } else {
                title = name
            }
        }

        headersSupportFragment.setOnHeaderClickedListener { _, row ->
            if (row.headerItem.name == getString(R.string.edit)) {
                immichRowPresenter.editMode = !immichRowPresenter.editMode
                if (immichRowPresenter.editMode) {
                    mRowsAdapter.clear()
                    mRowsAdapter.addAll(0, rows.filter { it.headerItem.name != getString(R.string.settings) })
                } else {
                    mRowsAdapter.clear()
                    mRowsAdapter.addAll(
                        0,
                        rows.filter { !PreferenceManager.itemInStringSet(it.headerItem.name, HIDDEN_HOME_ITEMS) },
                    )
                }
                adapter.notifyItemRangeChanged(0, mRowsAdapter.size())
            } else if (immichRowPresenter.editMode) {
                PreferenceManager.toggleStringSetItem(row.headerItem.name, HIDDEN_HOME_ITEMS)
                adapter.notifyItemRangeChanged(0, mRowsAdapter.size())
            } else {
                if (!this.isInHeadersTransition) {
                    this.startHeadersTransition(false)
                }
            }
        }
    }

    private fun setupUi() {
        headersState = HEADERS_ENABLED
        isHeadersTransitionOnBackEnabled = true
        brandColor = resources.getColor(android.R.color.black)
        title = ""
        showTitle(false)

        val sHeaderPresenter: PresenterSelector = ClassPresenterSelector()
            .addClassPresenter(DividerRow::class.java, DividerPresenter())
            .addClassPresenter(
                SectionRow::class.java,
                RowHeaderPresenter(),
            )
            .addClassPresenter(Row::class.java, immichRowPresenter)

        setHeaderPresenterSelector(sHeaderPresenter)
    }

    private fun loadData() {
        mRowsAdapter = ArrayObjectAdapter(ListRowPresenter())
        adapter = mRowsAdapter
        rows = createRows()
        mRowsAdapter.addAll(
            0,
            rows.filter { !PreferenceManager.itemInStringSet(it.headerItem.name, HIDDEN_HOME_ITEMS) },
        )
    }

    private fun createRows(): List<PageRow> =
        HEADERS.mapIndexed { index, header -> PageRow(HeaderItem(index.toLong(), header.name)) }

    private class PageRowFragmentFactory : FragmentFactory<Fragment>() {
        override fun createFragment(rowObj: Any): Fragment {
            val row = rowObj as Row
            Timber.i("Going to show page: ${row.headerItem.name}")
            return HEADERS[row.headerItem.id.toInt()].fragment()
        }
    }

    companion object {
        private val HEADERS: List<Header> = listOf(
            sectionHeader(HomeSection.SEARCH),
            sectionHeader(HomeSection.TIMELINE),
            sectionHeader(HomeSection.PARTNERS),
            sectionHeader(HomeSection.ALBUMS),
            sectionHeader(HomeSection.PHOTOS),
            sectionHeader(HomeSection.RANDOM),
            sectionHeader(HomeSection.PEOPLE),
            sectionHeader(HomeSection.RECENT),
            sectionHeader(HomeSection.SEASONAL),
            sectionHeader(HomeSection.FOLDERS),
            Header(ImmichApplication.appContext!!.getString(R.string.edit)) { GridFragment(hideProgressBar = true) },
            sectionHeader(HomeSection.SETTINGS),
        )

        private fun sectionHeader(section: HomeSection): Header = Header(
            name = ImmichApplication.appContext!!.getString(section.titleRes),
            fragment = { requireNotNull(section.createFragment()) },
        )
    }
}

class Header(val name: String, var show: Boolean = false, val fragment: () -> Fragment)

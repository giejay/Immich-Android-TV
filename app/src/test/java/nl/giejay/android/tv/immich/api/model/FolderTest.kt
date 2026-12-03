package nl.giejay.android.tv.immich.api.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FolderTest {

    private fun tree(): Folder {
        val root = Folder("", mutableListOf(), null)
        val library = Folder("library", mutableListOf(), root).also { root.children.add(it) }
        listOf("2024", "2025").forEach { year ->
            val yearFolder = Folder(year, mutableListOf(), library).also { library.children.add(it) }
            yearFolder.children.add(Folder("trip", mutableListOf(), yearFolder))
        }
        return root
    }

    @Test
    fun hashingAndPrintingANestedFolderDoesNotOverflowTheStack() {
        val root = tree()

        val folders = setOf(root) + root.children + root.children.flatMap { it.children }

        assertThat(folders).hasSize(1 + 1 + 2)
        assertThat(root.toString()).isEqualTo("Folder(, children=1)")
        assertThat(root.hashCode()).isEqualTo(tree().hashCode())
    }

    @Test
    fun foldersWithTheSameNameUnderDifferentParentsAreDifferent() {
        val library = tree().children.single()
        val (trip2024, trip2025) = library.children.map { it.children.single() }

        assertThat(trip2024.path).isEqualTo(trip2025.path)
        assertThat(trip2024).isNotEqualTo(trip2025)
        assertThat(setOf(trip2024, trip2025)).hasSize(2)
    }

    @Test
    fun hashCodeIsStableWhileChildrenAreAdded() {
        val root = tree()
        val library = root.children.single()
        val before = library.hashCode()

        library.children.add(Folder("2026", mutableListOf(), library))

        assertThat(library.hashCode()).isEqualTo(before)
    }
}

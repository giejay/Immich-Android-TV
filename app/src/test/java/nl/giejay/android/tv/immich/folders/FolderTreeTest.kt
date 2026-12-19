package nl.giejay.android.tv.immich.folders

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FolderTreeTest {

    @Test
    fun absolutePathsKeepTheirLeadingSlashOnEveryLevel() {
        val tree = buildFolderTree(listOf("/usr/photos/2023"))

        val usr = tree.children.single()
        assertThat(usr.name).isEqualTo("usr")
        assertThat(usr.fullPath).isEqualTo("/usr")
        val photos = usr.children.single()
        assertThat(photos.fullPath).isEqualTo("/usr/photos")
        assertThat(photos.children.single().fullPath).isEqualTo("/usr/photos/2023")
        assertThat(photos.children.single().isLeaf).isTrue()
    }

    @Test
    fun relativePathsStayRelative() {
        val tree = buildFolderTree(listOf("upload/user1/ab/cd"))

        assertThat(tree.children.single().fullPath).isEqualTo("upload")
        assertThat(tree.find("upload/user1/ab/cd")?.name).isEqualTo("cd")
        // No service adds a slash: /view/folder matches the reported string verbatim.
        assertThat(tree.find("/upload/user1/ab/cd")).isNull()
    }

    @Test
    fun sharedParentsMergeAndSiblingsAreSortedByName() {
        val tree = buildFolderTree(listOf("library/b/2024", "library/a/2025", "/library/c"))

        val library = tree.children.single()
        assertThat(library.name).isEqualTo("library")
        assertThat(library.children.map { it.name }).containsExactly("a", "b", "c").inOrder()
        assertThat(library.children.first().children.single().fullPath).isEqualTo("library/a/2025")
    }

    @Test
    fun blankPathsAndTrailingSlashesDoNotCreateEmptyFolders() {
        val tree = buildFolderTree(listOf("", "  ", "photos/2023/"))

        assertThat(tree.children.map { it.name }).containsExactly("photos")
        assertThat(tree.children.single().children.map { it.name }).containsExactly("2023")
    }

    @Test
    fun descendantPathsListsTheWholeSubtreeAndLeafPathsDropsItsParents() {
        val tree = buildFolderTree(listOf("/usr/a/2023", "/usr/b", "upload/x"))

        assertThat(tree.find("/usr")!!.descendantPaths())
            .containsExactly("/usr/a", "/usr/a/2023", "/usr/b")
        assertThat(leafFolderPaths(listOf("/usr", "/usr/a", "/usr/a/2023", "upload")))
            .containsExactly("/usr/a/2023", "upload")
    }

    @Test
    fun leafPathsKeepSiblingsThatOnlyShareAPrefix() {
        assertThat(leafFolderPaths(listOf("/photos/2023", "/photos/2023-trip", "/photos/2023/june")))
            .containsExactly("/photos/2023-trip", "/photos/2023/june").inOrder()
    }

    @Test
    fun leafPathsKeepTheServersOrderAndDuplicates() {
        assertThat(leafFolderPaths(listOf("upload/b", "upload/a", "upload", "upload/b")))
            .containsExactly("upload/b", "upload/a", "upload/b").inOrder()
    }

    @Test
    fun leafPathsTreatTheRootOfAbsolutePathsAsAParent() {
        assertThat(leafFolderPaths(listOf("", "/usr", "/usr/a"))).containsExactly("/usr/a")
    }

    @Test(timeout = 5_000)
    fun leafPathsOfAHugeLibraryFinishQuickly() {
        val paths = (0 until 200).flatMap { year ->
            listOf("/library/$year") + (0 until 250).map { album -> "/library/$year/album-$album" }
        }

        val leaves = leafFolderPaths(paths)

        assertThat(leaves).hasSize(200 * 250)
        assertThat(leaves).doesNotContain("/library/0")
    }
}

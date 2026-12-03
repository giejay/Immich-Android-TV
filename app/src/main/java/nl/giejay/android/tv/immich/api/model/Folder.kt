package nl.giejay.android.tv.immich.api.model

import java.io.Serializable

/**
 * A node in the folder tree: [children] point down and [parent] points up, so the tree is cyclic.
 * Not a data class, because the generated `equals`/`hashCode`/`toString` would follow both links
 * forever (StackOverflowError when folders are put in a set). Identity is the path from the root,
 * which is unique within a tree and does not change while children are added.
 */
class Folder(val path: String, val children: MutableList<Folder>, val parent: Folder?) : Serializable {
    private val pathFromRoot: List<String>
        get() = (parent?.pathFromRoot ?: emptyList()) + path

    override fun equals(other: Any?): Boolean = other is Folder && pathFromRoot == other.pathFromRoot

    override fun hashCode(): Int = pathFromRoot.hashCode()

    override fun toString(): String = "Folder(${getFullPath()}, children=${children.size})"

    fun hasPath(dir: String): Folder? {
        return children.find { it.path == dir }
    }

    fun getFullPath(): String {
        return getInnerFullPath(this)
    }

    private fun getInnerFullPath(folder: Folder): String {
        if (folder.parent != null) {
            val parentPath = getInnerFullPath(folder.parent)
            // If the parent is the root (empty path), and the current folder is also an empty path (from leading slash)
            if (parentPath.isEmpty() && folder.path.isEmpty()) {
                return "/"
            }
            // If parent path ends with slash, just append the path.
            if (parentPath.endsWith('/')) {
                return parentPath + folder.path
            }
            // Otherwise, add a slash.
            return "$parentPath/${folder.path}"
        }
        return folder.path
    }
}

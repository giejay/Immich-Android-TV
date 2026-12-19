package nl.giejay.android.tv.immich.folders

import androidx.compose.runtime.Immutable

/**
 * One folder in the library tree. [fullPath] is the exact path the server reported for this node
 * (the common prefix of every path below it), including a leading `/` when the server's paths had
 * one. `GET /view/folder?path=` matches that string verbatim, so normalising it — as the old
 * `Folder.getFullPath()` did for relative `upload/...` paths — would fetch the wrong assets.
 */
@Immutable
data class FolderNode(
    val name: String,
    val fullPath: String,
    val children: List<FolderNode> = emptyList(),
) {
    val isLeaf: Boolean get() = children.isEmpty()

    fun find(path: String): FolderNode? = when {
        fullPath == path -> this
        else -> children.firstNotNullOfOrNull { it.find(path) }
    }

    /** Every folder below this one, depth first; the node itself is not included. */
    fun descendantPaths(): List<String> = children.flatMap { listOf(it.fullPath) + it.descendantPaths() }
}

/**
 * Builds the tree from `GET /view/folder/unique-paths`. Paths keep their exact form: an absolute
 * `/usr/photos/2023` becomes `/usr` → `/usr/photos` → `/usr/photos/2023`, while a relative
 * `upload/u1/ab` becomes `upload` → `upload/u1` → `upload/u1/ab`.
 */
fun buildFolderTree(paths: List<String>): FolderNode {
    val root = FolderNodeBuilder(name = "", fullPath = "")
    paths.filter { it.isNotBlank() }.forEach { path ->
        val absolute = path.startsWith('/')
        var cursor = root
        var prefix = if (absolute) "/" else ""
        path.split('/').filter { it.isNotEmpty() }.forEachIndexed { index, segment ->
            prefix = if (index == 0) prefix + segment else "$prefix/$segment"
            cursor = cursor.child(segment, prefix)
        }
    }
    return root.toNode()
}

/**
 * Deepest paths of [paths], i.e. the folders that contain assets rather than only subfolders.
 *
 * Linear in the total path length: it collects every ancestor of every path once, instead of
 * comparing each path with every other one. Libraries have tens of thousands of folders, and the
 * pairwise version froze the home screen (ANR) while it loaded.
 */
fun leafFolderPaths(paths: List<String>): List<String> {
    val parents = HashSet<String>()
    paths.forEach { path ->
        var slash = path.indexOf('/')
        while (slash >= 0) {
            parents += path.substring(0, slash)
            slash = path.indexOf('/', slash + 1)
        }
    }
    return paths.filter { it !in parents }
}

private class FolderNodeBuilder(private val name: String, private val fullPath: String) {
    private val children = LinkedHashMap<String, FolderNodeBuilder>()

    fun child(name: String, fullPath: String): FolderNodeBuilder =
        children.getOrPut(name) { FolderNodeBuilder(name, fullPath) }

    fun toNode(): FolderNode = FolderNode(
        name = name,
        fullPath = fullPath,
        children = children.values
            .sortedBy { it.name.lowercase() }
            .map { it.toNode() },
    )
}

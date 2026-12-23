package nl.giejay.mediaslider.view

/** TEST BUILD ONLY (#358): ways to play a video that may be rotated, to compare on an affected TV. */
enum class RotatedVideoTest(val label: String, val surface: VideoSurface, val usesGpu: Boolean) {
    DIRECT("TEST 1 of 3", VideoSurface.SURFACE_VIEW, usesGpu = false),
    GPU_ROTATED("TEST 2 of 3", VideoSurface.SURFACE_VIEW, usesGpu = true),
    CURRENT_APP("TEST 3 of 3", VideoSurface.TEXTURE_VIEW, usesGpu = false),
    ;

    companion object {
        private var current = DIRECT
        private var isDone = false

        /** The next test once the current one has shown a picture or failed, else the current one. */
        fun next(): RotatedVideoTest {
            if (isDone) current = entries[(current.ordinal + 1) % entries.size]
            isDone = false
            return current
        }

        fun markDone() {
            isDone = true
        }
    }
}

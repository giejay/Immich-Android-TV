package nl.giejay.mediaslider.view

import androidx.viewpager.widget.ViewPager
import nl.giejay.mediaslider.config.SliderTransition

/** Drives page transitions on a [ViewPager] and invalidates stale fade callbacks on cancel. */
internal class PagerTransitionAnimator {

    private var fadeGeneration = 0

    internal interface PagerTarget {
        fun setPage(index: Int, smoothScroll: Boolean)
        fun cancelAlphaAnimation()
        fun fadeOut(durationMs: Long, onFinished: () -> Unit)
        fun fadeIn(durationMs: Long)
    }

    fun moveToPage(
        pager: ViewPager,
        index: Int,
        transition: SliderTransition,
        enableSlideAnimation: Boolean,
    ) = moveToPage(viewPagerTarget(pager), index, transition, enableSlideAnimation)

    internal fun moveToPage(
        target: PagerTarget,
        index: Int,
        transition: SliderTransition,
        enableSlideAnimation: Boolean,
    ) {
        fadeGeneration++
        target.cancelAlphaAnimation()
        when (transition) {
            SliderTransition.SLIDE -> target.setPage(index, enableSlideAnimation)
            SliderTransition.CUT -> target.setPage(index, false)
            SliderTransition.FADE -> fadeToPage(target, index)
        }
    }

    fun cancel(pager: ViewPager) = cancel(viewPagerTarget(pager))

    internal fun cancel(target: PagerTarget) {
        fadeGeneration++
        target.cancelAlphaAnimation()
    }

    private fun fadeToPage(target: PagerTarget, index: Int) {
        val generation = fadeGeneration
        target.fadeOut(FADE_OUT_MS) {
            if (generation != fadeGeneration) return@fadeOut
            target.setPage(index, false)
            target.fadeIn(FADE_IN_MS)
        }
    }

    private fun viewPagerTarget(pager: ViewPager): PagerTarget = object : PagerTarget {
        override fun setPage(index: Int, smoothScroll: Boolean) {
            pager.setCurrentItem(index, smoothScroll)
        }

        override fun cancelAlphaAnimation() {
            pager.animate().setListener(null).withEndAction(null).cancel()
            pager.alpha = 1f
        }

        override fun fadeOut(durationMs: Long, onFinished: () -> Unit) {
            pager.animate()
                .alpha(0f)
                .setDuration(durationMs)
                .withEndAction(onFinished)
                .start()
        }

        override fun fadeIn(durationMs: Long) {
            pager.animate()
                .alpha(1f)
                .setDuration(durationMs)
                .start()
        }
    }

    private companion object {
        const val FADE_OUT_MS = 180L
        const val FADE_IN_MS = 260L
    }
}

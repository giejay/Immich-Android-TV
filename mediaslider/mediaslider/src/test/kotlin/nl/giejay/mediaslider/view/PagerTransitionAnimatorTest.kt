package nl.giejay.mediaslider.view

import com.google.common.truth.Truth.assertThat
import nl.giejay.mediaslider.config.SliderTransition
import org.junit.Test

class PagerTransitionAnimatorTest {

    private val animator = PagerTransitionAnimator()
    private val target = FakePagerTarget()

    @Test
    fun slideAndCutDelegateSmoothScrollFlag() {
        animator.moveToPage(target, index = 2, transition = SliderTransition.SLIDE, enableSlideAnimation = true)
        animator.moveToPage(target, index = 3, transition = SliderTransition.SLIDE, enableSlideAnimation = false)
        animator.moveToPage(target, index = 4, transition = SliderTransition.CUT, enableSlideAnimation = true)

        assertThat(target.pageMoves).containsExactly(
            2 to true,
            3 to false,
            4 to false,
        ).inOrder()
    }

    @Test
    fun fadeSwitchesPageAndFadesBackInOnCompletion() {
        animator.moveToPage(target, index = 1, transition = SliderTransition.FADE, enableSlideAnimation = true)

        assertThat(target.pageMoves).isEmpty()
        assertThat(target.fadeInCount).isEqualTo(0)

        target.completePendingFadeOut()

        assertThat(target.pageMoves).containsExactly(1 to false)
        assertThat(target.fadeInCount).isEqualTo(1)
    }

    @Test
    fun newerPageMoveInvalidatesPreviousPendingFadeOut() {
        animator.moveToPage(target, index = 1, transition = SliderTransition.FADE, enableSlideAnimation = true)
        val staleEndAction = target.pendingFadeOut!!

        animator.moveToPage(target, index = 5, transition = SliderTransition.CUT, enableSlideAnimation = false)
        staleEndAction.invoke()

        assertThat(target.cancelCount).isEqualTo(2)
        assertThat(target.pageMoves).containsExactly(5 to false)
        assertThat(target.fadeInCount).isEqualTo(0)
    }

    @Test
    fun cancelInvalidatesPendingFadeOutCallback() {
        animator.moveToPage(target, index = 2, transition = SliderTransition.FADE, enableSlideAnimation = true)
        val staleEndAction = target.pendingFadeOut!!

        animator.cancel(target)
        staleEndAction.invoke()

        assertThat(target.cancelCount).isEqualTo(2)
        assertThat(target.pageMoves).isEmpty()
        assertThat(target.fadeInCount).isEqualTo(0)
    }

    private class FakePagerTarget : PagerTransitionAnimator.PagerTarget {
        val pageMoves = mutableListOf<Pair<Int, Boolean>>()
        var cancelCount = 0
        var fadeInCount = 0
        var pendingFadeOut: (() -> Unit)? = null

        override fun setPage(index: Int, smoothScroll: Boolean) {
            pageMoves += index to smoothScroll
        }

        override fun cancelAlphaAnimation() {
            cancelCount++
        }

        override fun fadeOut(durationMs: Long, onFinished: () -> Unit) {
            pendingFadeOut = onFinished
        }

        override fun fadeIn(durationMs: Long) {
            fadeInCount++
        }

        fun completePendingFadeOut() {
            val callback = pendingFadeOut
            pendingFadeOut = null
            callback?.invoke()
        }
    }
}

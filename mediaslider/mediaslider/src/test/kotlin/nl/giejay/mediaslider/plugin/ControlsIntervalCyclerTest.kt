package nl.giejay.mediaslider.plugin

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ControlsIntervalCyclerTest {

    @Test
    fun cyclesThroughPresetsInOrderAndWrapsAtEnd() {
        assertThat(ControlsIntervalCycler.nextInterval(2)).isEqualTo(3)
        assertThat(ControlsIntervalCycler.nextInterval(3)).isEqualTo(5)
        assertThat(ControlsIntervalCycler.nextInterval(6)).isEqualTo(8)
        assertThat(ControlsIntervalCycler.nextInterval(30)).isEqualTo(3)
    }
}

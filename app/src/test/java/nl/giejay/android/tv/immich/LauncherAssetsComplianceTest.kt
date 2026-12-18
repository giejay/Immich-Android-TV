package nl.giejay.android.tv.immich

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

class LauncherAssetsComplianceTest {

    @Test
    fun releaseBannerMatchesAndroidTvDimensionsAndHasNoAlpha() {
        val image = readAsset("main", "tv_banner.png")
        assertThat(image.width).isEqualTo(BANNER_WIDTH)
        assertThat(image.height).isEqualTo(BANNER_HEIGHT)
        assertThat(image.colorModel.hasAlpha()).isFalse()
    }

    @Test
    fun releaseLauncherIconMatchesAndroidTvDimensionsAndHasNoAlpha() {
        val image = readAsset("main", "ic_tv_launcher.png")
        assertThat(image.width).isEqualTo(ICON_SIZE)
        assertThat(image.height).isEqualTo(ICON_SIZE)
        assertThat(image.colorModel.hasAlpha()).isFalse()
    }

    @Test
    fun debugBannerAndIconMatchAndroidTvDimensionsAndHaveNoAlpha() {
        val banner = readAsset("debug", "tv_banner.png")
        assertThat(banner.width).isEqualTo(BANNER_WIDTH)
        assertThat(banner.height).isEqualTo(BANNER_HEIGHT)
        assertThat(banner.colorModel.hasAlpha()).isFalse()

        val icon = readAsset("debug", "ic_tv_launcher.png")
        assertThat(icon.width).isEqualTo(ICON_SIZE)
        assertThat(icon.height).isEqualTo(ICON_SIZE)
        assertThat(icon.colorModel.hasAlpha()).isFalse()
    }

    private fun readAsset(sourceSet: String, fileName: String): BufferedImage {
        val moduleRelative = File("src/$sourceSet/res/drawable-xhdpi/$fileName")
        val rootRelative = File("app/src/$sourceSet/res/drawable-xhdpi/$fileName")
        val file = if (moduleRelative.exists()) moduleRelative else rootRelative
        assertThat(file.exists()).isTrue()
        return ImageIO.read(file)
    }

    companion object {
        private const val BANNER_WIDTH = 320
        private const val BANNER_HEIGHT = 180
        private const val ICON_SIZE = 512
    }
}

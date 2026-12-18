package nl.giejay.android.tv.immich.ui.components

import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import com.bumptech.glide.Glide
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val MAX_DECODED_DIMENSION_PX = 640

/**
 * Loads Immich thumbnails through the app's configured Glide stack (`CustomGlideModule` with `x-api-key`).
 * Falls back cleanly to a themed surface + optional monogram in previews, Robolectric tests, or null URLs.
 */
@Composable
fun ImmichAsyncImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    fallbackLabel: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
    fallbackColor: Color? = null,
) {
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current
    var bitmap by remember(url) { mutableStateOf<Bitmap?>(null) }

    if (!url.isNullOrBlank() && !isInspection) {
        DisposableEffect(url, context) {
            val requestManager = runCatching { Glide.with(context.applicationContext) }.getOrNull()
            val target = object : CustomTarget<Bitmap>(MAX_DECODED_DIMENSION_PX, MAX_DECODED_DIMENSION_PX) {
                override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                    // Copy out of Glide's BitmapPool so Compose never draws a recycled bitmap on dispose.
                    val safeConfig = resource.config ?: Bitmap.Config.ARGB_8888
                    bitmap = resource.copy(safeConfig, false)
                }

                override fun onLoadCleared(placeholder: Drawable?) {
                    bitmap = null
                }
            }
            requestManager?.asBitmap()?.load(url)?.into(target)
            onDispose {
                requestManager?.clear(target)
            }
        }
    }

    val currentBitmap = bitmap
    if (currentBitmap != null) {
        Image(
            bitmap = currentBitmap.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
    } else {
        Box(
            modifier = modifier.background(fallbackColor ?: ImmichTheme.colors.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (!fallbackLabel.isNullOrBlank()) {
                Text(
                    text = fallbackLabel.take(2).uppercase(),
                    style = ImmichTheme.typography.subtitle,
                    color = ImmichTheme.colors.muted,
                )
            }
        }
    }
}

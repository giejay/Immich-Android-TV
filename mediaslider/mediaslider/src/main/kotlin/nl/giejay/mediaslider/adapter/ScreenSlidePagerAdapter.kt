package nl.giejay.mediaslider.adapter

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.View.GONE
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.Toast
import androidx.viewpager.widget.PagerAdapter
import com.bumptech.glide.Glide
import com.bumptech.glide.RequestBuilder
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.load.resource.bitmap.BitmapTransformation
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.zeuskartik.mediaslider.R
import nl.giejay.mediaslider.player.AmlogicSafeRenderersFactory
import nl.giejay.mediaslider.config.MediaSliderConfiguration
import nl.giejay.mediaslider.model.SliderItem
import nl.giejay.mediaslider.model.SliderItemType
import nl.giejay.mediaslider.model.SliderItemViewHolder
import nl.giejay.mediaslider.view.ExoPlayerListener
import nl.giejay.mediaslider.view.ExoPlayerView
import nl.giejay.mediaslider.view.TouchImageView
import nl.giejay.mediaslider.view.VideoSurface
import timber.log.Timber


class ScreenSlidePagerAdapter(private val context: Context,
                              private var items: List<SliderItemViewHolder>,
                              private val config: MediaSliderConfiguration,
                              private val currentIndex: () -> Int,
                              private val exoPlayerListener: ExoPlayerListener) : PagerAdapter() {
    private var imageView: TouchImageView? = null
    private val progressBars: MutableMap<Int, ProgressBar> = HashMap()
    private val failedPositions = mutableSetOf<String>()

    fun setItems(items: List<SliderItemViewHolder>) {
        this.items = items
        notifyDataSetChanged()
    }

    fun hideProgressBar(position: Int) {
        val progressBar = progressBars[position]
        if (progressBar != null) {
            progressBar.visibility = GONE
            progressBars.remove(position)
        }
    }

    override fun getItemPosition(`object`: Any): Int {
        return POSITION_NONE
    }

    @SuppressLint("UnsafeOptInUsageError")
    override fun instantiateItem(container: ViewGroup, position: Int): Any {
        val inflater = context.getSystemService(Context.LAYOUT_INFLATER_SERVICE) as LayoutInflater
        var view: View? = null
        val model = items[position]
        if (model.type == SliderItemType.IMAGE) {
            if (model.hasSecondaryItem()) {
                view = inflater.inflate(R.layout.image_double_item, container, false)
                loadImageIntoView(view, R.id.left_image, position, model.mainItem)
                loadImageIntoView(view, R.id.right_image, position, model.secondaryItem!!)
            } else {
                view = inflater.inflate(R.layout.image_item, container, false)
                loadImageIntoView(view, R.id.mBigImage, position, model.mainItem)
            }
        } else if (model.type == SliderItemType.VIDEO) {
            val videoView = ExoPlayerView(
                context,
                orientation = model.mainItem.orientation,
                surfaceViewFailed = failedPositions.contains(model.url),
            )
            view = videoView
            videoView.setupPlayer(config, AmlogicSafeRenderersFactory(context), exoPlayerListener) { player, error ->
                val shouldRetry = videoView.rotatedTest == null && videoView.videoSurface != VideoSurface.TEXTURE_VIEW &&
                        !failedPositions.contains(model.url)
                Timber.e(error,
                    "Player error at position $position for url ${model.url}. Already failed: ${failedPositions.contains(model.url)}." +
                            "Should retry: $shouldRetry. " +
                            "Current index: ${currentIndex()}. " +
                            "Video surface: ${videoView.videoSurface}. Error: ${error.message}")

                if (shouldRetry) {
                    model.url?.let { failedPositions.add(it) }
                    Timber.w("MediaCodec error at position $position, retrying with TextureView")
                    // Release the current player to avoid memory leaks
                    player.release()
                    // Trigger recreation of this item
                    notifyDataSetChanged()
                    true
                } else {
                    Toast.makeText(context, "${videoView.rotatedTest?.label.orEmpty()} Cannot play video: ${error.message}", Toast.LENGTH_LONG).show()
                    false
                }
            }
        }
        view?.tag = "view$position"
        container.addView(view)
        return view!!
    }

    private fun loadImageIntoView(
        imageRootLayout: View,
        imageViewResource: Int,
        position: Int,
        model: SliderItem,
    ) {
        imageView = imageRootLayout.findViewById(imageViewResource)
        val progressBar = imageRootLayout.findViewById<ProgressBar>(R.id.mProgressBar)
        if (progressBar != null) {
            progressBars[position] = progressBar
        }
        val transformation = config.image.glideTransformation.transform(context, config)
        val hasPreviewFallback = !config.image.isOnlyUseThumbnails && !model.thumbnailUrl.isNullOrBlank()
        val primaryUrl = if (config.image.isOnlyUseThumbnails) model.thumbnailUrl else model.url

        var glideLoader = Glide.with(context)
            .load(primaryUrl)
            .transform(transformation)
            .listener(
                createImageListener(
                    position = position,
                    hideOnFailure = !hasPreviewFallback,
                    errorMessage = "Could not fetch image: %s",
                ),
            )
        if (hasPreviewFallback) {
            glideLoader = glideLoader
                .thumbnail(createPreviewRequest(model.thumbnailUrl, transformation))
                .error(
                    createPreviewRequest(model.thumbnailUrl, transformation).listener(
                        createImageListener(
                            position = position,
                            hideOnFailure = true,
                            errorMessage = "Could not fetch fallback preview: %s",
                        ),
                    ),
                )
        }
        glideLoader.into(imageView!!)
    }

    private fun createPreviewRequest(
        thumbnailUrl: String?,
        transformation: BitmapTransformation,
    ): RequestBuilder<Drawable> =
        Glide.with(context)
            .load(thumbnailUrl)
            .transform(transformation)

    private fun createImageListener(
        position: Int,
        hideOnFailure: Boolean,
        errorMessage: String,
    ): RequestListener<Drawable> = object : RequestListener<Drawable> {
        override fun onLoadFailed(
            e: GlideException?,
            model: Any?,
            target: Target<Drawable>,
            isFirstResource: Boolean,
        ): Boolean {
            Timber.e(e, errorMessage, model)
            if (hideOnFailure) hideProgressBar(position)
            return false
        }

        override fun onResourceReady(
            resource: Drawable,
            model: Any,
            target: Target<Drawable>,
            dataSource: DataSource,
            isFirstResource: Boolean,
        ): Boolean {
            hideProgressBar(position)
            return false
        }
    }

    override fun getCount(): Int {
        return items.size
    }

    override fun isViewFromObject(view: View, o: Any): Boolean {
        return (view === o)
    }

    override fun destroyItem(container: ViewGroup, position: Int, `object`: Any) {
        val view = `object` as View
        if (view is ExoPlayerView) {
            view.releasePlayer()
        } else {
            val imageView = view.findViewById<View>(R.id.mBigImage)
            if (imageView != null) {
                Glide.with(context).clear(imageView)
            }
        }
        container.removeView(view)
    }
}
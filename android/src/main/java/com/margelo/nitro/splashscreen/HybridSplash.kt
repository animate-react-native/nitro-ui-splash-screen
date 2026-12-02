package com.margelo.nitro.splashscreen

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.margelo.nitro.renderer.AndroidHost
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A cover over the app: a view in the window's decor, over the Activity's content, a
 * colour edge to edge with an image, words or both in its middle. JavaScript puts it up
 * as it starts and takes it down once its first screen is ready.
 */
class HybridSplash : HybridSplashSpec() {
  // Set as `show` is called, not when the main thread gets to it, so JavaScript reads it true at once.
  override val isVisible: Boolean
    get() = Cover.wanted

  override fun show(config: SplashConfig) {
    if (Cover.wanted) return
    Cover.wanted = true
    main.post { Cover.show(config) }
  }

  override fun hide(duration: Double) {
    Cover.wanted = false
    main.post { Cover.hide(duration) }
  }

  companion object : HybridSplashSpec.Companion {
    private val main = Handler(Looper.getMainLooper())

    override fun constructor() = HybridSplash()
  }

  /** The one cover. All but `wanted` is touched only on the main thread. */
  private object Cover {
    @Volatile var wanted = false

    private val main = Handler(Looper.getMainLooper())
    private var view: FrameLayout? = null
    private var middle: View? = null
    private var breathing: ObjectAnimator? = null
    /** Counts covers, so an old cover's timeout or wait doesn't act on a newer one. */
    private var generation = 0

    fun show(config: SplashConfig) {
      if (view != null) return
      generation += 1
      val current = generation
      if (config.timeout > 0) {
        main.postDelayed(
          {
            if (generation == current) {
              wanted = false
              hide(0.3)
            }
          },
          (config.timeout * 1000).toLong(),
        )
      }
      install(config, current)
    }

    /**
     * JavaScript can start before the Activity is attached to the renderer (a debug build
     * loading its bundle does), so this looks again each frame until it is, or until the
     * cover is hidden or times out.
     */
    private fun install(config: SplashConfig, current: Int) {
      if (generation != current || view != null) return
      val activity: Activity? = try {
        AndroidHost.activity
      } catch (_: IllegalStateException) {
        null
      }
      val decor = activity?.window?.decorView as? ViewGroup
      if (activity == null || decor == null) {
        main.postDelayed({ install(config, current) }, 16)
        return
      }
      val density = activity.resources.displayMetrics.density
      val rgb = max(0.0, min(0xFFFFFF.toDouble(), config.background)).toInt()

      val cover = FrameLayout(activity).apply {
        setBackgroundColor(Color.rgb((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF))
        // Takes the touches while it's up, and sits over views that have an elevation.
        isClickable = true
        elevation = 10_000f
      }

      val drawable = if (config.image.isEmpty()) null else {
        val resources = activity.resources
        val id = sequenceOf("drawable", "mipmap")
          .map { resources.getIdentifier(config.image, it, activity.packageName) }
          .firstOrNull { it != 0 }
        if (id == null) null else activity.getDrawable(id)
      }
      val fills = drawable != null && config.resizeMode == SplashResizeMode.COVER
      if (fills) {
        cover.addView(
          ImageView(activity).apply {
            setImageDrawable(drawable)
            scaleType = ImageView.ScaleType.CENTER_CROP
          },
          FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
      }

      val stack = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
      }
      val margin = (24 * density).roundToInt()
      if (!fills && drawable != null && drawable.intrinsicWidth > 0) {
        val available = activity.resources.displayMetrics.widthPixels - 2 * margin
        // A drawable's own size is already in pixels for this screen's density.
        val asked = if (config.resizeMode == SplashResizeMode.CENTER) drawable.intrinsicWidth
        else (max(1.0, config.imageWidth) * density).roundToInt()
        val width = min(asked, available)
        val height = (width.toFloat() * drawable.intrinsicHeight / drawable.intrinsicWidth).roundToInt()
        stack.addView(
          ImageView(activity).apply {
            setImageDrawable(drawable)
            scaleType = ImageView.ScaleType.FIT_CENTER
          },
          LinearLayout.LayoutParams(width, height),
        )
      }
      if (config.title.isNotEmpty()) {
        val below = stack.childCount > 0
        stack.addView(
          TextView(activity).apply {
            text = config.title
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
          },
          LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            if (below) topMargin = (18 * density).roundToInt()
          },
        )
      }
      cover.addView(
        stack,
        FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER).apply {
          leftMargin = margin
          rightMargin = margin
        },
      )

      decor.addView(cover, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
      view = cover
      middle = stack

      if (config.breathe && ValueAnimator.areAnimatorsEnabled()) {
        breathing = ObjectAnimator.ofFloat(stack, View.ALPHA, 1f, 0.45f).apply {
          duration = 900
          repeatMode = ValueAnimator.REVERSE
          repeatCount = ValueAnimator.INFINITE
          interpolator = AccelerateDecelerateInterpolator()
          start()
        }
      }
    }

    fun hide(duration: Double) {
      generation += 1
      val cover = view ?: return
      val stack = middle
      view = null
      middle = null
      breathing?.cancel()
      breathing = null
      // Touches go to the app from the moment it starts to show.
      cover.isClickable = false
      val millis = (max(0.0, duration) * 1000).toLong()
      stack?.animate()?.scaleX(1.12f)?.scaleY(1.12f)?.setDuration(millis)?.setInterpolator(DecelerateInterpolator())?.start()
      cover.animate()
        .alpha(0f)
        .setDuration(millis)
        .setInterpolator(DecelerateInterpolator())
        .withEndAction { (cover.parent as? ViewGroup)?.removeView(cover) }
        .start()
    }
  }
}

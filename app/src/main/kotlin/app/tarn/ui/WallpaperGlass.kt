package app.tarn.ui

import android.app.Activity
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.graphics.drawable.Drawable
import android.graphics.drawable.DrawableWrapper
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.ViewTreeObserver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import app.tarn.data.Settings
import java.util.Locale
import java.util.function.Consumer
import kotlin.math.roundToInt

/** Blurs the phone's wallpaper, which apps can't read, so only Android itself can do it. */
interface WallpaperGlass {
    /** False before Android 12, on phones without this blur, and while battery saver turns it off. */
    val available: Boolean

    /** True on phones that likely blur behind the whole window, even when only a part of it asks for that. */
    val blursAll: Boolean

    /** The brightness of the wallpaper's main colours, from darkest to brightest. */
    val greys: Pair<Float, Float>

    /** Blurs the wallpaper between two shares of the screen's width. A [radius] of 0 stops it. */
    fun cover(from: Float, to: Float, radius: Int)
}

private object NoGlass : WallpaperGlass {
    override val available = false
    override val blursAll = false
    override val greys = 0f to 1f
    override fun cover(from: Float, to: Float, radius: Int) = Unit
}

/** Whether the phone blurs the wallpaper. If not, the glass is milky, which follows the chosen width on every phone. */
fun WallpaperGlass.blursFor(settings: Settings) = available && (settings.phoneBlur ?: !blursAll)

/**
 * A OnePlus 15 was reported to frost the full width whatever was chosen. These makers share one system.
 * Nothing in Android tells whether a phone does this, so the settings have a switch as well.
 */
fun blursWholeWindow(maker: String) = maker.lowercase(Locale.ROOT) in setOf("oneplus", "oppo", "realme")

val LocalWallpaperGlass = staticCompositionLocalOf<WallpaperGlass> { NoGlass }

/** Uses the blur behind [activity]'s window. Listens between [start] and [stop]. */
class WindowGlass(private val activity: Activity) : WallpaperGlass {
    override var available by mutableStateOf(false)
        private set
    override val blursAll = blursWholeWindow(Build.MANUFACTURER)
    override var greys by mutableStateOf(0f to 1f)
        private set

    private var from = 0f
    private var to = 1f
    private var radius = 0

    private val manager = WallpaperManager.getInstance(activity)
    private val blurListener = Consumer<Boolean> { available = it }
    private var coloursListener: WallpaperManager.OnColorsChangedListener? = null

    // Android makes the blurred layer anew at times, so its place is checked before each frame.
    private val beforeDraw = ViewTreeObserver.OnPreDrawListener {
        place()
        true
    }

    fun start() {
        activity.window.decorView.viewTreeObserver.addOnPreDrawListener(beforeDraw)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            available = activity.windowManager.isCrossWindowBlurEnabled
            activity.windowManager.addCrossWindowBlurEnabledListener(blurListener)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            val listener = WallpaperManager.OnColorsChangedListener { colours, which ->
                if (which and WallpaperManager.FLAG_SYSTEM != 0) greys = greysOf(colours)
            }
            coloursListener = listener
            manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
            greys = greysOf(runCatching { manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull())
        }
    }

    fun stop() {
        activity.window.decorView.viewTreeObserver.removeOnPreDrawListener(beforeDraw)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) activity.windowManager.removeCrossWindowBlurEnabledListener(blurListener)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) coloursListener?.let(manager::removeOnColorsChangedListener)
        coloursListener = null
    }

    override fun cover(from: Float, to: Float, radius: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        this.from = from
        this.to = to
        if (radius != this.radius) {
            this.radius = radius
            activity.window.setBackgroundBlurRadius(radius)
        }
        place()
    }

    private fun place() {
        val decor = activity.window.decorView
        if (radius > 0 && decor.background.keepBlurWithin(from, to, decor.width)) decor.invalidate()
    }
}

/**
 * Android blurs behind the whole window: it puts a blurred layer under the window's own background.
 * This narrows that layer to a part of the [width]. Without such a layer it does nothing.
 * Returns true if it changed something.
 */
fun Drawable?.keepBlurWithin(from: Float, to: Float, width: Int): Boolean {
    val layers = (if (this is DrawableWrapper) drawable else this) as? LayerDrawable ?: return false
    if (layers.numberOfLayers != 2 || width <= 0) return false
    val left = (from * width).roundToInt()
    val right = ((1 - to) * width).roundToInt()
    if (layers.getLayerInsetLeft(0) == left && layers.getLayerInsetRight(0) == right) return false
    layers.setLayerInset(0, left, 0, right, 0)
    // New insets only count once the bounds change.
    val bounds = layers.copyBounds()
    layers.setBounds(0, 0, 0, 0)
    layers.bounds = bounds
    return true
}

private fun greysOf(colours: WallpaperColors?): Pair<Float, Float> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 || colours == null) return 0f to 1f
    val greys = listOfNotNull(colours.primaryColor, colours.secondaryColor, colours.tertiaryColor).map { Color(it.toArgb()).grey }
    return greys.min() to greys.max()
}

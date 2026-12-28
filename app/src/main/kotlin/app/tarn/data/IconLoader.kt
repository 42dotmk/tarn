package app.tarn.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.UserManager
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.tarn.core.AppEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * An icon ready to draw. A [glyph] is a one-colour shape on transparency, to be tinted by the theme;
 * anything else is full artwork that already fills the icon shape.
 */
data class AppIcon(val image: ImageBitmap, val glyph: Boolean)

/** Draws icons off the main thread and keeps the recent ones. */
class IconLoader(context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val packages = context.packageManager
    private val density = context.resources.displayMetrics.densityDpi
    private val size = (ICON_DP * context.resources.displayMetrics.density).toInt()
    private val cache = LruCache<String, AppIcon>(300)

    fun cached(app: AppEntry, mono: Boolean): AppIcon? = cache.get(cacheKey(app, mono))

    suspend fun load(app: AppEntry, mono: Boolean): AppIcon? = cached(app, mono) ?: withContext(Dispatchers.IO) {
        runCatching {
            val user = users.getUserForSerialNumber(app.userSerial)
            val intent = Intent().setComponent(ComponentName(app.packageName, app.className))
            val drawable = launcherApps.resolveActivity(intent, user)?.getIcon(density) ?: packages.defaultActivityIcon
            render(drawable, mono)
        }.getOrNull()?.also { cache.put(cacheKey(app, mono), it) }
    }

    /**
     * For the monochrome theme, prefers the one-colour layer the app itself ships (Android 13 and up).
     * Apps without one keep their artwork, which the theme then draws in greys.
     */
    private fun render(drawable: Drawable, mono: Boolean): AppIcon {
        if (drawable !is AdaptiveIconDrawable) return AppIcon(bitmap { drawable.fill(it) }, glyph = false)
        if (mono && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            drawable.monochrome?.let { layer -> return AppIcon(bitmap { layer.fillLayer(it) }, glyph = true) }
        }
        return AppIcon(
            bitmap { canvas ->
                drawable.background?.fillLayer(canvas)
                drawable.foreground?.fillLayer(canvas)
            },
            glyph = false,
        )
    }

    private fun bitmap(draw: (Canvas) -> Unit): ImageBitmap =
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }.asImageBitmap()

    private fun Drawable.fill(canvas: Canvas) {
        setBounds(0, 0, size, size)
        draw(canvas)
    }

    /** Adaptive layers are 108 units wide, of which the middle 72 show. */
    private fun Drawable.fillLayer(canvas: Canvas) {
        val bleed = size / 4
        setBounds(-bleed, -bleed, size + bleed, size + bleed)
        draw(canvas)
    }

    private fun cacheKey(app: AppEntry, mono: Boolean) = "${app.key}|${app.revision}|$mono"

    private companion object {
        const val ICON_DP = 44
    }
}

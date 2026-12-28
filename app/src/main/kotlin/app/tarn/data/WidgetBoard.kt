package app.tarn.data

import android.app.Activity
import android.app.ActivityOptions
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import android.os.UserManager
import android.util.Log
import android.util.SizeF
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.text.Collator
import kotlin.math.hypot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A widget some app offers. */
class WidgetOffer(
    val appLabel: String,
    val label: String,
    val isWork: Boolean,
    val userSerial: Long,
    val provider: AppWidgetProviderInfo,
) {
    val key: String get() = "${provider.provider.flattenToString()}#$userSerial"
}

/** What the screens need to know about widgets. */
interface WidgetSource {
    /** Goes up when apps with widgets come, go or change. */
    val revision: Int
    suspend fun offers(): List<WidgetOffer>
    suspend fun preview(offer: WidgetOffer): ImageBitmap?

    /** The live widget, or null if its app is gone. */
    fun view(id: Int, onHold: () -> Unit): View?
    fun resized(id: Int, widthDp: Int, heightDp: Int)
    fun canSetUp(id: Int): Boolean
}

/** Hosts other apps' widgets for one activity. */
class WidgetBoard(private val activity: Activity) : WidgetSource {
    private val manager = AppWidgetManager.getInstance(activity)
    private val users = activity.getSystemService(UserManager::class.java)
    private val launcherApps = activity.getSystemService(LauncherApps::class.java)

    /** Kept while other screens show, so that coming home doesn't build every widget again. */
    private val views = mutableMapOf<Int, WidgetView>()

    override var revision by mutableIntStateOf(0)
        private set

    private val host = object : AppWidgetHost(activity.applicationContext, HOST_ID) {
        override fun onCreateView(context: Context, id: Int, info: AppWidgetProviderInfo?): AppWidgetHostView = WidgetView(context)
        override fun onProvidersChanged() {
            revision++
        }
    }

    fun start() {
        runCatching { host.startListening() }.onFailure { Log.w(TAG, "Widgets may be out of date", it) }
    }

    fun stop() {
        runCatching { host.stopListening() }.onFailure { Log.w(TAG, "Could not pause widgets", it) }
    }

    override suspend fun offers(): List<WidgetOffer> = withContext(Dispatchers.IO) {
        val collator = Collator.getInstance()
        launcherApps.profiles.flatMap { user ->
            manager.getInstalledProvidersForProfile(user)
                .filter { it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 }
                .filter { Build.VERSION.SDK_INT < 28 || it.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER == 0 }
                .mapNotNull { info ->
                    runCatching {
                        val app = launcherApps.getApplicationInfo(info.provider.packageName, 0, user)
                        WidgetOffer(
                            app.loadLabel(activity.packageManager).toString(),
                            info.loadLabel(activity.packageManager).orEmpty(),
                            user != Process.myUserHandle(),
                            users.getSerialNumberForUser(user),
                            info,
                        )
                    }.getOrNull()
                }
        }.sortedWith(Comparator<WidgetOffer> { a, b -> collator.compare(a.appLabel, b.appLabel) }.thenBy { it.isWork }.thenBy { it.label })
    }

    override suspend fun preview(offer: WidgetOffer): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val density = activity.resources.displayMetrics.densityDpi
            val drawable = offer.provider.loadPreviewImage(activity, density) ?: offer.provider.loadIcon(activity, density)
            val most = PREVIEW_DP * activity.resources.displayMetrics.density
            val scale = minOf(1f, most / drawable.intrinsicWidth, most / drawable.intrinsicHeight)
            val width = (drawable.intrinsicWidth * scale).toInt().coerceAtLeast(1)
            val height = (drawable.intrinsicHeight * scale).toInt().coerceAtLeast(1)
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                drawable.setBounds(0, 0, width, height)
                drawable.draw(Canvas(it))
            }.asImageBitmap()
        }.getOrNull()
    }

    override fun view(id: Int, onHold: () -> Unit): View? {
        val info = manager.getAppWidgetInfo(id)
        if (info == null) {
            views.remove(id)
            return null
        }
        val view = views.getOrPut(id) { host.createView(activity, id, info) as WidgetView }
        view.onHold = onHold
        (view.parent as? ViewGroup)?.removeView(view)
        return view
    }

    override fun resized(id: Int, widthDp: Int, heightDp: Int) {
        val view = views[id] ?: return
        if (view.told == widthDp to heightDp) return
        view.told = widthDp to heightDp
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            view.updateAppWidgetSize(Bundle(), listOf(SizeF(widthDp.toFloat(), heightDp.toFloat())))
        } else {
            @Suppress("DEPRECATION")
            view.updateAppWidgetSize(null, widthDp, heightDp, widthDp, heightDp)
        }
    }

    override fun canSetUp(id: Int): Boolean {
        val info = manager.getAppWidgetInfo(id) ?: return false
        return Build.VERSION.SDK_INT >= 28 && info.configure != null &&
            info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE != 0
    }

    fun allocate(): Int = host.allocateAppWidgetId()

    /** False when the user has to allow it first, through [askToBind]. */
    fun bind(id: Int, offer: AppWidgetProviderInfo): Boolean =
        runCatching { manager.bindAppWidgetIdIfAllowed(id, offer.profile, offer.provider, null) }
            .onFailure { Log.w(TAG, "Could not add the widget", it) }
            .getOrDefault(false)

    fun askToBind(id: Int, offer: AppWidgetProviderInfo): Intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, offer.provider)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, offer.profile)

    /** Whether the widget must be set up in its own app before it shows anything. */
    fun mustSetUp(id: Int): Boolean {
        val info = manager.getAppWidgetInfo(id) ?: return false
        val optional = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
        return info.configure != null && !optional
    }

    /** Opens the widget's own set-up screen; the answer arrives in the activity's onActivityResult. */
    fun setUp(id: Int, requestCode: Int): Boolean = runCatching {
        val options = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            @Suppress("DEPRECATION") // The replacement came with Android 16.
            val mode = if (Build.VERSION.SDK_INT >= 36) ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
            else ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
            ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(mode).toBundle()
        } else null
        host.startAppWidgetConfigureActivityForResult(activity, id, 0, requestCode, options)
    }.onFailure { Log.w(TAG, "Could not open the widget's set-up", it) }.isSuccess

    /** The height the widget asks for, within reason for a phone screen. */
    fun firstHeight(id: Int): Int {
        val pixels = manager.getAppWidgetInfo(id)?.minHeight ?: 0
        return (pixels / activity.resources.displayMetrics.density).toInt().coerceIn(80, 320)
    }

    fun delete(id: Int) {
        views.remove(id)
        host.deleteAppWidgetId(id)
    }

    private companion object {
        const val HOST_ID = 1
        const val PREVIEW_DP = 160
        const val TAG = "Tarn"
    }
}

/** A widget that can be held anywhere, even on its buttons. */
internal class WidgetView(context: Context) : AppWidgetHostView(context) {
    var onHold: () -> Unit = {}

    /** The size last reported to the widget's app. */
    var told: Pair<Int, Int>? = null

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var startX = 0f
    private var startY = 0f
    private var held = false
    private val hold = Runnable {
        held = true
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        parent?.requestDisallowInterceptTouchEvent(true)
        // Lets go of whatever the finger was pressing inside the widget.
        val now = SystemClock.uptimeMillis()
        val cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, startX, startY, 0)
        super.dispatchTouchEvent(cancel)
        cancel.recycle()
        onHold()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                held = false
                startX = event.x
                startY = event.y
                postDelayed(hold, ViewConfiguration.getLongPressTimeout().toLong())
            }
            MotionEvent.ACTION_MOVE ->
                if (hypot(event.x - startX, event.y - startY) > slop) removeCallbacks(hold)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> removeCallbacks(hold)
        }
        if (!held) super.dispatchTouchEvent(event)
        return true
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(hold)
        super.onDetachedFromWindow()
    }
}

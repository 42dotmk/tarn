package app.tarn.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The current time, brought up to date every minute while the screen is on. */
class Minutes(context: Context) {
    private val state = MutableStateFlow(System.currentTimeMillis())
    val now: StateFlow<Long> = state.asStateFlow()

    init {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = refresh()
        }
        // These are all protected system broadcasts, so no export flag is needed.
        context.registerReceiver(receiver, IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        })
    }

    fun refresh() {
        state.value = System.currentTimeMillis()
    }
}

package app.tarn

import android.app.Application
import app.tarn.data.AppRepository
import app.tarn.data.BackgroundStore
import app.tarn.data.IconLoader
import app.tarn.data.SettingsStore

class TarnApp : Application() {
    val settings by lazy { SettingsStore(this) }
    val apps by lazy { AppRepository(this) }
    val backgrounds by lazy { BackgroundStore(this) }
    val icons by lazy { IconLoader(this) }
}

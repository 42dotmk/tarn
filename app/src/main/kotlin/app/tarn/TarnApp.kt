package app.tarn

import android.app.Application
import app.tarn.data.Agenda
import app.tarn.data.AppRepository
import app.tarn.data.BackgroundStore
import app.tarn.data.Backup
import app.tarn.data.HistoryStore
import app.tarn.data.IconLoader
import app.tarn.data.Minutes
import app.tarn.data.OpenApps
import app.tarn.data.People
import app.tarn.data.PhoneGrey
import app.tarn.data.SettingsStore

class TarnApp : Application() {
    val settings by lazy { SettingsStore(this) }
    val history by lazy { HistoryStore(this) }
    val apps by lazy { AppRepository(this) }
    val backgrounds by lazy { BackgroundStore(this) }
    val phoneGrey by lazy { PhoneGrey(this, settings) }
    val openApps by lazy { OpenApps(this) }
    val minutes by lazy { Minutes(this) }
    val agenda by lazy { Agenda(this) }
    val people by lazy { People(this) }
    val backup by lazy { Backup(this, settings, backgrounds) { phoneGrey.allowed } }
    val icons by lazy { IconLoader(this) }
}

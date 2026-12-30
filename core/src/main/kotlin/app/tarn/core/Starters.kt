package app.tarn.core

/** The packages of the apps the phone calls, opens web pages and writes mail with, where it has a default. */
data class DefaultApps(val phone: String? = null, val browser: String? = null, val mail: String? = null)

/**
 * The keys of the favourites for a first start, going by what is among [apps]. Where an app has a common
 * stand-in, only one of the two counts. The work profile's copies are left out.
 */
fun starterFavourites(apps: List<AppEntry>, defaults: DefaultApps): List<String> {
    val own = apps.filterNot { it.isWorkProfile }
    fun first(vararg names: String?) = names.firstNotNullOfOrNull { name -> own.find { it.packageName == name } }?.key
    return listOfNotNull(
        first(defaults.phone),
        first("com.google.android.gm"),
        first(defaults.mail),
        first("com.google.android.apps.photos", "com.sec.android.gallery3d"),
        first("com.google.android.calendar", "com.samsung.android.calendar"),
        first(defaults.browser),
        first("com.viber.voip"),
        first("com.whatsapp", "com.whatsapp.w4b"),
        first("com.facebook.orca"),
        first("com.instagram.android"),
        first("org.telegram.messenger", "org.telegram.messenger.web"),
        first("com.discord"),
    ).distinct()
}

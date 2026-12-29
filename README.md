# Tarn

A minimal, one-handed home screen for Android. Your favourite apps sit within thumb reach, and
every other app is one slide along the letter edge away. The letters show while you touch their side of the screen.

- **Letter edge.** Slide a finger along it and that letter's apps open beside your thumb.
- **Monochrome by default.** Black, white and greys, icons included. A colour theme, Lake, is in Settings.
- **Widgets** from other apps, under the clock. Hold one to resize, move or remove it. In the monochrome theme
  they are drawn in greys.
- **Background.** Plain, the phone's wallpaper, or a picture of your own, in colour or black and white,
  behind frosted glass that clears towards the letter edge.
- **Search** opens from its icon, or by pulling up hard at the end of the list. It works on part of a name, initials (`gm` finds Google Maps) and original names of renamed apps.
- **Hold an app** for its shortcuts, or to favourite, rename, hide or uninstall it.
- **Hold and drag** a favourite to move it.
- **Message previews** under favourites, if you allow notification access (`previews` build only). Apps that
  allow it, such as most messengers, can be answered from there.
- **Private.** The app has no internet permission.

## Download

Get the latest APK from [Releases](https://github.com/42dotmk/tarn/releases/latest), open it on an Android 8.0
or newer phone and allow the install. Newer versions install over older ones and keep your settings.

## Build

Needs JDK 17 or newer and the Android SDK (platform 37.1).

    ./gradlew :app:assembleStandardDebug
    ./gradlew :app:installPreviewsDebug   # with message previews and replies, over adb
    ./gradlew test

Play Protect blocks downloaded APKs that declare a notification listener, so the `standard` build has
none.

## Release

Raise `versionCode` and `versionName` in `app/build.gradle.kts` and push to `main`. Once the tests pass, GitHub
Actions builds the `standard` APK and publishes it. The signing key is in the `TARN_KEYSTORE` secret (base64).

## Layout

- `core`: sorting, search, letter-edge maths and favourites order. Plain Kotlin, no Android.
- `app`: the launcher itself, in Jetpack Compose.

The bundled typefaces are [Onest](https://github.com/googlefonts/onest) and, for the clock,
[Big Shoulders](https://github.com/xotypeco/big_shoulders). Both are under the SIL Open Font License (see `licenses`).

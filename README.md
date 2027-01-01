# TarnView

A minimal, one-handed home screen for Android. Your favourite apps sit within thumb reach, and
every other app is one slide along the letter edge away. The letters show while you touch their side of the screen.

- **Letter edge.** Slide a finger along it and that letter's apps open beside your thumb.
- **Monochrome by default.** Black, white and greys, icons included. A colour theme, Lake, is in Settings.
- **Widgets** from other apps, under the clock. Hold one to resize, move or remove it. In the monochrome theme
  they are drawn in greys.
- **Sideways,** the clock and widgets sit beside your favourites, on the letters' side, instead of above them.
- **Background.** Plain, the phone's wallpaper, or a picture of your own, in colour or black and white,
  behind frosted glass that clears towards the letter edge.
- **Search** opens from its icon, or by pulling up hard at the end of the list. It works on part of a name, initials (`gm` finds Google Maps) and original names of renamed apps.
  When nothing matches, it can look on the web, in your own browser, or in the Play Store. Earlier searches show
  until you remove them, one by one or all at once.
- **Assistant.** The microphone opens the assistant chosen in Android's settings, whichever app that is.
  It can also open one of that app's shortcuts, such as its voice mode, if the app has one.
- **Hold an app** for its shortcuts, or to favourite, rename, hide or uninstall it.
- **Hold and drag** a favourite to move it.
- **Message previews** under favourites, if you allow notification access (`previews` build only). Apps that
  allow it, such as most messengers, can be answered from there. Swipe a row away from its side of the screen to clear its messages
  from your notifications; the app keeps them.
- **Focus.** At work or at night, only the apps you choose show. By hand or at set hours, in black and white if you like.
- **Next event** under the clock, and **contacts in search** to call or message. Both off until you allow them.
- **Backup** of your favourites, settings and background to a file.
- **Double tap** to turn off the screen, through Shizuku.
- **Private.** The app has no internet permission. See the [privacy policy](PRIVACY.md).

## Screenshots

With made-up apps and messages.

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/home.png" width="250" alt="Home screen with a clock and four favourite apps, one showing a new message, and buttons stacked at the bottom right"><br>Home screen</td>
    <td align="center"><img src="docs/screenshots/letters.png" width="250" alt="Finger on the letter C, with the apps under C beside it"><br>Slide along the letters</td>
    <td align="center"><img src="docs/screenshots/frost.png" width="250" alt="Home screen over a misty forest picture, frosted behind the app names"><br>Your picture, behind frosted glass</td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/focus.png" width="250" alt="Home screen showing only four work apps"><br>Work focus</td>
    <td align="center"><img src="docs/screenshots/reply.png" width="250" alt="Message from Ana with a field to write a reply"><br>Reply from home (Google Play version)</td>
    <td align="center"><img src="docs/screenshots/left.png" width="250" alt="Home screen mirrored, with apps on the right and buttons on the left"><br>Mirrored, with the letters on the left</td>
  </tr>
</table>

## Download

Get the latest APK from [Releases](https://github.com/42dotmk/tarn/releases/latest), open it on an Android 8.0
or newer phone and allow the install. Newer versions install over older ones and keep your settings.

Up to 0.6.1 the app was called Tarn. TarnView installs beside it as a new app, so set it up again and then
uninstall Tarn. Turn off Tarn's black and white phone first if you use it.

## Build

Needs JDK 17 or newer and the Android SDK (platform 37.1).

    ./gradlew :app:assembleStandardDebug
    ./gradlew :app:installPreviewsDebug   # with message previews and replies, over adb
    ./gradlew test

Play Protect blocks downloaded APKs that declare a notification listener, so the `standard` build has
none. The `previews` build is also the one for Google Play.

## Release

Raise `versionCode` and `versionName` in `app/build.gradle.kts` and push to `main`. Once the tests pass, GitHub
Actions builds the `standard` APK and publishes it. The run also uploads the app bundle to
internal testing on Google Play, and keeps a copy with the run. Nothing reaches the public listing by itself.

The signing key is in the `TARNVIEW_KEYSTORE` secret: the password on the first line, then the PKCS12 file in base64.
To sign a build yourself, set `TARNVIEW_KEYSTORE_FILE` and `TARNVIEW_KEYSTORE_PASSWORD`, then run

    ./gradlew :app:assembleStandardRelease :app:bundlePreviewsRelease

The texts and pictures for the Google Play listing are in `store/listing` and `store/graphics`. Changes to them on `main`
go to Play Console by themselves, as long as the app is only on internal testing. `store/forms.md` has the answers for
the forms Google wants filled in by hand.

## Layout

- `core`: sorting, search, letter-edge maths and favourites order. Plain Kotlin, no Android.
- `app`: the launcher itself, in Jetpack Compose.

The bundled typefaces are [Onest](https://github.com/googlefonts/onest) and, for the clock,
[Big Shoulders](https://github.com/xotypeco/big_shoulders). Both are under the SIL Open Font License (see `licenses`).

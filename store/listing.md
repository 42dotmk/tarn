# Google Play listing

**App name** (at most 30 characters): TarnView Launcher

**Short description** (at most 80 characters): A calm, one-handed home screen. No ads, no tracking, no internet access.

**Category:** Personalization. **Contact:** contact@codechem.com, https://codechem.com

**Privacy policy:** https://github.com/42dotmk/tarn/blob/main/PRIVACY.md

**Pictures:** `graphics/icon.png`, `graphics/feature.png`, and the numbered phone screenshots. The screenshots come from the
`store pictures` test, with made-up apps and messages.

## Full description

TarnView replaces your home screen with the few apps you use every day, within reach of your thumb. Every other app is
one slide away.

• Slide along the letter edge and that letter's apps open beside your thumb. Put it on the left or the right.
• Black, white and greys by default, app icons included. A colour theme is there if you want it.
• Your own picture or wallpaper, behind frosted glass that clears towards the letter edge.
• Widgets from your apps, under the clock.
• Search by part of a name or by initials.
• New messages under your favourite apps, with replies from the home screen. Optional, and only after you agree.
• Focus: at work or at night, show only the apps you choose. It can start by itself.
• Your next appointment under the clock, and contacts in the search. Both optional.
• Save your setup to a file and bring it back on a new phone.
• Rename or hide apps, and drag your favourites into order.

PRIVATE BY DESIGN
TarnView has no internet permission, no ads, no analytics and no account. What you set up stays on your phone, apart from
Android's own backup if you use it.

ABOUT CALENDAR AND CONTACTS
Both are off until you switch them on. TarnView reads them on your phone only and saves none of it. Calling or messaging
someone opens your own phone or messaging app.

ABOUT NOTIFICATIONS
If you switch on message previews, TarnView reads your notifications to show new messages and let you reply. They are
kept in memory only and never leave your phone through TarnView.

FOR ADVANCED USERS
With the separate app Shizuku, TarnView can also mark and close open apps, turn off the screen with a double tap, and
show your whole phone in black and white. All are off until you set them up.

## App content answers

| Question | Answer |
| --- | --- |
| Ads | No |
| App access | All of it works without signing in |
| Data safety: does the app collect or share user data? | No. Everything is processed on the phone and nothing is sent off it |
| Target audience | 18 and over |
| News, health, financial or government app | No |
| Advertising ID | Not used |

Content rating: a utility app with no violence, sexual content, gambling or purchases. Users can't share content
through TarnView itself; replies are passed to the messaging app.

**Contacts declaration (READ_CONTACTS).** Google Play asks for one from 27 January 2027. Answer: contacts search is an optional
part of the launcher's search. While the user types, TarnView matches the text against all contact names on the phone, next to
the installed apps. The Contact Picker is not enough, because it opens a separate screen and only returns people picked
there, so a typed name could not find anyone. Nothing is stored or sent. If Google refuses, take the permission out of this
build with `tools:node="remove"` in `app/src/previews/AndroidManifest.xml`; the setting then disappears.

**Calendar (READ_CALENDAR).** Shows the next appointment. Read on the phone only.

If a review asks about notification access: message previews are a feature the user switches on. TarnView explains it and asks
for agreement before opening Android's page for the access, and reads nothing before that.

# Google Play forms

Google only takes these by hand, in Play Console under Policy and programs > App content, unless noted otherwise.

| Form | Answer |
| --- | --- |
| Category (Grow users > Store settings) | App, Personalization |
| Privacy policy | https://github.com/42dotmk/tarn/blob/main/PRIVACY.md |
| Ads | No |
| App access | All of it works without signing in |
| Data safety: does the app collect or share user data? | No. Everything is processed on the phone and nothing is sent off it |
| Target audience | 18 and over |
| News, health, financial or government app | No |
| Advertising ID | Not used |

Content rating: a utility app with no violence, sexual content, gambling or purchases. Users can't share content
through TarnView itself; replies are passed to the messaging app.

**Contacts declaration (READ_CONTACTS).** Fill it in if Play Console asks. It becomes a must on 27 January
2027 for apps that target Android 17 (API 37); TarnView targets 36. Answer: contacts search is an optional
part of the launcher's search. While the user types, TarnView matches the text against all contact names on the phone, next to
the installed apps. The Contact Picker is not enough, because it opens a separate screen and only returns people picked
there, so a typed name could not find anyone. Nothing is stored or sent. If Google refuses, take the permission out of this
build with `tools:node="remove"` in `app/src/previews/AndroidManifest.xml`; the setting then disappears.

**Calendar (READ_CALENDAR).** Shows the next appointment. Read on the phone only.

If a review asks about notification access: message previews are a feature the user switches on. TarnView explains it and asks
for agreement before opening Android's page for the access, and reads nothing before that.

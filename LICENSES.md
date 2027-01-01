# Licences

Licences of everything in the app that was not written for it. The licence names come from each library's own Maven file, printed by `scripts/licenses.py` on 1 January 2027.

## Artwork, icon, text

Drawn in code for this project: the app icon, every icon in `core/ui/src/main/res/drawable`, the board, the guide picture and the markers. There are no stock pictures, no brand names and no club or team logos. The pictures in `app/src/test/screenshots` come from the app itself and show invented names.

## Fonts

| Font | Files | Licence |
|---|---|---|
| Barlow, by The Barlow Project Authors | `core/ui/src/main/res/font/barlow_500`, `barlow_700` | SIL Open Font License 1.1, full text in `third_party/Barlow-OFL.txt` |
| Barlow Condensed, the same authors | `barlow_condensed_600`, `barlow_condensed_700` | The same |

The files were taken from the npm packages `@fontsource/barlow` and `@fontsource/barlow-condensed` . The Latin and Latin Extended parts of each weight were joined into one TTF file without other changes. The app names the fonts and the licence under Settings > About.

## Libraries in the app

| Library | Licence |
|---|---|
| AndroidX: Core, Splash screen, Activity, Lifecycle, Navigation, Hilt extensions, Room, DataStore, ExifInterface, Profile installer | Apache License 2.0 |
| AndroidX CameraX | Apache License 2.0, with parts under BSD 3-Clause |
| Jetpack Compose: UI, Foundation, Material 3 | Apache License 2.0 (Android Open Source Project) |
| Kotlin standard library, Coroutines, Serialization | Apache License 2.0 |
| Dagger and Hilt | Apache License 2.0 |
| Firebase Crashlytics | Apache License 2.0 |
| Firebase Analytics (Google Analytics for Firebase) | Android Software Development Kit License |
| Google Mobile Ads Next-Gen SDK | Android Software Development Kit License |
| User Messaging Platform | Android Software Development Kit License |
| Play In-App Review | Play Core Software Development Kit Terms of Service |

No image recognition library or model is used. Circle fitting and ball detection are written for this project in `:core:engine`.

## Only for building and testing, not in the app

| Tool | Licence |
|---|---|
| Android Gradle Plugin, Gradle wrapper, KSP, Kotlin Gradle plugins | Apache License 2.0 |
| AndroidX Test, UI Automator, Macrobenchmark, Compose UI Test | Apache License 2.0 |
| Roborazzi, Turbine | Apache License 2.0 |
| Robolectric | MIT License |
| JUnit 4 | Eclipse Public License 1.0 |

## Facts from the sport

Sizes and scoring rules come from the Laws of the Sport of Bowls (Crystal Mark 4th edition) and the British Crown Green Bowling Association's jack standard. The app uses the numbers and states rules in its own words. It copies no text from the laws.

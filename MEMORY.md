# MEMORY

What a new session needs to go on with this project. Status and evidence are in `PROGRESS.md`, the specification is `MASTER_PROMPT.md`.

## What it is

Android app "Lawn Bowls Measure & Score", `com.jodmdia.bowlsmeasure`. One photo from above ranks the bowls by their gap to the jack, and a scorecard keeps the match. Ads only, no account, no server. Users are club players over 50 in the UK, Ireland, Australia, New Zealand, South Africa and Canada.

## Modules

| Module | Holds |
|---|---|
| `:core:engine` | Pure Kotlin. Camera maths, circle fit, auto-detect, gaps and uncertainty, scorecard, statistics. `src/testFixtures` has the renderer that makes test photos with known truth. |
| `:core:data` | Room (matches, players), DataStore (settings, counters), `PhotoStore` (private cache). Schemas in `core/data/schemas`. |
| `:core:ads` | `AdPolicy` (every rule on when an ad may show), `AdsManager` (interface, no-op, AdMob), banner and native views. |
| `:core:ui` | Theme (light, dark, outdoor), number plates, buttons, rank styles, icons, fonts. |
| `:app` | Screens, view models, navigation, Hilt, sharing, analytics, review prompt. |
| `:baselineprofile` | Profile generator and the process-death test. Runs against the app from outside. |

## How it works

- **Measuring.** Camera > `PhotoStore` (JPEG and a JSON with intrinsics and gravity) > `PhotoLoader` (upright, long side 2048) > `MarkAssistant` (detect, snap) > user confirms > `HeadMeasurer` (500 Monte Carlo draws). Nothing is ranked before the user has confirmed the circles.
- **Geometry.** The jack gives the camera height, each ball has its own depth, tilt is removed with the gravity reading. Bowls are ovals and not balls, see `HeadGeometry`.
- **Scorecard.** A match is a list of events (`MatchLog`). `MatchEngine.score` replays it. Undo moves the last event to `undone`. Edits and deletes are events as well, so undo covers them.
- **Ads.** Screens ask `AdsManager`, which asks `AdPolicy`. Camera and marking pages call `RunningTask()`, so no full-screen ad can show there. App-open rules exist and are tested, but no screen uses that format.
- **Analytics.** No-op without `app/google-services.json`, and silent before consent.
- **Regional English.** `values` is British. `values-en-rAU`, `-rNZ`, `-rZA`, `-rCA` hold only differences. `values-en` repeats the British text of every word that a region changes, because Android would otherwise give a British phone the Australian word. `RulesTest` keeps both in step.

## Commands

```
gradlew assembleDebug                     debug app with Google's sample ads
gradlew test lint                         all JVM tests and lint
gradlew :core:engine:test                 accuracy and detection numbers, lines that start with RESULT
gradlew :app:recordRoborazziDebug         draw the screen pictures again
gradlew :app:verifyRoborazziDebug         compare with the stored pictures
gradlew :app:connectedDebugAndroidTest    flows on a device or emulator
gradlew :app:generateReleaseBaselineProfile
gradlew :app:bundleRelease                needs the values in OPEN_IN_ANDROID_STUDIO.md
```

CI (`.github/workflows`): `build` runs on every push. `shots` runs when the commit message has `[shots]` and commits new pictures. `device` runs the emulator tests on `[device]`, and the process-death test and baseline profile on `[profile]`, and commits the profile. `trial` builds the trial APK and uses it on emulators on `[trial]`; `[trial publish]` also makes the GitHub release from `release/trial-notes.md` and checks the download. Raise `versionNameSuffix` of build type `trial` first. `versions` and `api` print Maven versions, library APIs and licences.

## Conventions

- Versions stay inside what the newest stable Android Studio supports. No alpha, beta or RC. Check `PROGRESS.md`, "Versions", before you raise one.
- AGP 9 has Kotlin built in. Do not add `org.jetbrains.kotlin.android`. KSP, not kapt.
- Each screen has a `...RouteScreen` with the view model and a plain `...Screen` with state and callbacks. Previews and tests use the plain one. Previews and sample data are in `app/src/debug`.
- All text in resources. Terms follow the Laws of the Sport of Bowls. Plain words, short sentences.
- Buttons are at least 64 dp high, other targets at least 48 dp. `TouchAndLabelTest` and `ContrastTest` check it.
- Yellow is only for the closest bowl and the one main action of a page.
- Numbers about accuracy in the app and the listing come from `AccuracyTest`. If the engine changes, run it and change the words too (`guide_accuracy_text`, `range_note`, `release/store-listing-*.md`).
- Secrets, keys and `google-services.json` never go into Git. The repository is public.

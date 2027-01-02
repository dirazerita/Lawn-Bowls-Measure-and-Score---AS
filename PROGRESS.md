# PROGRESS

Status of every phase, decisions, test evidence and open checks. Update after each step.

Contents: [Checklist](#checklist) · [Needs owner check](#needs-owner-check) · [Field test](#field-test) · [Test results](#test-results) · [Acceptance](#acceptance) · [Versions](#versions) · [Plan](#plan) · [Decisions](#decisions)

## Checklist

### Phase 0, plan
- [x] Master prompt read in full, architecture, data model, screens and risks written (below)
- [x] Versions looked up in official sources (table below)
- [x] Multi-module project, Gradle wrapper, `.gitignore`, `.gitattributes`
- [x] `gradlew help` and `gradlew clean assembleDebug` pass on a fresh clone with only `sdk.dir`

### Phase 1, engine
- [x] Camera intrinsics, crop, rotation, tilt
- [x] Circle and oval fit, tap assistant, auto-detect
- [x] Gap geometry with height correction, Monte Carlo uncertainty, shots count
- [x] Scorecard engine: singles, pairs, triples, fours, sets play, free format, edit, delete, undo, redo
- [x] All engine tests of the acceptance section pass

### Phase 2, core flow
- [x] Theme and shared components (`:core:ui`)
- [x] Storage (`:core:data`)
- [x] Home, Camera, Mark and result, Match setup, Scorecard

### Phase 3, remaining features
- [x] History, players, statistics, settings, guide, first-run page
- [x] Share as image and PDF
- [x] en-GB, en-AU, en-NZ, en-ZA, en-CA

### Phase 4, ads and consent
- [x] `AdPolicy` with tests, AdMob, UMP, analytics, review prompt

### Phase 5, hardening
- [x] Unit, Compose UI and screenshot tests, lint, R8 release build, baseline profile
- [x] Accessibility checks, no network, denied permission, rotation, process death

### Phase 6, release pack
- [x] `/release` files, `OPEN_IN_ANDROID_STUDIO.md`, `ROADMAP.md`
- [x] `LICENSES.md`

### Releases
- [x] `v1.0.0-trial.1`, 2 January 2027, a pre-release for trying the app on a phone: [release page](https://github.com/dirazerita/Lawn-Bowls-Measure-and-Score---AS/releases/tag/v1.0.0-trial.1)
  - Build type `trial`: the shrunk release code, Google's test ads, app ID `com.jodmdia.bowlsmeasure.trial`, signed with a temporary key that is gone. The next trial build needs an uninstall first. The Play version installs beside it.
  - `BowlsMeasure-1.0.0-trial.1.apk`, 5,437,911 bytes, and `SHA256SUMS.txt`, built from commit `8281cb5` on GitHub Actions. Before publishing, this file went through a whole match, saving, past matches and a photo on emulators with Android 8 and 16. Afterwards the published file was downloaded without a login: checksum, version and signature fit, and the same steps passed on Android 16, three times.
  - Google's test ads showed (banner on the scorecard, full screen after the match was saved) on both emulators before publishing. With the downloaded file they showed in one run of three. The cause is not proven. Likely the fresh emulator had no connection yet at the first start.
  - Known from the code: when consent cannot be checked at the very first start, for example without a connection, the app shows no ads until its next start.
  - Not tried on a real phone.
- [ ] Google Play version. It waits for the ad IDs and the upload key, see below.

## Needs owner check

**Please confirm this one first:** open the folder in Android Studio, wait for sync, press Run. Nobody has opened this project in Android Studio yet. All builds so far ran on GitHub's Linux machines from the command line.

Only you can do these:

| # | What | Why it is open |
|---|---|---|
| 1 | Open, sync and run in Android Studio on Windows | See above. The command-line build passes on Linux only. |
| 2 | Field test with a tape on a real green (next section) | All accuracy numbers come from computer-made photos. Real lenses bend straight lines a little, and real grass hides part of a ball. |
| 3 | A run on a real phone: camera, tilt bubble, sunlight, one-hand use | Camera data and the tilt sensor differ between phones. The emulator has neither a real lens nor real gravity. |
| 4 | Five release ad IDs in `local.properties` | The release build stops without them. |
| 5 | Upload key (keystore) | The same. |
| 6 | Consent messages in AdMob > Privacy & messaging | Without a published message no ads appear in the UK and Ireland. |
| 7 | `google-services.json`, if you want Analytics and Crashlytics | The app runs without it and then sends nothing. The Firebase path compiles, but it has never run with a real project. |
| 8 | Publish the privacy policy, fill in contact and date, and submit Data safety and content rating | They are your statements. |
| 9 | `app-ads.txt` on your developer website | |

Facts that I could not verify. I chose the safe option:

| # | What | Chosen |
|---|---|---|
| 10 | Exact wording of the sets-play law (law 56) was not read. Format comes from public event formats: 2 sets with a tie-break. | Sets, ends and tie-break length can all be changed. Default 2 sets of 9 ends and a 3-end tie-break. |
| 11 | Who plays first in the second set | The side that won the last scoring end, as within a set. The mat can be given to either side with one tap. |
| 12 | A crown green jack is wider than it is high and has a bias. | Treated as a ball of 94.25 mm with a wider error range. Results there are less exact. |
| 13 | Regional words (kitty, pennant, jitney, trips, interclub, playdowns) come from public sources. | No player from these countries has read them. |
| 14 | Intrinsics reported by a phone are assumed to fit the saved photo. | The jack is the ruler, so most of an error in focal length cancels out. The tests vary it by 1%. |
| 15 | Ireland has no locale of its own in the list. | Irish phones read the British text. |

The repository is **public**. Nothing secret is in it. Make it private if that was not intended.

## Field test

Use a tape or a string measure as the truth. Measure the nearest distance between the surfaces of jack and bowl. Mix near and far bowls, sun and shade, grass and synthetic. Hold the phone at chest height. Write what the app says **before** you measure by hand.

| # | Date | Green and light | Phone | Bowl | Tape, mm | App, mm | App range, mm | Difference | Tape inside range? | "Too close" shown? |
|---|---|---|---|---|---|---|---|---|---|---|
| 1 | | | | | | | | | | |
| 2 | | | | | | | | | | |
| 3 | | | | | | | | | | |
| 4 | | | | | | | | | | |
| 5 | | | | | | | | | | |
| 6 | | | | | | | | | | |
| 7 | | | | | | | | | | |
| 8 | | | | | | | | | | |
| 9 | | | | | | | | | | |
| 10 | | | | | | | | | | |
| 11 | | | | | | | | | | |
| 12 | | | | | | | | | | |
| 13 | | | | | | | | | | |
| 14 | | | | | | | | | | |
| 15 | | | | | | | | | | |
| 16 | | | | | | | | | | |
| 17 | | | | | | | | | | |
| 18 | | | | | | | | | | |
| 19 | | | | | | | | | | |
| 20 | | | | | | | | | | |

Good result: at least 19 of 20 tape values lie inside the app's range, and the closest bowl is right every time the app names one. If not, send me the photos (use "Save the picture") and this table.

## Test results

All on 1 January 2027. "GitHub" means GitHub Actions on Linux, "container" means the machine this was written on, which cannot reach Google's library server and so ran only the engine tests.

### Accuracy, on computer-made photos

The renderer draws a head with known positions, oval bowls with rings, grass, sun and shade, noise and blur, seen from 1.2 to 1.6 m with up to 5 degrees of tilt. The engine gets the picture, a camera description that is wrong by about 1%, and a tilt reading with some error. Same numbers in the container and on GitHub.

| Set | Scenes, bowls | Median error | 95% of errors under | Worst | Truth inside the stated range | Winner right when the app names one | Winner right in all scenes | Shots right when sure |
|---|---|---|---|---|---|---|---|---|
| Main set, bowl size known | 300, 1494 | **1.5 mm** | **6.5 mm** | 14.3 mm | 98.5% | **100% of 299** | 99.7% | 100% of 297 |
| Two nearest bowls 0 to 20 mm apart | 120, 622 | 1.6 mm | 4.8 mm | 9.2 mm | 98.1% | 100% of 114 | 100% | 100% of 114 |
| Bowl size from the photo | 120, 613 | 1.4 mm | 5.9 mm | 18.5 mm | 98.9% | 100% of 119 | 99.2% | 100% of 117 |
| Height correction on | 60, 280 | 1.7 mm | 6.0 mm | 10.5 mm | 98.6% | 100% of 60 | 100% | 100% of 60 |
| Height correction off | 60, 280 | 7.9 mm | 18.4 mm | 23.6 mm | 29.3% | 100% of 60 | 100% | 100% of 60 |

Targets: median under 3 mm, 95th percentile under 8 mm, winner right in 98% of the clear cases. All met.

- Parallax alone, a 120 mm bowl at 489 mm beside a 63.5 mm jack: 0.0 mm error with the height correction, 11.7 mm without.
- Auto-detect on grass: jack right in 60 of 60 scenes, 307 of 307 bowls found, 3 circles on something that was not a bowl.
- Taps up to half a ball off target: jack right in 60 of 60, bowls right in 275 of 276.
- The whole path in the app, from a turned JPEG file to the result: 9 bowls in 4 scenes, median 2.2 mm, worst 6.9 mm, 1 wrong extra circle that the user has to remove.

**These numbers say nothing yet about a real green.** That is what the field test is for.

### Automatic tests

| Check | Where | Result |
|---|---|---|
| Fresh clone, `local.properties` with only `sdk.dir`: `gradlew help`, `gradlew clean assembleDebug --warning-mode=all` | GitHub | passed, no deprecation warning from our build files |
| Engine: 54 tests | container, GitHub | passed |
| Data: 8 tests. Ads rules: 15. Contrast: 1, every text colour on every surface in three themes | GitHub | passed |
| App on the JVM: 94 tests (42 screen pictures, 42 checks of touch size and labels, measuring path, rating rule, regional words) | GitHub | passed |
| `gradlew lint` for all modules | GitHub | "No issues found". Switched off on purpose: version hints, and "missing translation", because regional folders hold only differences. |
| `assembleRelease bundleRelease` with made-up ad IDs and a temporary key | GitHub | passed, R8 on. APK 5.4 MB, bundle 12.6 MB |
| Release build without these values | GitHub | stops and lists all nine missing names, as it should |
| Sample ad ID in the release APK or bundle | GitHub | none found, the made-up IDs are in place |
| 16 KB memory pages: every 64-bit library and the APK's alignment | GitHub | passed |
| Flows on emulators, Android 8.0 (API 26) and Android 16 (API 36): a full match, rotation and restart of the page with an open match, delete and undo of an end, camera refused, a photo taken, marked by hand and deleted, every page opens, PDF with one page and with several | GitHub | all 7 passed on both. On Android 16 the match ran with no network at all, and the test checks that. The Android 8 emulator cannot switch its network off, so there the match ran online and Google's test ad showed after the match was saved. |
| Process death: Android stops the app in the background, the same card comes back. Runs on the R8 build. | GitHub, API 36 | passed |
| Baseline profile | GitHub, API 36 | made on the final code and stored in `app/src/release/generated`, 43,354 rules |
| Cold start of the R8 build, for information | GitHub, emulator without a graphics card | 531 to 687 ms in six starts of the final build (500 to 604 ms in an earlier run). A mid-range phone is not measured. |

Found and fixed by these tests: Australian words on British phones, digits cut off on small plates, a wrong format string in the line for a drawn match, button names broken in the middle at 200% text, full-screen ads that would have expired during a long match, a shutter button that looked ready while the camera was still starting and then did nothing, a quick double tap on Back that left an empty page, a saved match that counted as completed again each time its card was closed (and could bring an ad each time), a level bubble that redrew the page for every sensor reading even with the phone at rest, and two taps for each ball where one is enough.

### Not run

- Android Studio itself, and Windows.
- A real phone: camera, tilt sensor, sunlight, battery, cold start on a mid-range phone.
- TalkBack by ear. Labels, sizes and contrast are checked by tests only.
- Live ads, a real consent form in the UK, Firebase with a real project, the Play rating sheet.
- Foldables and real tablets. Tablet layouts are checked as pictures.

## Acceptance

| Line in section 10 | State | Evidence |
|---|---|---|
| 300 scenes, median under 3 mm, 95th percentile under 8 mm | done | 1.5 mm and 6.5 mm, `AccuracyTest` |
| Winner right in 98% of the clear cases | done | 100% of 299 |
| Parallax test shows the gain | done | 11.7 mm to 0.0 mm, `HeadGeometryTest`. Rendered: 7.9 to 1.7 mm median |
| No photo in shared storage, cached photo deleted | done | `AppFlowTest` d: the photo is in the private cache, the gallery count does not change, the folder is empty after Back |
| Every field can be edited and deleted, undo restores. Singles, pairs, triples, fours, sets | done | `MatchEngineTest` (24 tests), `RepositoryTest`, `AppFlowTest` |
| Field-test sheet | done | above |
| Fresh clone builds with only `sdk.dir` | done | job `fresh-clone` on every push |
| AGP in range, no alpha, beta or RC, version table | done | below |
| Wrapper files committed, `OPEN_IN_ANDROID_STUDIO.md` | done | |
| Owner confirms Open, sync, Run | **open** | first line of "Needs owner check" |
| `test lint assembleDebug`, and release tasks with test values | done | jobs `android-tests`, `engine-tests`, `lint`, `fresh-clone`, `release` |
| Works in airplane mode | done | `AppFlowTest` a: a full match on Android 16 with Wi-Fi and mobile data off and no network left. Measuring uses no network call. |
| `AdPolicy` tests cover every hard limit | done | `AdPolicyTest` (15 tests) |
| No sample ad ID in the release | done | `scripts/check_release.sh` |
| All launch languages complete | done | `RulesTest`. British text is the base, regions change only what differs |

## Versions

Checked on 1 January 2027. "Newest" means the newest stable release in the library's own Maven metadata.

| Tool | Version | Why, and source |
|---|---|---|
| Android Studio | Rabbit 3, 2026.2.3 (Patch 1 is out) | Newest stable. It supports AGP 7.1 to 9.5: [releases](https://developer.android.com/studio/releases), [AGP table](https://developer.android.com/build/releases/about-agp) |
| Android Gradle Plugin | 9.5.3 | Newest stable inside that range: [release notes](https://developer.android.com/build/releases/gradle-plugin) |
| Gradle | 9.6.0 | The version that the AGP 9.5 notes require. 9.9.4 is newer, but Kotlin 2.4.21 is tested up to 9.8 only. Same notes. |
| Kotlin and Compose compiler | 2.4.21 | Built into AGP 9: [migration](https://developer.android.com/build/migrate-to-built-in-kotlin). Kotlin 2.5.0 came out on 2 December 2026, but the [Kotlin support table](https://developer.android.com/build/kotlin-support) lists 2.4 as the highest for this AGP. |
| KSP | 2.3.16 | Newest: [releases](https://github.com/google/ksp/releases) |
| Build JDK | bundled with Android Studio | Java and Kotlin target 17 |
| compileSdk | 37.1 | Compose 1.13 needs it. AGP 9.5 supports API 37. |
| targetSdk, minSdk | 37, 26 | |
| Build-Tools | 36.0.0 | Default of AGP 9.5.3 |
| Hilt | 2.61 | Newest: [Maven Central](https://repo.maven.apache.org/maven2/com/google/dagger/hilt-android/maven-metadata.xml) |
| Compose BOM | 2026.12.00 | Newest: [BOM](https://developer.android.com/develop/ui/compose/bom). Compose 1.13.1, Material 3 1.5.0 |
| Navigation Compose | 2.10.2 | Newest: [releases](https://developer.android.com/jetpack/androidx/releases/navigation) |
| Room | 2.8.5 | Newest: [releases](https://developer.android.com/jetpack/androidx/releases/room) |
| DataStore | 1.3.0 | Newest: [releases](https://developer.android.com/jetpack/androidx/releases/datastore) |
| CameraX | 1.7.0 | Newest: [releases](https://developer.android.com/jetpack/androidx/releases/camera) |
| Lifecycle, Activity, Core | 2.11.1, 1.13.1, 1.20.0 | Newest: [all AndroidX versions](https://developer.android.com/jetpack/androidx/versions) |
| Google Mobile Ads Next-Gen SDK | 1.7.0 | Google recommends it, the older `play-services-ads` is in maintenance: [quick start](https://developers.google.com/admob/android/next-gen/quick-start) |
| User Messaging Platform | 4.0.0 | [Release notes](https://developers.google.com/admob/android/next-gen/privacy/release-notes) |
| Play In-App Review | 2.0.2 | [Guide](https://developer.android.com/guide/playcore/in-app-review/kotlin-java) |
| Firebase BoM | 35.3.0 | [Release notes](https://firebase.google.com/support/release-notes/android). Plugins: google-services 4.6.0, crashlytics 3.0.8 |
| Coroutines, Serialization | 1.11.0, 1.13.0 | Newest on Maven Central |
| Robolectric, Roborazzi, Turbine, JUnit | 4.18.1, 1.85.0, 1.2.1, 4.13.2 | Newest on Maven Central |
| Baseline profile plugin, Macrobenchmark | 1.5.0 | Newest: [releases](https://developer.android.com/jetpack/androidx/releases/benchmark) |

No alpha, beta or RC version is used. `scripts/google_maven_versions.py` prints the Google Maven numbers again.

## Plan

**Architecture.** Six modules, described in `MEMORY.md`. One Activity, Compose, one view model for each screen, repositories in `:core:data`, all maths in `:core:engine` without Android.

**Data model.**
- `matches`: id, log (JSON list of events, the only truth), played on, is over, search text, created, updated, deleted at.
- `players`: id, name (unique, case does not matter), bowl size, deleted at.
- Settings and counters in DataStore. Photos only in the private cache, one at a time.

**Screens.** First page, Home, Camera, Mark and result, New or edit match, Scorecard (with sheets for an end, sharing), Past matches, Players, Player, Settings, Guide.

**Risks and what was done.**

| Risk | Answer |
|---|---|
| A wrong winner destroys trust | The user confirms every circle, each gap has a range, and "Too close to call" appears under 95% certainty |
| Phones with poor camera data | Three sources for the focal length, and the jack as ruler cancels most of the error |
| Bowls are not balls | Oval fit and an oval model for the gap, with the rest of the shape error in the range |
| Full phone storage, the main complaint about the other app | One photo in the private cache, deleted when the result closes |
| Android stops the app in the middle of a match | Every end is in the database at once. Half-finished circles are in the saved state. |
| Ads annoy older users | One `AdPolicy` with tests, no ads on camera and marking pages |
| Version clashes in Android Studio | Newest stable set that the official tables allow, tested on a fresh clone |

## Decisions

- **Bowl size** is "From the photo" unless a team or player has a size. In the tests the result is almost as good, and nobody has to know a number to start. Sizes 00 to 7 follow one maker's public table, and every legal size from 112 to 134 mm can be set.
- **Legal sizes** from the Laws of the Sport of Bowls, Crystal Mark 4th edition: jack 63 to 64 mm on grass and 63 to 67 mm on synthetic and indoor greens (law 51), bowls 112 to 131 mm, or 134 mm for wood (law 52). Crown green: BCGBA standard jack.
- **Gap formula.** The master prompt gives the formula for two balls. Real bowls are ovals, so the engine searches for the nearest point of the oval and falls back to the ball formula when no oval was found.
- **Scoring laws used:** winner of the last scoring end places the mat and plays first (5.4), a dead end is replayed and does not count (20), a tied end counts (24), an extra end starts with a new toss (28).
- **App-open ads:** the rules are in `AdPolicy` with tests, but the placement table of the master prompt has no such ad, so the app shows none and needs no ID for it.
- **Banner on the scorecard** hides in outdoor mode and also while any dialog is open. The line in the master prompt can be read either way.
- **Saving a picture** uses Android's "Save to" page, so the app needs no storage permission.
- **No import of photos** for measuring. A gallery photo has no tilt reading, so its result could not be trusted.
- **Ends after the result** stay visible on the card and are marked as not counting.
- **Plain English folder.** Android gave a British phone the Australian words, because it prefers a related region over the default folder. `values-en` fixes it.
- **Banner size** uses the anchored adaptive size that Google now marks as old. The new "large" size may take a fifth of the screen, too much beside a scorecard.
- **Trial build type.** The release build refuses to run without the owner's ad IDs and key, and the debug build is slow and shows developer tools. So phones get `trial`. With release signing values in `local.properties` it is signed with the owner's key, and then later trial builds install over each other.
- **CI** writes screen pictures, the Room schema and the baseline profile back to the branch.

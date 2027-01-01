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
- [ ] Unit, Compose UI and screenshot tests, lint, R8 release build, baseline profile
- [ ] Accessibility, airplane mode, denied permission, rotation, process death

### Phase 6, release pack
- [x] `/release` files, `OPEN_IN_ANDROID_STUDIO.md`, `ROADMAP.md`
- [x] `LICENSES.md`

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

@@RESULTS@@

## Acceptance

@@ACCEPT@@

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
- **CI** writes screen pictures, the Room schema and the baseline profile back to the branch.

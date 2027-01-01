# MASTER PROMPT 02: Lawn Bowls Measure and Score

> Cara pakai (untuk Rynz): buat folder kosong baru, simpan file ini sebagai `MASTER_PROMPT.md` di dalamnya, buka folder itu di VS Code, lalu kirim ke Claude: "Read MASTER_PROMPT.md fully and execute it from Phase 0. Keep PROGRESS.md updated." Jika sesi terputus, kirim: "Read MASTER_PROMPT.md and PROGRESS.md, then continue from the next unchecked item."

## 1. Your role and mission

You are a senior Android engineer, product designer and QA lead working alone on this repository. Build **Lawn Bowls Measure and Score**, a production-ready, ad-supported Android app for lawn bowls club players, mostly aged 50+, in the United Kingdom, Australia, New Zealand, South Africa, Ireland and Canada. Finish with a signed-release-ready App Bundle, a full automated test suite and store listing text. I am the product owner. I am an experienced Kotlin and Compose developer, so do not explain basics.

**One-sentence product:** Take one photo from above, see which bowl is closest to the jack, and keep the full scorecard of the match.

| Item | Value |
| --- | --- |
| Play Store title (max 30 chars) | `Lawn Bowls Measure & Score` |
| Application ID | `com.jodmdia.bowlsmeasure` |
| Category | Sports |
| Launch languages | en-GB, en-AU, en-NZ, en-ZA, en-CA (one English base with regional terms and date formats) |
| Audience | 18+ adults and general audience. Not directed at children. |
| Monetization | AdMob only in v1.0. No login, no backend, no subscription. |
| Source code | Must open, sync, build and run in the latest stable Android Studio without any manual fix (section 6) |

## 2. Market gap to win

- The main app that measures lawn bowls by camera has a 1.7 rating with 5K+ installs. It needs an account, and measuring stops after a 7-day trial without a subscription.
- Its reviews say: it filled the phone with thousands of pictures, names on scorecards could not be edited, scorecards could not be deleted, and the coloured ranks did not match the lines.
- A similar camera app for petanque has 100K+ installs and a 4.5 rating. This shows that the idea works when it is done well.

**Win by:** free measuring without an account, no saved photos unless the user asks, very large text for outdoor use, and honest "too close to call" results.

## 3. Features for v1.0

1. **Measure:** take a photo from above with a live level bubble. The user taps the jack and then each bowl. A circle snaps to the real edge and can be adjusted with a magnifier. Show ranks, edge-to-edge gaps in mm/cm or inches, and team colours.
2. **Auto-detect assist:** suggest circles for the jack and the bowls. The user always confirms or corrects them. Manual marking must work well on its own.
3. **Too close to call:** when the gap between two bowls is smaller than the calculated uncertainty, say so clearly and recommend a physical measure.
4. **Shots count:** after the user assigns teams, show how many shots the winning team holds and send the number to the current scorecard.
5. **Scorecard:** singles, pairs, triples and fours, sets play, and free format. Shots-up or fixed number of ends. Edit any end, name or setting at any time. Delete and restore with undo. Show who has the mat and the last end.
6. **Club tools:** saved player list, past matches, search, simple statistics, and sharing of the scorecard as an image or a PDF.
7. **Outdoor mode:** very large digits, maximum contrast, screen stays on, one-hand use.
8. **Guide:** how to hold the phone, when to use a real measure, and a short glossary.

## 4. Engine specification

**Camera model.** Read the intrinsic calibration from `CameraCharacteristics` when it exists. Otherwise derive the focal length in pixels from focal length, sensor size and crop. Correct for the image crop and the rotation used by CameraX. Accept a shot only if the tilt from the gravity sensor is under 5 degrees, and correct the remaining tilt with a rotation homography.

**Geometry.** All lengths in mm. `Dj` is the jack diameter and `dj` its diameter in pixels. `Rj = Dj/2`. `Rb` is the bowl radius from the size setting.
- Depth of the jack centre: `Zj = f * Dj / dj`. Camera height above the green: `H = Zj + Rj`.
- Depth of each bowl centre: `Zb = H - Rb`.
- Horizontal position of a centre: `X = (u - cx) * Z / f`, `Y = (v - cy) * Z / f`, each with its own depth. This removes the parallax error caused by the different heights of bowl and jack.
- Gap between jack and bowl: `sqrt(dx^2 + dy^2 + (Rb - Rj)^2) - Rb - Rj`.

Bowls are not perfect spheres. Keep the shape error in the uncertainty. Let the user choose bowl size and jack type. Check the legal size ranges in the current Laws of the Sport of Bowls before you set the defaults, and note the source.

**Uncertainty.** Propagate errors from circle fit (pixels), tilt, jack size and bowl size with a Monte Carlo run of 500 samples. Report the 95% range for each gap and the probability that bowl A is closer than bowl B. Show "Too close to call" when that probability is under 95%.

**Circle fit.** From the user's rough circle, sample radial gradients, keep the strongest edges, and fit a circle or ellipse with RANSAC and least squares. Automatic detection can use a Hough transform or a small on-device model. Use only libraries with a permissive licence.

**Scorecard engine.** Pure functions with an event list, so that every edit recalculates totals, ends won and the match result.

## 5. Screens and design direction

Home (two large buttons: Measure, New match; then the running match), Camera, Mark and result, Scorecard, Match setup, History, Players, Settings, Guide.

**Look:** a modern club scoreboard. Deep green and cream with a bright signal colour for the closest bowl, and large condensed numerals. Each rank has a number, a colour and a line style that match in both the picture and the list. Buttons at least 64 dp high. It must be readable in direct sun.

## 6. Android Studio compatibility (mandatory)

I will open this source code in the **latest stable Android Studio** on Windows and continue the work there. The project must open, finish Gradle sync, build and run with the green Run button, without any manual fix. This rule has priority over every other technical choice.

**Check versions first.** On 1 January 2027 the latest stable release was Android Studio Rabbit 3 (2026.2.3), which supports Android Gradle Plugin (AGP) 7.1 to 9.5. Before you create the project, read the current table at https://developer.android.com/studio/releases and the release notes of the AGP version you choose. If a newer stable Android Studio exists, use its table instead.

- Use the newest **stable** AGP that the latest stable Android Studio supports. Never use an alpha, beta or RC of AGP, Gradle, Kotlin, KSP, Compose or any library, and never an AGP above the supported range. For example, AGP 9.6 is too new for Rabbit 3.
- Use the Gradle version that the AGP release notes require, and a `compileSdk` that this AGP version supports.
- Choose Kotlin, the Compose compiler plugin, KSP, Hilt and Room versions that are confirmed to work together and with this AGP. With AGP 9 or newer, use its built-in Kotlin support and do not apply the old `org.jetbrains.kotlin.android` plugin. Use KSP, not kapt.
- Write the chosen versions into `PROGRESS.md` as a table: tool, version, official source link, date checked.

**Project structure.**
- A standard Gradle project in the repository root: `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, and the complete Gradle wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` and `gradle-wrapper.properties`). All wrapper files are committed.
- Only `google()`, `mavenCentral()` and `gradlePluginPortal()` as repositories. No local JAR or AAR files from unknown sources.
- The build runs on the JDK that is bundled with Android Studio. Set the Java and Kotlin target to 17. Do not require a separate JDK installation.
- No absolute paths, no operating-system-specific scripts in the build, and no file names that Windows does not allow. Keep paths short. Use UTF-8 and a `.gitattributes` file.
- `local.properties`, `.idea`, `.gradle`, `build`, keystores and `google-services.json` stay out of version control. Add a correct `.gitignore`.

**A fresh clone must work.**
- Gradle sync and the debug build must succeed when `local.properties` contains only `sdk.dir`. Missing release ad IDs, a missing keystore or a missing `google-services.json` must never break sync or a debug build. Check them only when a release task runs, and then show a clear message.
- Apply the Google Services and Crashlytics plugins only when `google-services.json` exists. Without it, analytics uses a no-op implementation.
- The `app` run configuration appears automatically. Every main screen and component has a working `@Preview` with sample state that does not need Hilt, network or ads.
- Configuration cache works, and the sync shows no errors and no deprecation warnings caused by our own build files.

**Hand-over file.** Create `OPEN_IN_ANDROID_STUDIO.md` in simple Indonesian: the required Android Studio version, the SDK packages to install, how to open the folder, how to run the app, where the release ad IDs and the keystore go, how to build the signed App Bundle, and solutions for the five most likely sync errors.

## 7. Engineering rules (apply to every phase)

**Stack.** All versions follow section 6. Kotlin, Jetpack Compose, Material 3, single Activity, Navigation Compose, Hilt, Room, DataStore, Coroutines and Flow, kotlinx.serialization. Gradle Kotlin DSL with a version catalog. `minSdk 26`, `compileSdk` and `targetSdk` 36 or newer, within what the chosen AGP supports. Before you pin any dependency, look up its current stable version in the official documentation or Maven metadata. Never guess a version number from memory.

**Modules.** `:app` (UI, DI, navigation), `:core:engine` (pure Kotlin/JVM, no Android imports, holds all domain logic and maths), `:core:data` (Room, DataStore, repositories), `:core:ads` (everything AdMob), `:core:ui` (theme and shared components). The engine must be testable with plain JUnit.

**Platform behaviour.** Edge-to-edge with correct insets, predictive back, rotation and process-death safe, phones, tablets and foldables, light and dark theme. Every native library must support 16 KB memory pages. No work on the main thread. Cold start under 1.5 s on a mid-range device. Keep the download under 40 MB.

**Accessibility.** TalkBack labels on every control, touch targets of at least 48 dp, font scale up to 200% without clipping, contrast of at least 4.5:1, never colour alone to carry meaning.

**Localization.** All strings in resources from the first commit. Use natural, native-sounding translations for the launch languages, with the correct terms used by players or hobbyists in that country. Format numbers, dates and units by locale.

**Honesty rules for you.**
- Never ship placeholder screens, fake data, fake reviews, TODO buttons or features that do nothing.
- Never claim accuracy that the tests do not show. Show uncertainty to the user when a result is an estimate.
- If a fact, rule, file format or API is uncertain, check the official source. If you cannot verify it, write it in `PROGRESS.md` under "Needs owner check" and choose the safest option.
- Report test results exactly as they are, including failures.

**Play policy rules.**
- Ask for a permission only at the moment the feature needs it, with a short reason first. The app must stay useful when it is denied.
- No background location, no broad storage access, no contacts, no accessibility service, no overlay, no exact alarm.
- Use the system photo picker and the share sheet.
- No brand names, logos or team names in the title, icon or screenshots. Use only original artwork drawn in code or vector, and fonts with an open licence. Record each licence in `LICENSES.md`.
- The app must offer clearly different value from the apps listed in section 2, and from my other apps: its own visual identity, layout and features. Do not reuse a generic template look.

## 8. AdMob implementation

**SDK and consent.** Use the currently recommended Google Mobile Ads SDK for Android. Use the User Messaging Platform (UMP) SDK. Request consent info on every launch, show the form when required, and do not request any ad until `canRequestAds()` is true. Add a "Privacy options" entry in Settings when UMP requires it. Keep all ads code behind an `AdsManager` interface with a no-op implementation for tests and previews.

**IDs.** Debug builds use only Google's sample IDs:

| Format | Sample ID |
| --- | --- |
| App ID | `ca-app-pub-3940256099942544~3347511713` |
| Adaptive banner | `ca-app-pub-3940256099942544/9214589741` |
| Interstitial | `ca-app-pub-3940256099942544/1033173712` |
| Rewarded | `ca-app-pub-3940256099942544/5224354917` |
| Native | `ca-app-pub-3940256099942544/2247696110` |
| App open | `ca-app-pub-3940256099942544/9257395921` |

Release IDs come from `local.properties` or environment variables. Make only the release tasks fail, with a clear message, if any release ID is missing or still a sample ID. Sync and debug builds must still work.

**Placements for this app:**

| Placement | Format | Rule |
| --- | --- | --- |
| Scorecard screen, bottom | Adaptive banner | Hidden in outdoor mode while a dialog is open |
| After a match is finished and saved | Interstitial | Never after a single measurement |
| History list, after every 8 rows | Native | One visible at a time |
| PDF export with club logo and colours | Rewarded | Plain PDF stays free |
| Camera and marking screens | None | Never show ads here |

**Hard limits, enforced in one `AdPolicy` class with unit tests:**
- No interstitial on app launch, on app exit, on the Back button, or while the user is in the middle of a task.
- At most one interstitial in any 6 minutes, and never fewer than two meaningful user actions apart. Never two full-screen ads in a row, of any format.
- No full-screen ad in the first session until the user has completed the core task once.
- App open ads only when the user returns after at least 30 minutes away, never on the first three launches, never over a running task, and never when one is more than 4 hours old.
- Preload full-screen ads. If one is not ready, continue at once and never make the user wait.
- Banners sit in a reserved area with fixed height so that content never jumps, with at least 16 dp between the ad and any control. Hide the banner when the keyboard is open.
- Native ads carry a visible "Ad" label and never look like app content.
- Rewarded ads are always optional, say exactly what the user gets, and give it only in the reward callback.

**Analytics.** Firebase Analytics and Crashlytics, started only after consent allows it. Log `first_core_action`, `core_action_done`, `session_core_count`, `ad_impression` with format and placement, `ad_blocked_by_policy`, and `review_prompt_shown`. No personal data, no free text, no location in events.

**Rating prompt.** Use the Play In-App Review API after the third successful core action, at most once in 90 days, and never right after an ad or an error. Do not ask users for a 5-star rating and do not filter unhappy users.

## 9. Work plan

Create `PROGRESS.md` first. It holds a checklist for each phase, decisions, test results and "Needs owner check". Also create `MEMORY.md` with the architecture, commands and conventions that a new session needs. Update both after each step and commit after each green step. At the end of every phase, `gradlew assembleDebug` must succeed, so that I can open the project in Android Studio at any time.

- **Phase 0, plan.** Read this file fully. Write the architecture, data model, screen list and risks into `PROGRESS.md`. Do not wait for my approval. Then create the empty multi-module project that follows section 6 and prove that `gradlew help` and `gradlew assembleDebug` succeed before you write any feature.
- **Phase 1, engine.** Build `:core:engine` and its tests first. Do not start the UI until every engine test in the acceptance section passes.
- **Phase 2, core flow.** Build the main screens end to end with real data and persistence.
- **Phase 3, remaining features.** Add history, settings, sharing, onboarding and localization.
- **Phase 4, ads and consent.** Add AdMob, UMP, `AdPolicy`, analytics and the review prompt.
- **Phase 5, hardening.** Run unit, Compose UI and screenshot tests, lint, R8 release build, baseline profile, accessibility checks, airplane mode, denied permissions, rotation and process death.
- **Phase 6, release pack.** Produce the files below.

Work through all phases without asking me between them. Stop only if you need a file, key or physical device test that only I can give. In that case finish everything else first, then list exactly what you need.

**Release pack in `/release`:**
1. `store-listing-<locale>.md` for each launch language: title (max 30), short description (max 80), full description (max 4000). Write for people first and use these search phrases naturally, without repetition: lawn bowls measure, lawn bowls scorecard, bowls score app, bowls measuring app, closest to the jack, crown green bowls, bowls score keeper.
2. `screenshots-plan.md`: 8 phone screens and 4 tablet screens, each with its caption and the app state to capture.
3. `PRIVACY_POLICY.md` and `DATA_SAFETY.md`: exact answers for the Play Data safety form, including what AdMob, UMP, Analytics and Crashlytics collect.
4. `CONTENT_RATING.md`: suggested answers for the rating questionnaire, and the "Contains ads" declaration.
5. `RELEASE_CHECKLIST.md`: signing, release ad IDs, app-ads.txt, closed test, staged rollout at 10%, 50% and 100%, and the numbers to watch.

## 10. Acceptance criteria

The app is done only when every line is true and `PROGRESS.md` shows the evidence:

- Synthetic test: render at least 300 top-down scenes with known positions, heights, tilt up to 5 degrees, and noise. The median gap error is under 3 mm and the 95th percentile under 8 mm at a camera height of 1.2 to 1.6 m. Report the real numbers, even if they miss the target.
- In the same set, the stated winner is correct in at least 98% of cases that are not marked "Too close to call".
- A parallax test with a 120 mm bowl next to a small jack shows that the height correction reduces the error.
- No photo is written to shared storage. Cached photos are deleted when the result screen closes, unless the user saves one.
- Every scorecard field can be edited and deleted, and undo restores it. Tests cover singles, pairs, triples, fours and sets play.
- `PROGRESS.md` contains a field-test sheet for me: 20 real measurements with a tape next to the app result.
- A fresh clone in a new folder, with a `local.properties` that contains only `sdk.dir`, passes `gradlew clean assembleDebug` (run this test, do not assume it).
- The AGP version is inside the range supported by the latest stable Android Studio, and no alpha, beta or RC version is used. `PROGRESS.md` shows the version table with links.
- All Gradle wrapper files are committed, and `OPEN_IN_ANDROID_STUDIO.md` exists and matches the real project.
- `PROGRESS.md` asks me to confirm one manual check: open the folder in Android Studio, wait for sync, press Run. Do not claim that you opened Android Studio yourself.
- `gradlew test lint assembleDebug` finishes without errors. `gradlew assembleRelease bundleRelease` also finishes without errors when test release IDs and a temporary keystore are supplied.
- The app works fully in airplane mode, apart from ads.
- `AdPolicy` tests cover every hard limit in section 8.
- No debug or sample ad ID exists in the release build.
- All launch languages are complete, with no English text left in the other languages.

## 11. Out of scope for v1.0

- Live scores online, club management, ARCore distance walking, accounts, subscriptions.
- Any claim that the app is an official measure for competitions.
Keep a short `ROADMAP.md` for ideas that come up. Do not build them now.

Start with Phase 0 now.

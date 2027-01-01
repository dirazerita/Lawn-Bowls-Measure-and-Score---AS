# Release checklist

## 1. Before the build

- [ ] Open the project in Android Studio, sync, press Run (`OPEN_IN_ANDROID_STUDIO.md`).
- [ ] Do the field test on a real green (`PROGRESS.md`, "Field test"). Change the sentence on accuracy in the guide and in the listings if the result is different from the tests.
- [ ] AdMob: create the app and four ad units: adaptive banner, interstitial, native advanced, rewarded. Put the five IDs into `local.properties`.
- [ ] AdMob > Privacy & messaging: create and publish the GDPR message for the EEA, the UK and Switzerland, and the message for US states. Without a published message no ads appear in the UK.
- [ ] Firebase (optional): create the project, add the app, and put `google-services.json` into `app/`. In Google Analytics turn on consent mode for ads if you link the two.
- [ ] Create the upload key and keep two copies of the file and its passwords outside the project.
- [ ] Ask one club player in each country to read the app for ten minutes. The regional words come from public sources and not from a local tester.

## 2. Build

- [ ] Set `versionCode` and `versionName` in `app/build.gradle.kts`.
- [ ] `gradlew test lint assembleDebug`
- [ ] `gradlew :app:bundleRelease`. It stops with a list if an ID or a key is missing.
- [ ] Install the release build on a real phone. Measure, keep a match, share a PDF, and close the app while a match is open.
- [ ] Keep `app/build/outputs/mapping/release/mapping.txt` with the version. The bundle carries it to Play as well.

## 3. Play Console

- [ ] Turn on Play App Signing and upload the bundle.
- [ ] Listing texts from `store-listing-*.md`, pictures from `screenshots-plan.md`.
- [ ] Publish the privacy policy on a web page and enter its address.
- [ ] Data safety, content rating, ads, target age and advertising ID from the files in this folder.
- [ ] Countries: United Kingdom, Ireland, Australia, New Zealand, South Africa, Canada.
- [ ] `app-ads.txt`: put the line that AdMob shows you at the root of the website that stands in your Play developer profile. AdMob needs up to a day to find it.

## 4. Closed test

- [ ] Personal developer accounts that were created after 13 November 2023 need a closed test with at least 12 testers for 14 days in a row before they can apply for production. Older accounts and organisation accounts do not. ([Google's rule](https://support.google.com/googleplay/android-developer/answer/14151465), read on 1 January 2027)
- [ ] Even without that rule, run a test of one week with club players. Ask for ten heads measured beside a tape.
- [ ] Register your own phones as test devices in AdMob. Never tap a live ad.

## 5. Staged rollout

| Step | Share | Stay at least | Go on when |
|---|---|---|---|
| 1 | 10% | 3 days | no new crash group, numbers below are fine |
| 2 | 50% | 4 days | the same |
| 3 | 100% | | |

Stop the rollout at once if the crash rate passes 1%, if matches are lost, or if an ad covers a control.

## 6. Numbers to watch

| Number | Where | Aim |
|---|---|---|
| User-perceived crash rate | Play Console > Android vitals | under 0.5%. Google's limit for bad behaviour is 1.09%. |
| User-perceived ANR rate | Android vitals | under 0.2%. Google's limit is 0.47%. |
| Cold start | Android vitals | under 1.5 s on mid-range phones |
| `first_core_action` within the first day | Firebase | most new users. A low number means that marking is too hard. |
| `session_core_count` | Firebase | rising after week two |
| `ad_blocked_by_policy` | Firebase | expected. A jump after an update points to a fault in the ad rules. |
| Rating and words in reviews | Play Console | look for "accurate", "wrong", "ads" |
| Uninstalls in the first day | Play Console | compare with the listing text |

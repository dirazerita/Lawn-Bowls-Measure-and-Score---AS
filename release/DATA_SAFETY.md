# Data safety form

Answers for **App content > Data safety** in the Play Console. They describe the app as it is in this repository, plus what Google says about its own libraries. You submit the form, because the answers are your statement.

Sources, read on 1 January 2027:
- Google Mobile Ads Next-Gen SDK: https://developers.google.com/admob/android/next-gen/privacy/play-data-disclosure
- Google Analytics for Firebase: https://support.google.com/analytics/answer/11582702
- Firebase Crashlytics, Installations, Sessions: https://firebase.google.com/docs/android/play-data-disclosure

Google's page does not list the consent library (UMP) on its own. It stores the consent choice on the phone and asks Google's server which form to show. The ad library's answers below cover that.

## First questions

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **Yes** |
| Is all of the user data encrypted in transit? | **Yes** |
| Do you provide a way for users to request that their data is deleted? | **Yes**, through the contact address in the privacy policy. Answer **No** if you will not handle such requests. |
| Does your app allow account creation? | No |

## Data types

"AdMob" applies to every release. "Firebase" applies only if you add `google-services.json` before you build.

| Data type | Collected | Shared | From | Required or optional | Purposes |
|---|---|---|---|---|---|
| Location > Approximate location | Yes | Yes | AdMob (from the IP address), Firebase (from a masked IP address) | Required | Advertising, analytics, fraud prevention |
| App activity > App interactions | Yes | Yes | AdMob, Firebase | Required | Advertising, analytics, fraud prevention |
| App info and performance > Crash logs | Yes | Yes | AdMob, Firebase Crashlytics | Required | Analytics, fraud prevention |
| App info and performance > Diagnostics | Yes | Yes | AdMob, Firebase | Required | Analytics, fraud prevention |
| Device or other IDs | Yes | Yes | AdMob (advertising ID, app set ID), Firebase (installation ID) | Required | Advertising, analytics, fraud prevention |

"Shared" is Yes because of AdMob. None of these types is processed only for a moment, so answer **No** to "processed ephemerally".

## What to answer "No" for, and why

| Data type | Why not |
|---|---|
| Photos and videos | Photos stay in the app's private storage and are never sent. Data that only stays on the phone does not count as collected. |
| Name, e-mail and other personal info | Player names stay on the phone. They are never in an analytics event. |
| Precise location | The app asks for no location permission. |
| Files and docs | A PDF or picture leaves the phone only when the user shares it. That is the user's own act. |
| Contacts, calendar, messages, audio, health, financial info, web history | The app does not touch them. |

## Check again when

- you add or update a Google library, because Google changes these pages
- you turn on mediation in AdMob, because each partner collects data of its own
- you add `google-services.json`

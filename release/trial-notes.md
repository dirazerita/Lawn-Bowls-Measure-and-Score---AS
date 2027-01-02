**Trial build for testing on a phone. It is not the Google Play version.**

Bowls Measure takes one photo of the head from above, shows which bowl is closest to the jack, and keeps the scorecard.

**Install:** open the APK on a phone with Android 8.0 or newer and allow the install from your browser or file app. The app is called "Bowls Measure Trial".

**What this build is**
- The shrunk release code of version 1.0.0.
- All ads are Google's test ads. They earn nothing.
- No analytics and no crash reports are sent.
- It is signed with a temporary test key that no longer exists. A later trial build cannot install over this one: remove this one first. Your saved matches go with it.
- It has its own app ID, `com.jodmdia.bowlsmeasure.trial`. The later Google Play version installs beside it and does not take over its matches.

**Tested:** automatic tests and emulators with Android 8 and 16. On 300 computer-made photos the median error was 1.5 mm, 95% were under 6.5 mm and the worst was 14.3 mm.

**Not tested**
- A real phone: camera, level sensor, sunlight, TalkBack.
- A real green. Nobody has compared the app with a tape measure yet.
- Real ads and the real consent form.

So do not settle a close shot with this build. Measure by hand as well.

`SHA256SUMS.txt` holds the checksum of the APK.

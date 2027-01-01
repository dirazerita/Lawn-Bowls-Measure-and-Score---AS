# PROGRESS

Status of every phase, decisions, test evidence and open checks. Update after each step.

## Checklist

### Phase 0, plan
- [x] Master prompt read in full, architecture, data model, screens and risks written (below)
- [x] Versions looked up in official sources (table below)
- [x] Multi-module project, Gradle wrapper, `.gitignore`, `.gitattributes`
- [x] `gradlew help` and `gradlew clean assembleDebug` pass on a fresh clone with only `sdk.dir` (GitHub Actions)

### Phase 1, engine
- [x] Camera intrinsics, crop, rotation, tilt
- [x] Circle and oval fit, tap assistant, auto-detect
- [x] Gap geometry with height correction, Monte Carlo uncertainty, shots count
- [x] Scorecard engine: singles, pairs, triples, fours, sets play, free format, edit, delete, undo, redo
- [x] All engine tests of the acceptance section pass

### Phase 2, core flow
- [ ] Theme and shared components (`:core:ui`)
- [ ] Storage (`:core:data`)
- [ ] Home, Camera, Mark and result, Match setup, Scorecard

### Phase 3, remaining features
- [ ] History, players, statistics, settings, guide, first-run page
- [ ] Share as image and PDF
- [ ] en-GB, en-AU, en-NZ, en-ZA, en-CA

### Phase 4, ads and consent
- [ ] `AdPolicy` with tests, AdMob, UMP, analytics, review prompt

### Phase 5, hardening
- [ ] Unit, Compose UI and screenshot tests, lint, R8 release build, baseline profile
- [ ] Accessibility, airplane mode, denied permission, rotation, process death

### Phase 6, release pack
- [ ] `/release` files, `OPEN_IN_ANDROID_STUDIO.md`, `ROADMAP.md`, `LICENSES.md`

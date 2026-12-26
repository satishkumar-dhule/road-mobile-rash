## Summary

<!-- Briefly describe what changed and why. -->

## Linked Issue / Work Package

- Work Package: `Sprint X / WP-X.Y`
- Issue: `#` (or `N/A`)

## Verification Checklist

- [ ] **Option A 2.5D Canvas preserved** — zero OpenGL ES, Filament, or unwanted native `.so` dependencies reintroduced
- [ ] **Raster assets in `drawable-nodpi/`** — PNG/JPG/WebP assets live under `app/src/main/res/drawable-nodpi/` (only XML drawables in `res/drawable/`)
- [ ] **Teen / PEGI 12+ copy checked** — player-facing text, banners, and catalog entries avoid graphic harm wording and trademarked names
- [ ] **Track Music unaffected / tested** — `TrackMusicProfiles` / `RashMusicEngine` behavior, independent music toggle, and audio focus remain intact
- [ ] **`python3 .github/scripts/check_repo_hygiene.py` clean** — no XML, resource ref, size budget, clutter, or regression errors
- [ ] **Unit tests & lint noted** — `./gradlew testDebugUnitTest` and `./gradlew lintDebug` results recorded below (note if skipped due to missing local Android SDK)
- [ ] **No secrets staged** — no `.jks`, `.keystore`, `.p12`, `keystore.properties`, `.env`, or `google-services.json` files included

## Screenshots / Video

<!-- Attach before/after visuals for UI, HUD, canvas, or asset changes. Delete or mark N/A for CI/docs-only PRs. -->

| Screen / Scenario | Before | After | Device / API Level |
| :--- | :---: | :---: | :--- |
| <!-- e.g. Coast circuit HUD --> | <!-- image/video or N/A --> | <!-- image/video or N/A --> | <!-- e.g. Pixel 7 / API 34 --> |

## Test Results

- `check_repo_hygiene.py`: <!-- pass / output summary -->
- `testDebugUnitTest`: <!-- pass / N/A -->
- `lintDebug`: <!-- pass / N/A -->

## Notes / Follow-ups

<!-- Call out risks, deferred work, or anything reviewers should double-check. -->

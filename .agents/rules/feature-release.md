---
trigger: always_on
description: Automatically build the signed release APK, commit, and push whenever a new feature is added
---

# Post-Feature Auto-Release, Commit, and Push

Whenever you finish adding a new feature to WM Keyboard (unless the user explicitly asks to skip committing, pushing, or building the APK):

1. **Verify the feature**: Ensure the relevant unit tests and Kotlin compilation pass before releasing.
2. **Generate the signed release APK**: Follow `.agents/rules/release.md` to bump `wmkb.versionCode` and `wmkb.versionName` in `gradle.properties`, build `:app:assembleIntlRelease`, and sign + verify `wm-keyboard-<versionName>.apk`.
3. **Commit and push**:
   - Stage the feature changes and the updated `gradle.properties` (do not commit build artifacts under `app/build/`).
   - Create a concise, descriptive git commit for the feature and version bump.
   - Push to the current branch's remote (`git push`).
4. **Report**: Include the commit hash/message, push status, and the signed release APK path, version, and file size.

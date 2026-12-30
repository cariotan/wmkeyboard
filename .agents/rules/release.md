---
trigger: model_decision
description: Procedure for building and signing a release APK of WM Keyboard
---

# Release APK Build Rules

When asked to build a release APK for this project:

1. **Bump the version** in `gradle.properties`:
   - Increment `wmkb.versionCode` by 1.
   - Increment the patch number of `wmkb.versionName` (e.g. `0.6.11` → `0.6.12`), unless the user specifies a different version.
2. **Set environment variables** before invoking Gradle on Windows:
   - `JAVA_HOME = C:\Program Files\Android\Android Studio\jbr`
   - `ANDROID_HOME = C:\Users\cario\AppData\Local\Android\Sdk`
3. **Build the `intl` release APK**:
   - Run `.\gradlew.bat :app:assembleIntlRelease`
   - Output: `app\build\outputs\apk\intl\release\app-intl-release-unsigned.apk`
4. **Sign and name the APK**:
   - Sign `app-intl-release-unsigned.apk` into `app\build\outputs\apk\intl\release\wm-keyboard-<versionName>.apk` using Android SDK `apksigner.bat` (latest installed under `$env:LOCALAPPDATA\Android\Sdk\build-tools\`).
   - If no custom release keystore is configured in `local.properties` or `RELEASE_STORE_FILE`, sign with the local keystore at `C:\Users\cario\.android\debug.keystore` (`--ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android`).
   - Verify the signed APK with `apksigner.bat verify`.
5. **Report** the signed APK path (`wm-keyboard-<versionName>.apk`), version name/code, and file size.

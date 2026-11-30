# Build and release Anchor

## Local builds

Use JDK 17 and the checked-in Gradle wrapper. Android needs SDK platform 36, Android build-tools 35.0.0, NDK 27.0.12077973, and CMake 3.22.1. Set `ANDROID_HOME` to the SDK location. The Android build retrieves the pinned llama.cpp source on the first native build. Maven dependencies are resolved through the Gradle configuration.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
python3 tools/verify_android_apk.py
```

The Android debug APK is under `app/build/outputs/apk/debug/`. The default ABI is `arm64-v8a`. Use an ARM64 Android device for runtime and onboarding checks.

On Windows, use PowerShell and JDK 17. MSI and EXE packaging also requires WiX v3 on `PATH`.

```powershell
.\gradlew.bat :shared:desktopTest :desktopApp:test
.\gradlew.bat :desktopApp:run
.\gradlew.bat :desktopApp:packageReleaseMsi :desktopApp:packageReleaseExe -PanchorDesktopVersion=1.0.0
```

The Windows installers are under `desktopApp/build/compose/binaries/main-release/`. Verify focus and native blocking on Windows before distribution.

## Optional local models

On Android, download Captain in onboarding or Settings → AI. The pinned GGUF asset is hosted by Anchor-legacy. On Windows, configure a compatible `llama-server.exe` and the GGUF in Settings → Local AI. An optional TinyBERT ONNX bundle can be loaded from `%APPDATA%\Anchor\models\tinybert-onnx` or a path set in `ANCHOR_TINYBERT_ONNX`. The apps ship without model weights and use built-in task tools when the optional models are unavailable.

## Publish version 1.0.0

The repository cutover moves the old public project to `chentaot1/Anchor-legacy` and reserves `chentaot1/Anchor` for the new source. Check that the pinned Captain asset is downloadable from the legacy repository before publishing the new Android release. Reusing the old repository name replaces its redirects, so existing installs that reference the old model URL may need to download the model from the legacy release manually.

The GitHub Actions workflows publish `Android v1.0.0` from `android-v1.0.0` and `Windows v1.0.0` from `desktop-v1.0.0`. Both tags should point to the verified source commit. Android’s `versionCode` is 8 and increases with every later Android release.

Before creating the Android tag, configure the following Actions secrets on the repository. Keep the keystore in a secure backup and use the same key for later Android releases.

- `ANCHOR_ANDROID_KEYSTORE_BASE64`
- `ANCHOR_ANDROID_STORE_PASSWORD`
- `ANCHOR_ANDROID_KEY_ALIAS`
- `ANCHOR_ANDROID_KEY_PASSWORD`

The Android workflow builds and verifies a signed release APK. An installed APK can update in place only when its application ID and signing certificate match. If the signing key differs, export any data before replacing the old app. Windows v1.0.0 is a fresh installer release and Windows may treat it as a downgrade from a legacy installation with a higher version. Export a backup before changing installations.

```sh
python3 tools/verify_public_source.py
git tag -a android-v1.0.0 -m 'Android v1.0.0'
git tag -a desktop-v1.0.0 -m 'Windows v1.0.0'
git push origin refs/tags/android-v1.0.0 refs/tags/desktop-v1.0.0
```

After Actions completes, verify both GitHub Releases include their respective files and test installation on each target platform. The Windows installers are unsigned.

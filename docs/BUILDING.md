# Build and release Anchor

## Local builds

Use JDK 17 and the checked-in Gradle wrapper. Set `ANDROID_HOME` to your Android SDK directory or put `sdk.dir` in a local `local.properties` file at the repository root. Gradle configures the Android module when running desktop tasks, so Windows development needs an SDK path too. For example, a Windows `local.properties` could contain `sdk.dir=C:/Android/Sdk`.

To build Android, install SDK platform 36, build-tools 35.0.0, NDK 27.0.12077973, and CMake 3.22.1. The Android build retrieves the pinned llama.cpp source on the first native build. Maven dependencies are resolved through the Gradle configuration.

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

## On-device models

On Android, download Captain in onboarding or Settings → AI. On Windows, download the same GGUF and configure it with a compatible `llama-server.exe` in Settings → Local AI. [Download Captain · Supra Q8](https://github.com/chentaot1/Anchor/releases/download/android-v1.0.0/Supra2.5-Captain-Q8_0.gguf)

Android and Windows include TinyBERT ONNX for offline task extraction and prioritization. Gradle downloads the bundle and checks its SHA-256 before packaging. To use an existing copy, pass `-PanchorTinyBertBundle=/path/to/anchor-tinybert-onnx.zip` to Gradle.

## Publish a new release

Android and Windows release independently through `android-v*` and `desktop-v*` tags. For an Android release, update `versionName` and increment `versionCode` in `app/build.gradle.kts`. Android v1.0.0 uses `versionCode` 8. Windows release builds take their version from the tag. Add release notes under `docs/releases/` for the platform and version you are publishing.

Before pushing an Android release tag, configure the following repository Actions secrets with the key that signed Android v1.0.0. Keep the keystore and password in a secure backup.

- `ANCHOR_ANDROID_KEYSTORE_BASE64`
- `ANCHOR_ANDROID_STORE_PASSWORD`
- `ANCHOR_ANDROID_KEY_ALIAS`
- `ANCHOR_ANDROID_KEY_PASSWORD`

The Android workflow builds and verifies a signed release APK. An installed APK can update in place only when its application ID and signing certificate match. Check that the pinned Captain download is available before releasing Android.

For example, to release both platforms at version 1.0.1 from the verified source commit, run the following commands.

```sh
python3 tools/verify_public_source.py
git tag -a android-v1.0.1 -m 'Android v1.0.1'
git tag -a desktop-v1.0.1 -m 'Windows v1.0.1'
git push origin refs/tags/android-v1.0.1 refs/tags/desktop-v1.0.1
```

After Actions completes, verify that each GitHub Release contains the expected files and test installation on the target platform. Update the version and download links for that platform in the README. Keep the tagged source and its build instructions available with the release, and preserve the third-party notices and Windows `runtime/legal` directory. The Windows installers are unsigned.

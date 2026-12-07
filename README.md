# Anchor

Anchor is an offline-first planner for Android and Windows. Capture tasks, choose a next action, and run focus sessions with optional distraction controls. The Android app offers Student mode for syllabus imports, assignments, and course reminders. Turn it off in onboarding or under Settings → Planning for everyday planning.

## Downloads

| Platform | Download |
| --- | --- |
| Windows 11 · v1.0.2 | [MSI installer](https://github.com/chentaot1/Anchor/releases/download/desktop-v1.0.2/anchor-desktop-1.0.2-setup.msi) · [EXE installer](https://github.com/chentaot1/Anchor/releases/download/desktop-v1.0.2/anchor-desktop-1.0.2.exe) |
| Android 9+ · v1.0.2 | [Signed APK for ARM64](https://github.com/chentaot1/Anchor/releases/download/android-v1.0.2/anchor-android-1.0.2.apk) |

[Release notes and older versions](https://github.com/chentaot1/Anchor/releases)

The Windows installers include a Java runtime.

On Android, open the downloaded APK and allow installation from your file manager or browser if Android prompts. To enable app protection, open **More → App Blocker → Accessibility settings** and enable Anchor. On Samsung devices, set Anchor’s battery usage to **Unrestricted** so Android can keep the service running.

Planning and focus work offline. Anchor includes TinyBERT for on-device task extraction and prioritization. Captain’s local model is an optional download for generative tools. Review imported deadlines before using them in your plan.

## Build and release

- [Build the apps, run tests, and publish a release](docs/BUILDING.md)
- [Shared theme and design tokens](DESIGN.md)
- [Third-party notices](licenses/THIRD_PARTY_NOTICES.txt)

The [Android app](app/) and [desktop app](desktopApp/) use [shared Kotlin code](shared/) for planning logic, AI triage, and theme tokens.

The original project history and longer development notes live in [Anchor Legacy](https://github.com/chentaot1/Anchor-Legacy), along with the [desktop feature demos](https://github.com/chentaot1/Anchor-Legacy/tree/docs/core-feature-demos). This source is licensed under [AGPL-3.0-only](LICENSE). Third-party components retain their own licenses.

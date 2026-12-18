# Sound Vault

Sound Vault is an Android playlist downloader built with Expo, React Native and Kotlin. It converts audio to MP3 and publishes each completed track to `Music/SoundVault/<playlist>`.

- Choose 128, 192 or 320 kbps.
- Track saved and pending songs, including files already present in the playlist folder.
- Continue with the screen locked and stop from the notification or app.
- Restart a playlist to download missing tracks.

Use only media you have permission to download. Source availability and supported formats depend on yt-dlp. The original test build checks for nightly yt-dlp updates when starting a download. The F-Droid configuration uses only its bundled engine.

## F-Droid and licensing

See the [unsigned build instructions and submission checklist](fdroid/README.md). This project has not yet been accepted into F-Droid.

The combined Android application is distributed under [GPLv3](COPYING). The [Expo MIT notice](LICENSE) is preserved. See [distribution and source notices](DISTRIBUTION.md) for third-party components.

## Run on Android

Install Node.js with npm, a JDK and the Android SDK. Start an emulator or connect an Android phone with USB debugging enabled. From the repository root, run

```sh
npm ci
npm run android
```

The first Android build generates the native project. Expo Go can preview the interface, but downloads require the custom Android module in `modules/music-downloader`. Allow notifications to see progress and the Stop action in the notification shade.

## Build a local test APK on Windows

Use a short checkout path. The included Gradle initialization script shortens CMake object paths for native dependencies. In PowerShell, after installing dependencies, run

```powershell
npx expo prebuild --platform android
Set-Location android
$env:NODE_ENV = "production"
.\gradlew.bat --init-script ../scripts/windows-paths.gradle :app:assembleRelease "-PreactNativeArchitectures=arm64-v8a,x86_64"
```

The APK is under `android/app/build/outputs/apk/release/`. Use your own signing configuration for distribution.

## Checks

```sh
npx tsc --noEmit
npm run lint
```

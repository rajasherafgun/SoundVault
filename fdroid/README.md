# Preparing Sound Vault for F-Droid

This directory contains a **draft** fdroiddata recipe. It refers to a planned release tag. The app is not listed or approved. See the [inclusion policy](https://f-droid.org/en/docs/Inclusion_Policy/) and [submission guide](https://f-droid.org/en/docs/Submitting_to_F-Droid_Quick_Start_Guide/).

## Build from a clean checkout

Use a separate working copy. The preparation script changes the checkout’s app and package configuration and generates Android sources. It refuses to modify an existing Android project. Use the Android SDK with platform and build tools 37, NDK 27.1.12297006, CMake 3.22.1, a compatible OpenJDK and Node.js with npm. Set ANDROID_HOME to the SDK location.

```sh
npm ci --no-fund --no-audit
node scripts/prepare-fdroid.cjs
cd android
NODE_ENV=production EXPO_OFFLINE=1 EXPO_NO_TELEMETRY=1 ./gradlew :app:assembleRelease -PreactNativeArchitectures=arm64-v8a,x86_64
cd ..
python3 scripts/check-fdroid.py
```

On Windows use the Gradle initialization script described in the [main README](../README.md) for the assembly step. The output is `android/app/build/outputs/apk/release/app-release-unsigned.apk`. Leave it unsigned for the F-Droid build process.

The package ID is `io.github.rajasherafgun.soundvault`. It installs separately from the original testing application and has independent app data. Shared MP3s created by a different installation may be invisible to the duplicate check. The F-Droid build uses the bundled downloader without the nightly engine updater. Its supported websites can change between releases.

The local candidate check examines the manifest, selected DEX strings, native libraries and signing status. It does not replace fdroidserver's source and binary scans.

## Candidate 1.0.0 verification

- A fresh Windows checkout with Node 26.13.1 and npm 11.20.0 installed the lockfile, generated Android sources offline and assembled the unsigned ARM64 and x86-64 release with Gradle 9.4.1.
- The manifest and APK checks passed. A separate local comparison of the DEX class names against the [SUSS signatures](https://fdroid.gitlab.io/fdroid-suss/suss.json) found no matches. This check covered class names only.
- An emulator running a test-signed copy saved both entries of a local two-track playlist to public Music storage. The log confirmed the bundled yt-dlp 2025.11.12 executable and warned that it was older than 90 days. Test live website compatibility with authorized sample media before release.
- The local build did not run inside the F-Droid Linux build environment. The recipe and source scan remain unverified there.

## Before requesting inclusion

- Verify public development history or document a qualifying exception, such as evidence of actual users. Check for package ID collisions.
- Review [licensing and corresponding source](../DISTRIBUTION.md) for the exact shipped libraries, including native binaries. Check the final APK with the F-Droid scanner. Resolve findings rather than applying broad scan exclusions.
- Verify the Node/npm environment, Gradle and SDK versions in the F-Droid build environment. The draft uses manual updates. Increment the version code in the preparation script and update the app version and changelog for each subsequent release.
- Choose the release commit and tag it. Replace the draft tag in the recipe with the full reviewed commit hash. Copy the recipe into the metadata directory of a local fdroiddata checkout. Run these checks there before proposing a merge request.

```sh
fdroid lint io.github.rajasherafgun.soundvault
fdroid build --verbose --test io.github.rajasherafgun.soundvault:1
```

## Maven artifact checksums

SHA-256 of the local io.github.junkfood02.youtubedl-android 0.18.1 artifacts. Compare against published files and source during review.

```text
e0c0530bdbdf203e1598e900085d3582e27360731872872f3a67f23a9b24c0b5  common-0.18.1.aar
0a87ffa6cf912b0fe76c1a99b9107f543ee2f247935fae2c71f0822eb7bc5f49  ffmpeg-0.18.1.aar
579b5fb480892b1abc2b218c2089699d52759cc8d7ba256bf876453f0365faef  library-0.18.1.aar
```

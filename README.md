# LolwutPlayer

> [!WARNING]
> **Disclaimer & Intended Use:** This software and its source code are intended for scientific and research purposes. In accordance with the [MIT License](./LICENSE), this software is provided "AS IS", without warranty of any kind, express or implied, including but not limited to the warranties of merchantability, fitness for a particular purpose, and noninfringement. In no event shall the authors or copyright holders be liable for any claim, damages, or other liability arising from, out of, or in connection with the software or the use or other dealings in the software.

LolwutPlayer is an AAOS (Android Automotive OS) app used for a university research project to measure the amount of distraction when drivers have TV running while driving. The app allows playing streaming video from `*.m3u` and `*.ts` files and other URLs while driving. It has all the entitlements to play video while the vehicle is driving. 

![Screenshot of LolwutPlayer](screenshot.png)

## User interface

LolwutPlayer has a very simple user interface that allows the user to insert a URL and press play. It then plays the video stream in full screen. When the user touches the screen during playback, and exit button appears. To simplify conducting the experiment with the participants, the app also stores the last 8 URLs previously played so the researcher does not have to reenter the URLs all the time. Below the recent URLs, a list of example channels (German public broadcasters, defined in [app/src/main/res/raw/examples.m3u](app/src/main/res/raw/examples.m3u)) can be started with a single tap.

## Emulation during development

The experiment is conducted with `Polestar 4` vehicles. Use the `Polestar_4.avd` emulator file to execute the app during. development.

## Building and running

The app is written in Kotlin and uses [AndroidX Media3 (ExoPlayer)](https://developer.android.com/media/media3) for playback (HLS, MPEG-TS, MP4, …). Plain `.m3u` files are downloaded and inspected: HLS playlists are played directly, simple URL lists are played as a playlist.

Application ID and Kotlin package: `com.kammerath.LolwutPlayer`.

Requirements: Android SDK 36 and any JDK 17 or newer to launch Gradle. The Gradle daemon always runs on JDK 21 (configured in [gradle/gradle-daemon-jvm.properties](gradle/gradle-daemon-jvm.properties)); if no JDK 21 is installed, Gradle downloads one automatically on the first build.

```sh
./gradlew testDebugUnitTest      # unit tests
./gradlew assembleDebug          # build app/build/outputs/apk/debug/app-debug.apk
emulator -avd Polestar_4 &
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The quickest way to run the app is [emulate.sh](emulate.sh). It builds the APK, boots the `Polestar_4` AVD (or reuses a running one), installs the app and launches it:

```sh
./emulate.sh             # build, boot, install, launch
./emulate.sh --drive     # ...and simulate driving (gear D, 50 km/h)
./emulate.sh --park      # ...and simulate parking
./emulate.sh --no-build --logcat   # reinstall the existing APK and follow the app's log
```

Both activities are declared `distractionOptimized` in the manifest so they stay usable while the vehicle is moving. To simulate driving manually in the emulator:

```sh
adb shell cmd car_service inject-vhal-event 0x11400400 8    # gear: DRIVE
adb shell cmd car_service inject-vhal-event 0x11600207 14   # speed: 14 m/s
```

Note that the system keyboard is blocked while driving, so enter URLs while parked or pick one from the recent URL list.

## Deploying to a Polestar 4 via Google Play (internal testing)

Polestar vehicles only install apps from Google Play; ADB sideloading is not available on production cars. Use an **internal testing track** to distribute the app to the research vehicles. Internal testing releases skip the full Play review and are typically available within minutes.

### 1. Create an upload key (once)

```sh
keytool -genkeypair -v -keystore lolwut-upload.jks -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

Create `keystore.properties` in the project root. Both this file and the keystore are git-ignored. Keep them backed up, because you need the same key for every future upload.

```properties
storeFile=lolwut-upload.jks
storePassword=…
keyAlias=upload
keyPassword=…
```

### 2. Build the release bundle

The easiest way is the [release pipeline](#release-pipeline-github-actions): push a version tag and download the AAB from the GitHub release.

To build locally instead, pass a `versionCode` higher than the last upload:

```sh
./gradlew bundleRelease -PappVersionName=1.2.3 -PappVersionCode=10203
# → app/build/outputs/bundle/release/app-release.aab
```

### 3. Set up the app in Play Console (once)

1. Register a developer account at [play.google.com/console](https://play.google.com/console). For a university project, an organization account is recommended.
2. **Create app** → name `LolwutPlayer`, type *App*, *Free*. The package name is fixed by the first upload and must be `com.kammerath.LolwutPlayer`.
3. Under **Test and release → Advanced settings → Form factors**, add **Android Automotive OS** and accept the terms.
4. Fill in the mandatory **App content** declarations: privacy policy, ads (none), data safety (no data collected), target audience, and content rating.

### 4. Upload to the Automotive internal testing track

1. **Test and release → Testing → Internal testing**, then switch the track selector to **Android Automotive OS only**.
2. **Testers** tab: create an email list with the Google accounts of the researchers or vehicles (up to 100), then save.
3. **Create new release** → Play App Signing is enabled by default → upload the `.aab` → add release notes → **Next** → **Save and publish**.
4. Copy the **opt-in link** from the Testers tab.

### 5. Install in the vehicle

1. Open the opt-in link in a browser on a phone or computer, signed in with a tester account, and accept the invitation.
2. In the Polestar 4, sign in to the driver profile with the same Google account.
3. Open **Google Play** in the car, search for *LolwutPlayer* (or open its listing via the opt-in page), and install it. New releases on the track update automatically, or you can update them through Play.

> Note: internal testing is the intended distribution channel for this research app. A public production release would go through Play review, which is unlikely to accept video playback while driving.

## Release pipeline (GitHub Actions)

[.github/workflows/release.yml](.github/workflows/release.yml) builds a signed release whenever a version tag is pushed:

```sh
git tag v1.2.3
git push origin v1.2.3
```

The tag (`v1.2.3`, `1.2.3`, or the short form `v1.2`) sets `versionName` to the version without the `v` and `versionCode` to `major·10000 + minor·100 + patch` (here `10203`; a missing patch counts as 0), so later versions always get a higher code, as Google Play requires. Minor and patch must be 0–99, and the first tagged release must be `1.0` or later.

The workflow runs the unit tests, builds and verifies the signed APK and AAB, and publishes a GitHub release with:

- `LolwutPlayer-<version>-aaos.apk` – install on AAOS emulators or development head units with `adb install`
- `LolwutPlayer-<version>.aab` – upload to the Play Console internal testing track (step 4 above)
- `SHA256SUMS.txt`

### Repository secrets (once)

The pipeline signs with the same upload key as local builds. Add these secrets under **Settings → Secrets and variables → Actions**, or with the GitHub CLI:

```sh
base64 -i lolwut-upload.jks | gh secret set LOLWUT_KEYSTORE_BASE64
gh secret set LOLWUT_KEYSTORE_PASSWORD   # storePassword from keystore.properties
gh secret set LOLWUT_KEY_ALIAS           # keyAlias, e.g. upload
gh secret set LOLWUT_KEY_PASSWORD        # keyPassword
```

The build script reads the same values from the `LOLWUT_KEYSTORE_FILE`, `LOLWUT_KEYSTORE_PASSWORD`, `LOLWUT_KEY_ALIAS` and `LOLWUT_KEY_PASSWORD` environment variables when `keystore.properties` is not present.

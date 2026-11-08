# LolwutPlayer

LolwutPlayer is an AAOS (Android Automotive OS) app used for a university research project to measure the amount of distraction when drivers have TV running while driving. The app allows playing streaming video from `*.m3u` and `*.ts` files and other URLs while driving. It has all the entitlements to play video while the vehicle is driving. 

## User interface

LolwutPlayer has a very simple user interface that allows the user to insert a URL and press play. It then plays the video stream in full screen. When the user touches the screen during playback, and exit button appears. To simplify conducting the experiment with the participants, the app also stores the last 8 URLs previously played so the researcher does not have to reenter the URLs all the time.

## Emulation during development

The experiment is conducted with `Polestar 4` vehicles. Use the `Polestar_4.avd` emulator file to execute the app during. development.

## Building and running

The app is written in Kotlin and uses [AndroidX Media3 (ExoPlayer)](https://developer.android.com/media/media3) for playback (HLS, MPEG-TS, MP4, …). Plain `.m3u` files are downloaded and inspected: HLS playlists are played directly, simple URL lists are played as a playlist.

Requirements: Android SDK 36 and JDK 17–21 (e.g. the JBR bundled with Android Studio).

```sh
./gradlew testDebugUnitTest      # unit tests
./gradlew assembleDebug          # build app/build/outputs/apk/debug/app-debug.apk
emulator -avd Polestar_4 &
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Both activities are declared `distractionOptimized` in the manifest so they stay usable while the vehicle is moving. To simulate driving in the emulator:

```sh
adb shell cmd car_service inject-vhal-event 0x11400400 8    # gear: DRIVE
adb shell cmd car_service inject-vhal-event 0x11600207 14   # speed: 14 m/s
```

Note that the system keyboard is blocked while driving, so enter URLs while parked or pick one from the recent URL list.

# LolwutPlayer

LolwutPlayer is an AAOS (Android Automotive OS) app used for a university research project to measure the amount of distraction when drivers have TV running while driving. The app allows playing streaming video from `*.m3u` and `*.ts` files and other URLs while driving. It has all the entitlements to play video while the vehicle is driving. 

## User interface

LolwutPlayer has a very simple user interface that allows the user to insert a URL and press play. It then plays the video stream in full screen. When the user touches the screen during playback, and exit button appears. To simplify conducting the experiment with the participants, the app also stores the last 8 URLs previously played so the researcher does not have to reenter the URLs all the time.

## Emulation during development

The experiment is conducted with `Polestar 4` vehicles. Use the `Polestar_4.avd` emulator file to execute the app during. development.
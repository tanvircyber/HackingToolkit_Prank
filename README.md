# Hacking Toolkit 🕵️‍♂️➡️🎵

[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

A **harmless prank app** for Android. It looks like a slick all-in-one hacking toolkit (WiFi attacks, Bluetooth jammers, password crackers...) with long, suspenseful "attacks", realistic logs and sound effects. After a minute or two of tension it ends in a **Rickroll**, with dancing cats flying around the screen.

> **Nothing here hacks, jams, tracks or cracks anything.** Every "attack" is pure theater. The only real feature is a read-only list of nearby WiFi network names and Bluetooth device names, the same information any phone already shows in its settings. Nothing is transmitted, stored or sent anywhere.

Built by **Tanvir** ([tanvircyber.github.io](https://tanvircyber.github.io)).

---

## How the prank works

1. The victim opens a polished fake "pentest toolkit" with a boot sequence and 10 modules.
2. They pick a tool, press **scan**, and see **real nearby devices and networks** appear one by one (with radar blips for the wireless tools).
3. They tap a target and press launch. A 1 to 2 minute fake attack runs with phases, live counters, errors, retries and a refusing **Abort** button.
4. At 99% it stalls, then "succeeds"... and the screen glitches, an alarm sounds, and the Rickroll starts fullscreen.
5. Cat GIFs scatter across the screen while a credit banner stays on top. After 15 seconds an **End video** button appears. The end screen says who got them.

## Modules

| Module | What it pretends to do | Device list |
|---|---|---|
| Wifite | Automated WPA/WPS audit | Real nearby WiFi |
| Deauth Flood | Kicks a device off WiFi | Fake |
| WiFi Jammer | Blocks WiFi signals | Real nearby WiFi |
| WPS PIN Cracker | Brute-forces WPS PINs | Real nearby WiFi |
| Evil Twin | Clones an access point, harvests logins | Real nearby WiFi |
| Handshake Capture | Grabs WPA handshakes | Real nearby WiFi |
| BT Jammer | Disrupts Bluetooth devices | Real nearby Bluetooth |
| Speaker Hijack | Takes over Bluetooth speakers | Real nearby Bluetooth |
| IP Tracker | Traces an IP to a location | Fake |
| Password Cracker | GPU hash cracking | Fake |

If scanning isn't possible (permission denied, scan fails, nothing found, or running in a desktop browser), the lists fall back to built-in dummy data, so the prank never breaks.

## How it's built

- **UI**: a single self-contained `index.html` (HTML, CSS, vanilla JS). No frameworks, no external requests.
- **Sound**: all effects (clicks, pings, alarms, glitch) are generated live with the **Web Audio API**, so there are no audio files.
- **Android wrapper**: a tiny Kotlin app around a `WebView` that loads the page from the app's assets.
- **Native bridge**: a `@JavascriptInterface` exposes `Android.scan('wifi' | 'bt')`, `Android.gifs()`, `Android.status()` and `Android.grant()` to the page. Scan results come back through `window.__scan(...)`.
- **WiFi scan**: `WifiManager.startScan()` and `getScanResults()`, showing SSID, security type and channel.
- **Bluetooth scan**: BLE scan plus classic discovery, merged and sorted by signal strength. Unnamed devices are skipped.
- **Permission gate**: the boot sequence checks Location, Nearby devices and the Location switch, and walks the user through enabling them (including the "stopped asking" case).
- **CI**: GitHub Actions builds the APK and publishes it as a release.

## Build it yourself

1. Put your video at `app/src/main/assets/rick.mp4`. Use H.264 video and AAC audio, and compress it:
   ```
   ffmpeg -i input.mp4 -vf scale=-2:720 -crf 28 -movflags +faststart rick.mp4
   ```
   If the file is missing, the app falls back to opening the YouTube link instead.
2. Put your GIFs (6 to 10, under about 2 MB each) in `app/src/main/assets/gifs/`. They are picked up automatically.
3. Build:
   - **GitHub Actions**: push to `main`. The workflow builds the debug APK and attaches it to a new release.
   - **Android Studio**: open the folder, sync Gradle, then Build, Build APK(s).

Requirements: Android 8.0+ (API 26). The debug APK is installable directly. Allow "install unknown apps" for whatever app you open it from.

## Customizing

- **Suspense length**: change the `K` multiplier at the top of the script in `index.html`. Higher means longer attacks.
- **Modules**: each tool is one object in the `T` array (targets, phases, log lines, success text). Phases are `[title, seconds, [log lines]]`.
- **Log tokens**: `{t}` is the selected target, and `@mac`, `@ip`, `@pw` and `@pin` generate random values.
- **Credits and links**: search for `Tanvir` and `tanvircyber.github.io` in `index.html`.

## Permissions (and why)

| Permission | Used for |
|---|---|
| Location | Android requires it to list nearby WiFi and Bluetooth devices |
| Nearby devices (Bluetooth scan / WiFi) | Same scans on Android 12+ |
| Internet | Only for the YouTube fallback link |

Location access is used only to let Android return scan results. The app never reads or stores your actual location.

## Troubleshooting

- **Lists show dummy names**: grant Location (precise) and Nearby devices, turn the Location switch on, and turn Bluetooth on for the BT tools. Bluetooth devices without a name are skipped.
- **"App not installed"**: uninstall the previous version first.
- **Video doesn't play**: check the file name and that it is H.264/AAC with `faststart`.
- **Crash on launch**: run `adb logcat -d AndroidRuntime:E *:S` and open an issue with the output.

## Responsible use

This is a joke for friends who will laugh about it afterwards. Don't use it to genuinely scare, scam or mislead anyone, and don't present it as a real security tool. Real security testing needs real tools and, always, permission.

## License

The code is released under the [MIT License](LICENSE). The Rickroll video and GIFs are not part of this project and belong to their owners.

---

Made with ❤️ and a lot of fake logs by **Tanvir**: [tanvircyber.github.io](https://tanvircyber.github.io)

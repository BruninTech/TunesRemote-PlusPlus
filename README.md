# TunesRemote++

TunesRemote++ is a modernized AndroidX and Gradle fork of [TunesRemote+](http://code.google.com/p/tunesremote-plus/) (originally based on Jeffrey Sharkey's TunesRemote). It turns an Android device into a remote control for DACP/DAAP-compatible desktop music players—such as Apple iTunes, OwnTone (`forked-daapd`), and MonkeyTunes for MediaMonkey—over local Wi-Fi.

## Status

- **Current version**: `0.6` (`versionCode 2`)
- **Platform**: AndroidX + Gradle (`minSdk 21` / Android 5.0, `targetSdk 34` / Android 14)

## Requirements

- **Runtime**: Android 5.0+ device on the same Wi-Fi network as a DACP/DAAP server (with multicast/mDNS discovery enabled or manual IP entry)
- **Build**: Java JDK and Android SDK (`compileSdk 34`) or Android Studio

## Building

From the repository root:

```bash
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Downloads

Debug APKs (`TunesRemote++-debug-apk`) are automatically built on every push to `master` and can be downloaded from the **Actions** tab on GitHub.

## AI Credits

AI tools and models used to build this fork:

- Sonnet 5 (medium) — Claude Desktop (free plan)
- Sonnet 5.5 (medium and high) — Claude Desktop (free plan)
- Gemini 4 Neon (high) — Google Antigravity CLI (`agy`)

## License & Credits

Licensed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE) for the full text.

- Copyright (C) 2008 Jeffrey Sharkey
- Copyright (C) 2010 TunesRemote+
- Copyright (C) 2026 BruninTech

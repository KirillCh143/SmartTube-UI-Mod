# SmartTube UI Mod

**English** | [Русский](README.ru.md)

An unofficial fork of [SmartTube](https://github.com/yuliskov/SmartTube), a free and open-source YouTube client for Android TV. This is the `mod` branch: the upstream release `32.97s` plus a redesigned TV interface and a few startup-speed improvements.

> This is **not** the official app. It is built and signed separately (package `org.smarttube.mod`), installs **next to** the original SmartTube and keeps its own data, so you need to sign in again. Use the official releases if you want the upstream build.

[![Latest release](https://img.shields.io/github/v/release/KirillCh143/SmartTube-UI-Mod?label=release)](https://github.com/KirillCh143/SmartTube-UI-Mod/releases/latest)

## Screenshots

![Home](images/mod/home.jpg)
*Home: fixed header with the account, sidebar with outline icons (filled for the selected page), new cards.*

![Loading](images/mod/loading.jpg)
*A skeleton of the page instead of a spinner while the list is loading.*

![Settings](images/mod/settings.jpg)
*Settings: the pages on the left, their items on the right.*

![Search](images/mod/search.jpg)
*TV-style search with suggestions and an on-screen keyboard.*

![Player](images/mod/player.jpg)
*Player with the new controls layout.*

## What is different from upstream

### Interface
- TV home screen: fixed header, sidebar with icons (filled when selected), new cards.
- Settings page with a sub-items panel; RIGHT enters the items.
- TV-style search page with an on-screen keyboard and a results skeleton.
- Channels page in the same look.
- Skeleton loading on the browse, Shorts and search pages, a dots spinner elsewhere.
- New player controls layout and icons in the sidebar style.
- New app icon, banner and logo, a News icon in the sidebar.

### Features
- **Prepare the focused video in advance** (Player → Misc, on by default). While a card is focused, its stream info is fetched in the background (no playback, nothing is sent to the history), so Play finds it ready.
- **Fast start buffer** (Player → Misc, off by default). Starts the playback from a 0.5 s buffer instead of 2.5 s. On a slow network the video may stall at the very start, so it is optional.
- Updates come from this repository's releases (Settings → About → Check for update). Only the universal APK is published.

Rough numbers (emulator, a few runs, click until the player is ready, median): about 2.9 s without anything, 2.3 s with the prefetch, 1.9 s with both. Your network and device will give different results.

### Fixes
- The selected account is shown in Settings → Accounts.
- The changelog in About is saved before the installer replaces the app.
- The loading skeleton no longer covers Settings while checking for an update.
- The `VISIONOS` client, which YouTube answers with a bot check, is no longer tried when looking for a playable stream.

## Install and update

1. Download `SmartTube_stable_<version>_universal.apk` from [Releases](https://github.com/KirillCh143/SmartTube-UI-Mod/releases).
2. Install it on the TV or box (USB, a file manager, or `adb install`).
3. Sign in with the activation code (`yt.be/activate`) or from a browser.

Later updates are offered inside the app. The update manifest is [`update/smarttube_mod.json`](update/smarttube_mod.json).

## Build

You need JDK 17 and the Android SDK.

```bash
git clone --recurse-submodules -b mod https://github.com/KirillCh143/SmartTube-UI-Mod.git
cd SmartTube-UI-Mod
./gradlew :smarttubetv:assembleStstableDebug
```

The APKs appear in `smarttubetv/build/outputs/apk/ststable/debug/`. A release build (`assembleStstableRelease`) is signed when a `keystore.properties` file with `storeFile`, `storePassword`, `keyAlias` and `keyPassword` exists in the project root; use your own key, the maintainer's key is not published.

`MediaServiceCore` is taken from the [KirillCh143/MediaServiceCore](https://github.com/KirillCh143/MediaServiceCore) fork (branch `mod`): it holds the prefetch and the client list change.

## About the branch

`mod` is the upstream tag plus the mod's commits on top. Release tags look like `32.97s-mod.N` (`<upstream tag>-mod.<N>`). The upstream README is [here](https://github.com/yuliskov/SmartTube#readme).

## License and credits

[MIT](LICENSE), as upstream. SmartTube is by [yuliskov](https://github.com/yuliskov) and contributors; this mod only builds on their work.

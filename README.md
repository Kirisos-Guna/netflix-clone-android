# Netflix Clone for Android

A Netflix-style Android client built with Kotlin and Jetpack Compose. The UI is a
hand-built recreation of the current Netflix phone layout: floating pill navigation,
chips, Top 10 rails, the details page with episodes and downloads, the profile sheet,
and the search page with voice input.

The catalogue and streams come from the NetMirror mobile site through its public
JSON endpoints. Playback runs in a WebView bridge with a native Compose control
layer on top.

> Not affiliated with Netflix, Inc. This is a personal UI study. No content is
> bundled; everything is fetched from the third-party service the user signs in to.

## Screenshots

| Home | Search | Details |
| --- | --- | --- |
| ![Home](docs/screenshots/home.png) | ![Search](docs/screenshots/search.png) | ![Details](docs/screenshots/detail.png) |

| My Netflix | Profile sheet | Who's watching |
| --- | --- | --- |
| ![My Netflix](docs/screenshots/my.png) | ![Profile](docs/screenshots/profile_sheet.png) | ![Profiles](docs/screenshots/profiles.png) |

## Features

- Home with Shows / Movies / Holidays / New & Hot / Categories chips, hero card,
  Top 10 rail, Continue Watching and genre rails built from the live catalogue.
- Categories side panel with the full genre list, plus a derived Anime rail.
- Search page matching the Netflix layout: pill field, voice search, recommended
  list with circular play controls, and a results grid while typing.
- Details page: resume, download row, synopsis, cast, My List / Rate / Share /
  Download actions, season picker and episode list.
- One-tap offline downloads with default tracks (720p, current audio, subtitles
  off), per-episode progress ring, tap to pause/resume, duplicate protection.
- Profiles: create, edit, avatars from show artwork, kids flag, PIN lock,
  per-profile list, ratings, progress and downloads.
- Floating pill navigation with Home / Search / My Netflix.
- Netflix-style splash: measured timing, monotone cubic wordmark reveal, red ring.
- In-app update check against this repository's releases.

## Requirements

- Android 8.0 (API 26) or newer
- A NetMirror account, signed in inside the app

## Install

Download the APK from the [Releases](../../releases/latest) page and sideload it.
The APK is signed with a development key, so Android will warn about installing
from an unknown source the first time.

## Build

```bash
# JDK 17
./gradlew :app:assembleDebug        # debug
./gradlew :app:assembleRelease      # release APK (dev-signed)
```

`local.properties` must point at your Android SDK.

## Updates

On launch the app asks the GitHub releases API for the latest tag. If it is newer
than the installed `versionName`, an "Update available" dialog offers the new APK.
The check is best-effort: no network, no dialog.

## Project layout

```
app/src/main/java/com/netflix/app
  data/        repository, NetMirror API, downloads, profiles, updater
  ui/          navigation, screens, components, theme
  util/        coroutine helpers
docs/screenshots  README images
```

## License

MIT for the code in this repository. Netflix name and marks belong to Netflix, Inc.

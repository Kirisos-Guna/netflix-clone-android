# Netflix Clone for Android

One Android app, three streaming front ends. After the profile gate a **Choose your app** hub
opens the Netflix, Prime Video or JioHotstar experience — each rebuilt in Kotlin + Jetpack
Compose to match the phone apps: measured layouts, bundled Netflix Sans, the native per-letter
splash animation, the real profile gate, the full-screen player with the Episodes panel, and
offline downloads.

Catalogue data and streams come from the same third-party sites the user signs in to. Nothing
is bundled with the APK.

> Not affiliated with Netflix, Inc., Prime Video or JioHotstar. This is a personal UI study.
> No content is bundled; everything is fetched from the third-party services the user signs in to.

## Screenshots

| Choose your app | Who's watching | Home |
| --- | --- | --- |
| ![Choose app](docs/screenshots/choose_app.png) | ![Profiles](docs/screenshots/profiles.png) | ![Home](docs/screenshots/home.png) |

| Search | Details | My Netflix |
| --- | --- | --- |
| ![Search](docs/screenshots/search.png) | ![Details](docs/screenshots/detail.png) | ![My Netflix](docs/screenshots/my.png) |

## Features

### Splash and profiles

- Launch ident rebuilt frame-for-frame from the official app: N appears first, E / T / F / L / I
  are written in stroke order with junction shading, X is drawn last, the whole mark slides
  left 310 px into place, holds, then cuts to black — driven on one frame-clock canvas, no
  bitmaps or video.
- Profile gate matching the phone: hero backdrop with title, avatar row, Add / Edit tiles,
  Edit mode with pencil overlays and Done.
- Profile editor with avatar colour / art picker and kids avatar; the Netflix pencil icon
  redrawn from the real 66 px vector.
- Profile selection leads to **Choose your app**: Netflix card, Prime Video and JioHotstar tiles.
  Back at the root of any front end returns to the hub.

### Netflix

- Home built from the site's own rows: chips (Holidays / Shows / Movies / Games …), hero card
  with Play and My List, Continue Watching, Top 10, genre rails; floating pill navigation with
  Home, Clips, Search and My Netflix.
- Clips tab, My Netflix with Downloads shelf, Continue Watching, Liked, My List.
- Search page with pill field, voice input, Recommended Shows & Movies list and a live results
  grid.
- Details page: Resume / Play, Download row, season picker, episode list, progress bar,
  synopsis and cast, My List / Rate / Share / Download actions.
- Full-screen player with native Compose controls matched to the phone: seek bar with thumb,
  Clip / Speed / Audio & Subtitles / Episodes / Next Ep. row, brightness and lock, casts and
  audio/subtitle sheets, the real **Episodes** panel — horizontal episode cards with
  thumbnails, play rings and progress bars, per-episode download button, duration and synopsis,
  a season picker overlay, and instant episode switching. Captions render white with a soft
  shadow; playback follows the site's host rotation.
- Offline downloads: one-tap movie / episode downloads, quality selection, in-app progress,
  pause / resume, edit mode and an offline player; Lottie micro-animations for ratings,
  My List, play / pause and the downloads intro.
- Per-profile My List, ratings, progress and downloads.

### Prime Video

- Prime front end with home rows, search, details, per-profile watchlist, continue watching
  and resume, quality settings, tracks panel, season picker and downloads.

### JioHotstar

- Hotstar front end with home rows, search, details, player with controls and tracks,
  continue watching and offline downloads.

### App

- Bundled typeface: Netflix Sans (regular / medium / bold / black) for titles and labels,
  bundled mono face for the nav labels — phone font settings cannot change glyph metrics.
- In-app update check against this repository's GitHub releases: shows release notes and
  downloads / installs the new APK.
- Version 1.2.6 (versionCode 11).

## Requirements

- Android 8.0 (API 26) or newer
- Accounts on the third-party sites the app signs in to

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
than the installed `versionName`, an "Update available" dialog shows the release notes
and can download and install the new APK. The check is best-effort: no network, no dialog.

## Project layout

```
app/src/main/java/com/netflix/app
  data/        repository, site API, downloads, profiles, updater
  prime/       Prime Video front end: data, screens, components, theme
  hotstar/     JioHotstar front end: site, repo, home, player, downloads
  ui/          navigation, screens, components, theme, font
  util/        coroutine helpers
app/src/main/res/font   bundled Netflix Sans + mono faces
app/src/main/res/raw    Lottie animation JSON
docs/screenshots        README images
```

## License

MIT for the code in this repository. Netflix, Prime Video, JioHotstar names and marks
belong to their respective owners.

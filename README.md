<div align="center">

<img src="assets/Kusical-new.png" alt="Kusical Music logo" width="120" />

# Kusical Music

**A modern, ad-free Android music experience** — stream the YouTube Music catalog, play lossless FLAC, follow word-by-word lyrics, download for offline listening, and identify the songs around you. Open source, private, and free to use.

</div>

---

## About

Kusical Music is an open-source Android music player built on the YouTube Music catalog — without the ads. It combines streaming, lossless audio, synchronized lyrics, offline downloads, and on-device audio recognition in a single, modern app.

It ships in two build flavors:

- **FOSS** — no Google Play Services; fully self-contained and F-Droid friendly.
- **GMS** — adds Google Cast / Chromecast support.

No account or subscription is required to stream.

---

## Features

### Streaming & Playback

- Ad-free streaming of the YouTube Music catalog
- Lossless audio (16/24-bit FLAC)
- Data Saver Mode for limited connections
- Offline downloads via a dedicated download manager
- Background playback, crossfade, and seamless audio/video switching
- Canvas animations while playing

### Lyrics

- Real-time synchronized lyrics
- Word-by-word sync
- Multiple lyrics sources: LRCLIB, Kugou, Shazam, YouLyPlus, BetterLyrics
- Built-in AI translation

### Discovery

- **Kusical Find** — identify songs playing around you, on device
- **Kusical Brain** — an on-device engine that learns your listening and keeps your queue flowing
- Charts, podcasts, moods, and genres
- Spotify playlist import

### Customization

- Material You theming
- UI density scale and high refresh rate support
- Hide video songs and YouTube Shorts
- Home screen widgets

### Privacy

- No Google account required to stream
- Recognition happens on device
- Optional telemetry only in the GMS build

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language | Kotlin |
| UI | Jetpack Compose, Material 3 (Material You) |
| DI | Hilt |
| Networking | Retrofit, Ktor, OkHttp |
| Persistence | Room, DataStore |
| Media | Media3 (ExoPlayer), MediaSession |
| Images | Coil |
| Audio recognition | ShazamKit & FFT-based fingerprinting (`vibrafp`) |
| Build | Gradle (version catalog) · min SDK 26 · target SDK 36 |

---

## Installation

### Prerequisites

- JDK 21
- Android SDK

### Build from source

```bash
git clone https://github.com/Kusical-Projects/Kusical-Music.git
cd Kusical-Music

# point Gradle at your Android SDK
echo "sdk.dir=/path/to/your/android/sdk" > local.properties
```

Build the app:

```bash
# FOSS variant (recommended, no Google services)
./gradlew assembleUniversalFossDebug

# GMS variant (adds Cast support)
./gradlew assembleUniversalGmsDebug
```

The APK is written to `app/build/outputs/apk/`. The same FOSS build is also exposed through npm for convenience:

```bash
npm install
npm run build
npm run dev
```

See [SETUP.md](SETUP.md) for detailed platform-specific setup. The optional `google-services.json` (Firebase) is only used by the GMS build.

---

## Roadmap

- [x] Core streaming, offline playback, and synced lyrics
- [x] Kusical Find audio recognition
- [ ] F-Droid and Google Play publishing
- [ ] Cloud backup and cross-device sync
- [ ] Chromecast improvements (GMS)
- [ ] Additional recognition and lyrics providers
- [ ] Community-driven translations

---

## Contributing

Contributions of all kinds are welcome — code, translations, bug reports, and feature ideas. Please read [CONTRIBUTING.md](CONTRIBUTING.md) and the [Code of Conduct](CODE_OF_CONDUCT.md) before opening a pull request, and report issues at [github.com/Kusical-Projects/Kusical-Music/issues](https://github.com/Kusical-Projects/Kusical-Music/issues).

---

## Acknowledgments

Kusical Music builds on several excellent open-source projects, including [SimpMusic](https://github.com/maxrave-dev/SimpMusic), [Metrolist](https://github.com/MetrolistGroup/Metrolist), [Vivi Music](https://github.com/vivizzz007/vivi-music), [BetterLyrics](https://better-lyrics.boidu.dev/), [MusicRecognizer](https://github.com/aleksey-saenko/MusicRecognizer), and [zemer-cipher](https://github.com/ZemerTeam/zemer-cipher).

---

## License

Kusical Music is free software released under the [GPL-3.0](LICENSE) license.

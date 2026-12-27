# FM Connect

**Vietnamese Radio, Ad-Free 24/7 International Radio, Vietnamese Podcasts, and Offline Music Player** tailored for **Android Phones**, **Foldable Devices (Z Fold / Z Flip / Pixel Fold)**, **Phone Landscape Mounts**, **Android Auto (Wi-Fi / USB)**, and **Landscape Android Car Head Units**.

🌐 **Language / Ngôn ngữ:** [Tiếng Việt](README.md) | **English**  
📦 **Latest Release:** `v40.0` (`Build 40`) · Android `8.0+` (`minSdk 26`, `targetSdk 35`)  
⬇️ **Download APK:** [GitHub Releases](https://github.com/yeusaigon/FMconnect/releases/latest) · 📜 [Changelog](CHANGELOG.md)

---

## Screenshots

### Landscape Android Car Head Unit (Cockpit Mode)
![FM Connect on Android Car Head Unit](docs/screenshots/car-head-unit.jpg)

### Android Phone
| Home (VN · International · Podcasts) | Full Player & Edge Visualizer | Offline Music (≥ 3 min) |
| :---: | :---: | :---: |
| <img src="docs/screenshots/mobile-home.jpg" width="240" alt="Mobile Home" /> | <img src="docs/screenshots/mobile-player.jpg" width="240" alt="Mobile Full Player" /> | <img src="docs/screenshots/mobile-music.jpg" width="240" alt="Mobile Offline Music" /> |

---

## 1. Built-in Channels (18 Live & RSS Sources)

| Category | Stations / Channels |
| --- | --- |
| **Vietnam Radio (6 stations)** | `610 AM` · `87.7 MHz` · `91.0 HCM` (Urban Traffic) · `92.5 MHz` · `95.6 MHz` · `99.9 MHz` |
| **International 24/7 (6 ad-free streams)** | `BBC World Service` · `Radio Swiss Jazz` · `SomaFM Groove Salad` · `Radio Paradise` · `Radio Paradise Mellow` · `FIP Radio France` |
| **Vietnamese Podcasts (6 built-in + Custom RSS)** | `VnExpress Hôm nay` · `Tuổi Trẻ Tin tức` · `Tri Kỷ Cảm Xúc` · `VnExpress Điểm tin` · `VnExpress Hộp đen` · `Người Thành Công` *(plus custom RSS / Apple Podcasts / keyword search)* |

---

## 2. Key Features

- **5-Posture Adaptive UI (Jetpack WindowManager):**
  - **Foldable Dual-Pane & Tablets:** Left Navigation Rail, station/music browser on the left, persistent **Live Studio Player** on the right with automatic hinge-safe crease avoidance, plus **Master-Detail Settings** (categories on the left, live controls on the right).
  - **Flex Tabletop Mode (Half-Opened L-Shape):** Automatically adapts on Z Fold & Z Flip when folded half-open horizontally — angled upper display shows large artwork, GPS speed, and AI edge visualizer; flat lower deck provides 6 one-tap VN radio presets and oversized transport controls.
  - **Phone Landscape Cockpit:** Seamless non-recreating rotation for car vent mounts with a compact left rail and side-by-side Live Studio Player.
  - **Phone Portrait / Folded Cover Screen:** `3×2` VN station grid, horizontal International carousel, Spotify-style Podcast list, and full-screen Now Playing sheet with bottom-edge **AI Aurora / Spectrum Bars / Pulse Ring** visualizers.
  - **Android Car Head Unit (Wide, Narrow & Split-Screen) & Android Auto (Wi-Fi / USB):** Automatically separates car stereos from Tablets/Foldables (with an explicit `Auto | Car Head-Unit | Tablet` override in *Appearance*), scales gracefully from `6×1` to `3×2` or Maps split-screen without double side rails or cropped labels, and supports Media3 `MediaLibraryService`.
- **Custom Podcast Source Manager:** Paste any RSS URL, Apple Podcasts link, website URL, or search by podcast name to pin custom feeds to Home with configurable display count (`Hidden / 2 / 4 / 6 / All`).
- **Smart Offline Music:** Auto-scans local tracks `≥ 3 min`, remembers playback position (*Smart Resume*), seamlessly falls back to offline music during network outages, and notifies when Radio signal returns.
- **Driver-First Intelligence & 100 Context Scenarios:**
  - Embedded offline Vietnamese voice prompts (412 uncompressed MP3 clips) for frequency announcements, personalized greetings, and Vietnamese solar/lunar holiday notices.
  - **100 Smart Situational Scenarios** distinguishing *Standalone Phone*, *Android Auto Wi-Fi/USB*, and *Direct Android Head-Units* via multi-sensor & GPS verification with zero false indoor alarms.
  - Long-drive rest reminders, ambient light night anti-glare dimmer, built-in DSP equalizer (`Voice`, `Bass`, `Night`), offline vehicle expiry book, emergency hotlines, Home/Work Maps shortcuts, and morning weather.
- **Bilingual UI, Fuzzy Settings Search & Auto-Update:** Instant **Vietnamese ↔ English** interface switch; typo-tolerant bilingual settings search with auto-scroll highlight; Spotify-tinted `4×1` and `2×1` widgets; JSON backup/restore; **built-in GitHub Releases update notifier**.

---

## 3. Privacy & Minimal Permissions

- **Zero** `RECORD_AUDIO` permission (audio visualizer reads internal playback PCM/FFT).
- **Zero** `QUERY_ALL_PACKAGES` permission.
- **Zero** `ACCESS_BACKGROUND_LOCATION` permission.

---

## 4. Installation (End Users)

1. Download the latest `FM-Connect_*_release.apk` from **[GitHub Releases](https://github.com/yeusaigon/FMconnect/releases/latest)**.
2. Install the APK on your Android phone or car head unit.
3. To show FM Connect inside **Android Auto Wi-Fi** (for sideloaded APKs): open *Android Auto Settings* on your phone → tap *Version* multiple times to enable *Developer Mode* → enable **Unknown sources**.

---

## 5. Build from Source

- **Requirements:** JDK 17, Android SDK (`compileSdk 35`, `minSdk 26`), included Gradle Wrapper (`./gradlew`).
- **Run unit tests & build Debug APK:**
  ```bash
  ./gradlew testDebugUnitTest assembleDebug
  ```
- **Build signed Release APK:** Provide your own keystore config (`_keystore/keystore.properties`) or adjust `signingConfigs` in `app/build.gradle.kts`, then run:
  ```bash
  ./gradlew testReleaseUnitTest lintRelease assembleRelease
  ```

---

## Author

**Phan Minh Trí** — Personal project (`vn.personal.vohradio`).

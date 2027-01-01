# LiveBridge (Samsung One UI 9 Edition)

LiveBridge is a pure native Android (**Kotlin + Jetpack Compose**) app styled to the **Samsung One UI 9** design system that converts regular notifications into **Android 16+ Live Updates** (Now Bar / Live Activity-style ongoing chips and cards).

> Based on the original [LiveBridge](https://appsfolder.github.io/livebridge/) project, rewritten from Flutter to native Jetpack Compose with Samsung One UI 9 UI/UX and notification engine improvements in this fork ([`Nessuno6/livebridge`](https://github.com/Nessuno6/livebridge)).

---

## Download

Get the latest signed APK directly from GitHub Releases (or use the built-in updater inside **Settings → Updates**):

- **Releases:** https://github.com/Nessuno6/livebridge/releases

Before installing:
- Requires **Android 16 (API 36)** or newer (tested on Galaxy S25 Ultra / One UI 9, Galaxy Tab S12 Ultra / Android 17, and Galaxy Watch7 / One UI 9 Watch).
- Grant **Notification Access** and **Post Notifications** inside **Home → Permissions**.

> [!IMPORTANT]
> **Upgrading from v2.4.2 or earlier to v2.5.0+ requires a one-time uninstall & reinstall.**
> Starting with **v2.5.0**, LiveBridge uses a new permanent release signing key shared between the phone app (`:app`) and the bundled Wear OS companion app (`:wear`) so Google Play Services Wearable Data Layer can pair them reliably. Android will reject an in-place update (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`) over older builds:
> 1. Open your current LiveBridge → **Settings → Backup & Restore → Export** to save your `.lbst` settings backup.
> 2. **Uninstall** the older LiveBridge build.
> 3. **Install** the latest `v2.5.x` APK.
> 4. Re-grant Notification Access and **Import** your `.lbst` backup.
>
> All future `v2.5.x+` releases will update in-place cleanly via the built-in updater without uninstalling.

---

## Screenshots

### Phone — Light Mode (Galaxy S25 Ultra)

| Home | Rules | Settings |
| :---: | :---: | :---: |
| ![Home Light](assets/screenshots/oneui-phone-home-light.png) | ![Rules Light](assets/screenshots/oneui-phone-rules-light.png) | ![Settings Light](assets/screenshots/oneui-phone-settings-light.png) |

### Phone — True-Black Dark Mode (Galaxy S25 Ultra)

| Home | Rules | Settings |
| :---: | :---: | :---: |
| ![Home Dark](assets/screenshots/oneui-phone-home-dark.png) | ![Rules Dark](assets/screenshots/oneui-phone-rules-dark.png) | ![Settings Dark](assets/screenshots/oneui-phone-settings-dark.png) |

### Tablet — Adaptive Navigation Rail (Galaxy Tab S12 Ultra)

| Home (Light) | Rules (Dark) |
| :---: | :---: |
| ![Tablet Home Light](assets/screenshots/oneui-tablet-home-light.png) | ![Tablet Rules Dark](assets/screenshots/oneui-tablet-rules-dark.png) |

---

## What's New in This Build

- **Pure Native Jetpack Compose + Samsung One UI 9 UI** — Rewritten from Flutter to native Android Compose with One UI 9 tokens (`#F3F3F5` light / `#010102` true-black dark, `#387AFF` accent blue), 26dp flat cards, collapsible hero headers, frosted floating glass bottom capsule, and an adaptive left navigation rail on `>= 600dp` tablets/foldables.
- **Wear OS Companion App (`:wear`) & In-App Watch Installer (`v2.5.0+`)** — Bridges phone Live Updates directly into the **Galaxy Watch Now Bar** via Google Play Services Wearable Data Layer (`MessageClient`), with full-bleed adaptive icons matching the phone, a scrollable tap-to-view Live Updates detail dashboard (battery %, ETA, wattage, temperature, weather, progress bars), and a built-in **Settings → Wear OS companion app** installer (first install over Wireless ADB with a 6-digit pairing code — no PC required — and seamless updates over Wearable `ChannelClient`).
- **Full-Color Left-Side Source Icons & One UI Accent Blue Pill (`v2.4.4` – `v2.5.5`)** — Places the source app/content icon (Weather sun, Wireless debugging gear, Play Store, etc.) directly on the left side of One UI 9 Now Bar cards and notifications instead of LiveBridge's launcher icon, keeps crisp monochrome icons in the status bar chip, and uses LiveBridge's One UI `#387AFF` blue as the default pill tint.
- **3-Tier Wired & Wireless Charging Live Updates (`v2.4.0` – `v2.5.0`)** — Native Now Bar charging card displaying battery %, wattage, temperature, ETA until full, colored progress bars, and distinct One UI icons for **wireless charging** (induction arcs + bolt), **wired charging** (phone + 1 bolt), and **Super Fast Charging 2.0** (phone + 2 bolts).
- **Galaxy Buds Now Bar Controls & Per-Device Bluetooth Icons (`v2.4.0` – `v2.4.2`)** — Live L/R/Case battery chips, native `Off` / `ANC` toggle actions, automatic Bluetooth device recognition, and a per-device One UI icon picker under **Rules → Network & Connections → Device icons**.
- **Upload (`↑`) vs Download (`↓`) Transfer Arrows** — Progress Live Updates automatically distinguish uploads/backups (`↑45%`) from downloads/updates (`↓62%`) and auto-clear completed `100%` transfers.
- **Original Notifications Hidden by Default** — Converted Live Updates (progress, Play Store downloads, OTPs, smart statuses, Wireless ADB, Link to Windows) automatically dismiss or snooze the duplicate source notification by default, with per-app overrides in **Rules → Per-App Behavior**.
- **In-App GitHub Releases Updater** — Checks [`Nessuno6/livebridge`](https://github.com/Nessuno6/livebridge/releases) directly from **Home** and **Settings**.

---

## Core Features

- **Progress & Transfers** — Native and text-based progress conversion with upload/download arrows and automatic completion cleanup.
- **Smart Conversion** — Taxi, food/package delivery, calls, navigation, weather, VPN, and external devices (Link to Windows, USB/Wireless ADB).
- **OTP Extraction** — Detects verification codes with optional one-tap copy / auto-copy.
- **Network Speed Capsule** — Optional live download/upload speed chip with lock-screen visibility controls.
- **Per-App Behavior & Bypass** — Customize icon/title/content sources, source channel exclusions, text filters, and per-app original-notification hiding.
- **Custom Dictionaries & Backup** — Editable multi-language parsing dictionaries (`EN`, `RU`, `ES`, `DE`, `KO`, etc.) and `.lbst` settings backup & restore.
- **Xiaomi Hyper Island Support** — Native Hyper Island integration powered by [HyperIsland-ToolKit](https://github.com/D4vidDf/HyperIsland-ToolKit).

---

## Requirements & Building from Source

This project is now a pure Android Gradle project (no Flutter SDK required):

- **JDK 21**
- **Android SDK** with `compileSdk = 36` (`minSdk = 36`, `targetSdk = 36`)

### Unit Tests

```bash
cd android
./gradlew testDebugUnitTest
```

### Debug APK

```bash
cd android
./gradlew assembleDebug
```

### Release APK

Create `android/key.properties` pointing to your signing keystore, then run:

```bash
cd android
./gradlew assembleRelease
```

The output APK is written to `android/app/build/outputs/apk/release/app-release.apk`.

---

## Permissions & Device Setup

For reliable operation:
- **Notification Listener access** (required to mirror notifications and hide originals)
- **Post Notifications** permission for LiveBridge
- **Live Updates / Promoted Ongoing** permission (on supported Android 16+ / One UI / OEM builds)
- **Unrestricted battery / background activity** to prevent the OS from stopping the listener

---

## Known Issues

- On AOSP, app icon and label behavior may differ from OEM firmware.
- AoD and `isOngoing` behavior vary across OEM vendors.
- Not supported on Chinese OriginOS or CMF devices; limited support on Nothing devices without Progress Glyph indicators.

---

## License

LiveBridge is licensed under **GPL-3.0-or-later**. See [LICENSE](LICENSE).

Redistributed builds, forks, and modified versions must preserve attribution to the original LiveBridge project and provide corresponding source code when distributing APK builds or other binaries.

---

## Credits

- Original **LiveBridge** project ([appsfolder/livebridge](https://appsfolder.github.io/livebridge/))
- [D4vidDf](https://github.com/D4vidDf/HyperIsland-ToolKit) for the Hyper Island toolkit
- [RossSihovsk](https://github.com/RossSihovsk/LiveMedia) for Live Media
- [realMoai](https://github.com/realMoai/NowbarMeter) & [Mystery00](https://github.com/Mystery00/PixelMeter) for Network stats

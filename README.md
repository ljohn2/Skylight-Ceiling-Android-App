# Skylight for Android

Control your [Skylight](https://github.com/cpaczek/skylight) Raspberry Pi ceiling projector from your phone. Dim the projection, switch between Flat Map and Sky Dome, save your favorite setups as scenes or tap a plane to see where it is heading.

[Download the latest signed APK](https://github.com/ljohn2/Skylight-Ceiling-Android-App/releases/latest/download/app-release.apk) · [Release notes](https://github.com/ljohn2/Skylight-Ceiling-Android-App/releases/latest)

Android 7.0 (API 24) or newer · Free and open source

I maintain this independent companion app as `ljohn2`. Cameron Paczek and `skylightceiling.com` are not affiliated with it and do not endorse or maintain it. The app works with both [Cameron Paczek's original server](https://github.com/cpaczek/skylight) and [my fork](https://github.com/ljohn2/skylight).

## What you'll need

- A Raspberry Pi running [Skylight](https://github.com/cpaczek/skylight) or [my fork](https://github.com/ljohn2/skylight) for ceiling projector control.
- An Android phone on the same Wi-Fi network as the Pi.
- An ADS-B receiver if you want local radio data. Public online aircraft feeds also work without a local receiver.

## Controls and Sky

| Controls | Sky |
| :---: | :---: |
| [<img src="docs/screenshots/home.png" width="300" alt="Projector controls with brightness at 80% and Flat Map selected">](docs/screenshots/home.png) | [<img src="docs/screenshots/sky.png" width="300" alt="Sky radar with six aircraft, stars and a 25-mile range">](docs/screenshots/sky.png) |

| Aircraft | Visuals |
| :---: | :---: |
| [<img src="docs/screenshots/aircraft.png" width="300" alt="Local Radio aircraft list with callsigns, altitude, speed and track">](docs/screenshots/aircraft.png) | [<img src="docs/screenshots/settings.png" width="300" alt="Projector themes, aircraft size, trails and custom colors">](docs/screenshots/settings.png) |

The screenshots use simulated flights and a test receiver on an Android emulator. Use your own Pi's address when you connect.

## Install and connect

1. Download [app-release.apk](https://github.com/ljohn2/Skylight-Ceiling-Android-App/releases/latest/download/app-release.apk) on your phone and open it from Downloads.
2. If Android asks, allow your browser or file manager to install unknown apps. You can turn that permission back off afterward.
3. Connect your phone to the same Wi-Fi network as the Raspberry Pi running `skylight-server`.
4. Open Skylight. Under **Connection**, tap **Scan Wi-Fi** (grant Nearby Wi-Fi access if prompted) or type your Pi's address, such as `http://skylight.local:3000` or `http://192.168.1.50:3000`.
5. Tap **Connect**. Once connected, **Projector** controls move to the top of the screen and the status shows **Connected to Skylight Pi**.

Install newer APKs over an existing version to keep your saved Pi addresses, scenes and location profiles.

### If your Pi isn't found

- Confirm `skylight-server` is running on port `3000` and that your phone isn't on a guest Wi-Fi network or VPN that blocks local LAN traffic.
- **Scan Wi-Fi** checks mDNS, `skylight.local:3000` and your local subnet on port `3000`. If your router blocks device-to-device discovery or your server uses a different port, type `http://<pi-ip>:<port>` and tap **Connect**.

## What you can control

### Controls

Skylight opens on **Controls**. When the Pi is connected, adjust brightness or switch between **Flat Map** for distances and **Sky Dome** for the view overhead. Tap **+ Save scene** to save a theme, brightness and projection mode on your phone and recall all three with one tap.

Use **Go to section** to jump to other projector groups:

- **Connection:** Save multiple Pi addresses, scan Wi-Fi or switch between devices.
- **Location and runways:** Search for a city or airport, enter coordinates by hand (tap **Apply coordinates** to send both values together), use your phone's GPS, center on nearby traffic or import runways by IATA/ICAO code.
- **Calibration:** Rotate the projection by hand or with your phone's compass, mirror either axis, rotate labels or turn on the alignment guide.
- **Visuals and labels:** Switch between Ambient, Telemetry and Focus themes, edit colors, size aircraft icons from 6 to 40 px, set trails up to 120 seconds and pick which flight details appear.
- **Filtering and Sky layer:** Choose independent units for speed, altitude and distance, filter by altitude, hide grounded aircraft and toggle stars, constellations, the sun, moon phase, planets, satellites (including the ISS) or Planetarium mode.
- **System:** Restore the Pi's default settings without deleting scenes saved on your phone.

### Sky

Tap **Sky** for a live radar preview. Pinch to zoom, double-tap to reset the range, pause updates or switch to full screen. Tap any aircraft on the radar to inspect its flight details.

Zoom, pause and full screen affect only your phone. Controls inside **Display settings** (mirror, feed, icon and label sizes, stars, planets, satellites and runways) update both the preview and your ceiling projector when connected.

### Aircraft

Search **Aircraft** by callsign, hex code or squawk, or filter to **GPS Only** to show aircraft with positions. Tap any aircraft card to open its full telemetry, copy its callsign or tap **View on Sky** (for aircraft with a GPS position) to highlight it on the radar.

Open **Diagnostics** for message counts, GPS coverage, average signal strength and formatted JSON (**Copy JSON** copies the original payload). Local Radio reads `aircraft.json` directly (`dump1090`, `tar1090`, `readsb`, SkyAware or `/api/aircraft` on the Pi), and Online Feed supports `adsb.fi`, `adsb.lol`, `airplanes.live` and `adsb.one`.

## FAQ

**Does this work with both the original Skylight server and your fork?**

Yes. The app checks `/api/config` on connect and only shows controls the server supports. Cameron Paczek's original server exposes its anonymous daily usage toggle. My fork adds 13 extra sizing controls for labels, rings, sky objects and runways.

**What stays on my phone?**

Saved Pi addresses, scenes and the last synced settings stay on your phone. Location profiles and projector configuration changes sync with your Pi over local Wi-Fi.

**Which features need internet access?**

Local projector control and Local Radio work on your local Wi-Fi network without internet access. Online aircraft feeds (`adsb.fi`, `adsb.lol`, `airplanes.live`, `adsb.one`), city/airport search and satellite orbital updates use the internet.

<details>
<summary>Developer information and project structure</summary>

The app is built with Kotlin and Jetpack Compose (Material 3) and talks directly to the Pi HTTP API without a WebView.

- `app/src/main/java/com/example/skylight/MainActivity.kt`: app entry point, bottom navigation (`ControlPanelScreen`, `LiveRadarScreen`, `RadioDebugScreen`) and back navigation.
- `app/src/main/java/com/example/skylight/model/SkylightModels.kt`: `SkylightConfig` data model, URL presets, airport/constellation catalogs and wire enums matching `skylight-server`.
- `app/src/main/java/com/example/skylight/model/RadioDebugModels.kt`: `RadioAircraft` and `RadioDebugSnapshot` telemetry models.
- `app/src/main/java/com/example/skylight/data/PiControlClient.kt`: HTTP client for `/api/config`, `/api/config/reset`, `/api/status`, `/api/source`, `/api/aircraft`, `/api/geocode` and `/api/airport`.
- `app/src/main/java/com/example/skylight/data/RadioDebugClient.kt`: HTTP client and JSON parser for direct `dump1090` feeds and public ADS-B web APIs.
- `app/src/main/java/com/example/skylight/data/SatelliteTrackerClient.kt`: orbital element fetcher (CelesTrak GP JSON with WhereTheISS fallback) and J2 Keplerian propagation for the ISS and bright visible satellites.
- `app/src/main/java/com/example/skylight/util/RadarProjection.kt`: haversine distance/bearing math, rotated and mirrored canvas projection, altitude colors and unit conversions.
- `app/src/main/java/com/example/skylight/util/SkyAstronomyEngine.kt`: spherical astronomy calculations for bright stars, constellations, naked-eye planets, sun and moon.
- `app/src/main/java/com/example/skylight/util/CompassAlignHelper.kt`: phone magnetometer helper for aligning projector rotation.
- `app/src/main/java/com/example/skylight/util/PiDiscoveryHelper.kt`: Wi-Fi discovery combining mDNS (`_http._tcp.`), direct `skylight.local` probes and a local `/24` port-3000 sweep.
- `app/src/main/java/com/example/skylight/ui/SkylightViewModel.kt`: state management, sparse debounced config patching, server capability detection, status/radar/satellite polling and debug feed state.
- `app/src/main/java/com/example/skylight/ui/theme/Theme.kt`: Material 3 dark cockpit colors and typography.
- `app/src/main/java/com/example/skylight/ui/components/UrlPickerField.kt`: grouped URL dropdown picker with descriptions and preset chips.
- `app/src/main/java/com/example/skylight/ui/components/PaletteEditor.kt`: theme color swatch editor for display palettes.
- `app/src/main/java/com/example/skylight/ui/screens/ControlPanelScreen.kt`: Jetpack Compose control interface with quick-jump bar, Wi-Fi scan and GPS location button.
- `app/src/main/java/com/example/skylight/ui/screens/LiveRadarScreen.kt`: interactive radar and sky dome preview with two-pass label layout, display settings, range controls and aircraft details.
- `app/src/main/java/com/example/skylight/ui/screens/RadioDebugScreen.kt`: searchable aircraft browser with detail sheet, View on Sky action and raw JSON diagnostics.

</details>

## Issues and attribution

- Open bug reports, questions or feature requests for this Android app in this repo's [Issues tab](https://github.com/ljohn2/Skylight-Ceiling-Android-App/issues), not on the upstream Skylight repo.
- Skylight was created by Cameron Paczek at [cpaczek/skylight](https://github.com/cpaczek/skylight).

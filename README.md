# Skylight Android remote control and ADS-B radar preview

Control your [Skylight](https://github.com/cpaczek/skylight) Raspberry Pi ceiling projector from an Android phone. Adjust the brightness, save a projection as a scene, or tap a plane on the radar to see where it's going.

[Download the latest signed APK](https://github.com/ljohn2/Skylight-Ceiling-Android-App/releases/latest/download/app-release.apk) · [Release notes](https://github.com/ljohn2/Skylight-Ceiling-Android-App/releases/latest)

I maintain this independent Android app as `ljohn2`. Cameron Paczek and `skylightceiling.com` have no affiliation with it and don't endorse or maintain it. The app works with both [Cameron Paczek's original server](https://github.com/cpaczek/skylight) and [my fork](https://github.com/ljohn2/skylight).

## Install

1. Open `app-release.apk` on a phone running Android 7.0 (API 24) or newer.
2. Connect your phone to the same Wi-Fi network as the Pi running `skylight-server`.
3. Open **Controls** in Skylight and expand **Connection**. Tap **Scan Wi-Fi** or enter your Pi's address, such as `http://skylight.local:3000`.

## Controls and Sky

| Controls | Sky |
| :---: | :---: |
| [<img src="docs/screenshots/home.png" width="300" alt="Projector controls with brightness at 80% and Flat Map selected">](docs/screenshots/home.png) | [<img src="docs/screenshots/sky.png" width="300" alt="Sky radar with six aircraft, stars and a 25-mile range">](docs/screenshots/sky.png) |

Skylight opens on **Controls**. When the Pi is connected, adjust brightness or switch between Flat Map for distances and Sky Dome for the view overhead. When offline, Connection comes first.

Under **Go to section → Visuals**, choose Ambient, Telemetry or Focus. This sends a theme to the Pi. The phone's Sky view keeps its own colors.

To keep a combination you like, tap **+ Save scene** and give it a name. A scene saves the theme, brightness and projection mode on your phone. Tap its name to restore all three.

Tap **Sky** to see the radar. Pinch to zoom, double-tap to reset the range, or tap an aircraft to open its flight details. You can pause updates or switch to full screen. Aircraft labels get priority when the sky gets crowded.

**Display settings** lets you switch feeds, mirror the view, resize aircraft icons and toggle overlays. The preview uses your projector's filters, units and rotation. In Flat Map, aircraft outside the selected range stay off the radar.

## Aircraft and Visuals

| Aircraft | Visuals |
| :---: | :---: |
| [<img src="docs/screenshots/aircraft.png" width="300" alt="Local Radio aircraft list with callsigns, altitude, speed and track">](docs/screenshots/aircraft.png) | [<img src="docs/screenshots/settings.png" width="300" alt="Projector themes, aircraft size, trails and custom colors">](docs/screenshots/settings.png) |

The screenshots use simulated flights and a test receiver on an Android emulator. Use your own Pi's address when you connect.

Search **Aircraft** by callsign, hex code or squawk. Turn on **GPS Only** to see just the aircraft with positions. Open **Diagnostics** for message counts, GPS coverage, average signal strength and formatted JSON. **Copy JSON** copies the original response.

Local Radio reads `aircraft.json` directly. Online Feed uses your selected provider, location and radius. The app supports `dump1090`, `tar1090`, `readsb` and SkyAware, plus public feeds from `adsb.fi`, `adsb.lol`, `airplanes.live` and `adsb.one`. Compatible servers can read a local file such as `file:///run/dump1090-fa/aircraft.json`.

### Projector settings

Use **Go to section** to jump to a group of controls. The app checks `/api/config` and sends only the settings you change. The original server can expose its anonymous daily usage toggle. My fork adds 13 sizing controls for labels, rings, sky objects and runways.

- Save Pi addresses and location profiles. Find a city or airport, enter coordinates, use your phone's GPS or center the map on nearby traffic. When you enter coordinates by hand, tap **Apply coordinates** to send both values together. Import runways by IATA or ICAO code.
- Rotate the projection by hand or use your phone's compass. Mirror either axis, rotate labels or turn on the calibration overlay.
- Edit the color palette, size aircraft icons from 6 to 40 px and set trails up to 120 seconds long. Choose which flights get labels and whether to show callsigns, airline names, routes, destination times or distances.
- Choose speed, altitude and distance units independently. Filter by altitude, hide grounded aircraft and adjust motion smoothing, extrapolation, stale target timeout and frame rate.
- Show range rings, compass ticks and emergency squawk alerts. Planetarium mode hides aircraft. You can display stars, constellation lines, the sun, moon phase, planets and satellites including the ISS. Move the sky clock up to 12 hours forward or back.
- Reset the Pi's configuration to its defaults under System.

The Android app uses Kotlin and Jetpack Compose (Material 3). It talks to the Pi over your local network without a WebView.

## Project structure

- `app/src/main/java/com/example/skylight/MainActivity.kt`: app entry point, bottom navigation (`ControlPanelScreen`, `LiveRadarScreen`, `RadioDebugScreen`), and runtime location/LAN permission handling.
- `app/src/main/java/com/example/skylight/model/SkylightModels.kt`: `SkylightConfig` data model, URL preset catalogs, airport and constellation catalogs, and wire-format enums matching `skylight-server`.
- `app/src/main/java/com/example/skylight/model/RadioDebugModels.kt`: `RadioAircraft` and `RadioDebugSnapshot` telemetry models.
- `app/src/main/java/com/example/skylight/data/PiControlClient.kt`: HTTP client for `/api/config`, `/api/config/reset`, `/api/status`, `/api/source`, `/api/aircraft`, `/api/geocode`, and `/api/airport`.
- `app/src/main/java/com/example/skylight/data/RadioDebugClient.kt`: HTTP client and JSON parser for direct `dump1090` feeds and public ADS-B web APIs.
- `app/src/main/java/com/example/skylight/data/SatelliteTrackerClient.kt`: orbital element fetcher (CelesTrak GP JSON with WhereTheISS fallback) and J2 Keplerian propagation for the ISS and bright visible satellites.
- `app/src/main/java/com/example/skylight/util/RadarProjection.kt`: haversine distance/bearing math, rotated and mirrored canvas projection, altitude colors, and unit conversions.
- `app/src/main/java/com/example/skylight/util/SkyAstronomyEngine.kt`: spherical astronomy calculations for bright stars, constellations, naked-eye planets, sun, and moon.
- `app/src/main/java/com/example/skylight/util/CompassAlignHelper.kt`: phone magnetometer helper for aligning projector field rotation.
- `app/src/main/java/com/example/skylight/util/PiDiscoveryHelper.kt`: local Wi-Fi subnet scanner for finding `skylight-server` on your network.
- `app/src/main/java/com/example/skylight/ui/SkylightViewModel.kt`: state management, sparse debounced config patching, server capability detection, periodic status/radar/satellite polling, and debug feed state.
- `app/src/main/java/com/example/skylight/ui/theme/Theme.kt`: Material 3 dark cockpit colors and typography.
- `app/src/main/java/com/example/skylight/ui/components/UrlPickerField.kt`: grouped URL dropdown picker with descriptions and quick-select preset chips.
- `app/src/main/java/com/example/skylight/ui/components/PaletteEditor.kt`: theme color swatch editor for display palettes.
- `app/src/main/java/com/example/skylight/ui/screens/ControlPanelScreen.kt`: Jetpack Compose control interface with quick-jump bar, LAN scan, and GPS location button.
- `app/src/main/java/com/example/skylight/ui/screens/LiveRadarScreen.kt`: interactive radar and sky dome preview with two-pass label layout, display settings, range controls, and aircraft details.
- `app/src/main/java/com/example/skylight/ui/screens/RadioDebugScreen.kt`: aircraft search and diagnostics for Local Radio and Online Feed.

## Issues and attribution

- Please open bug reports, questions, or feature requests for this Android app in this repo's [Issues tab](https://github.com/ljohn2/Skylight-Ceiling-Android-App/issues), not on the upstream Skylight repo.
- Skylight itself was created by Cameron Paczek at [cpaczek/skylight](https://github.com/cpaczek/skylight).

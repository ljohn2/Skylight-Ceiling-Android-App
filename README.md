# Skylight Android remote control and ADS-B radar preview

Native Android remote control app for a [Skylight](https://github.com/cpaczek/skylight) Raspberry Pi ceiling projector (`skylight-server`), built with Kotlin and Jetpack Compose (Material 3) with no `WebView`.

> This is an independent third-party Android app maintained by `ljohn2`. It is not affiliated with, endorsed by, or maintained by Cameron Paczek (`cpaczek/skylight`) or `skylightceiling.com`. It works with both the original `cpaczek/skylight` server and my [`ljohn2/skylight`](https://github.com/ljohn2/skylight) fork, automatically showing or hiding server-specific controls based on what the connected Pi reports.

## Screenshots

| Control panel | Live preview | Local radio debug | Online feed debug |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/control-panel.png" alt="Skylight Android Control panel connected to skylight.local" width="210"> | <img src="docs/screenshots/live-preview.png" alt="Skylight Android Live Preview showing aircraft, runways, stars, and planets" width="210"> | <img src="docs/screenshots/radio-debug-local.png" alt="Skylight Android Local Radio Debug screen" width="210"> | <img src="docs/screenshots/radio-debug-online.png" alt="Skylight Android Online Feed Debug screen" width="210"> |

## Install

Download the latest signed APK from [Releases](https://github.com/ljohn2/Skylight-Ceiling-Android-App/releases/latest) (requires Android 7.0 / API 24 or newer). Connect your phone to the same Wi-Fi network as your Raspberry Pi, open the app, and tap Scan Wi-Fi or enter your Pi's address (such as `http://skylight.local:3000`).

## What the app does

The app replaces the Pi's `/control` web page with a native Android control panel, a live radar preview, and a radio/API debug screen over your local network (default `http://skylight.local:3000`).

### Control panel

- Raspberry Pi connection: live status pill showing connection state, active ADS-B source, aircraft count, and server messages. Includes saved host presets, a URL dropdown picker, Wi-Fi LAN scanning to find your Pi, one-tap sync, and a sticky section bar at the top.
- Server-aware controls: inspects `/api/config` on connect and only displays options supported by that Pi. For example, upstream's daily usage-ping toggle appears when connected to `cpaczek/skylight`, and the 13 extra text, ring, sky, and runway sizing sliders appear when connected to `ljohn2/skylight`. Settings are sent as sparse diffs so unsupported keys are not overwritten.
- Location and runways: search cities, airport codes, or `lat,lon` coordinates via `/api/geocode` (with a built-in catalog and Nominatim fallback), enter manual latitude, longitude, and radius (`mi` or `km`), pull coordinates from your phone's GPS (`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`), or center on live traffic from `/api/aircraft`. Includes saved location profiles and runway overlay import by IATA/ICAO code via `/api/airport` (with quick chips for `SFO`, `LAX`, `JFK`, `LHR`, and `HND`).
- ADS-B source: switch between local radio (`dump1090`) and public API (`/api/source`). Supports local `file://` paths (such as `file:///run/dump1090-fa/aircraft.json`), HTTP decoder presets (`dump1090`, Pi localhost, `tar1090`/`readsb`, SkyAware), and public aggregator presets (`adsb.fi`, `adsb.lol`, `airplanes.live`, `adsb.one`).
- Calibration and projection: switch between flat Map mode and look-up Sky Dome mode, adjust field rotation (0 to 360 degrees with 0/90/180/270 presets), align rotation with your phone's compass, rotate labels, mirror horizontally or vertically, and toggle the calibration HUD.
- Visuals, palette, and sizing: pick a theme (`Ambient`, `Telemetry`, `Focus`), edit custom colors, adjust brightness, aircraft glyph size (6 to 40 px), comet trail length (0 to 120 s), altitude color-coding, and (on `ljohn2/skylight`) granular label, overlay, star, planet, constellation, and runway sizes.
- Labels, units, and routes: set label density (`All`, `Nearest N`, `Nearest Only`), primary title (`Flight Callsign` or `Airline Name`), destination format (`City Name` or `IATA Code`), individual label fields (`Name`, `Type`, `Altitude`, `Speed`, `Vert. Rate`, `Departing / Arriving`, `Registration`), destination great-circle arcs, destination local time and distance, and independent units for speed (`kt`, `mph`, `km/h`), altitude (`ft`, `m`), and distance (`mi`, `km`).
- Filtering and motion: minimum and maximum altitude sliders, hide aircraft on ground, 60 fps interpolation, smoothing, max extrapolation, stale target timeout, and frame rate cap (`Uncapped`, `30 FPS`, `60 FPS`).
- Overlays and sky layer: range rings, compass ticks, emergency squawk alerts (`7500`, `7600`, `7700`), Planetarium mode (sky only), bright stars (with magnitude and label sliders plus individual toggles for Orion, Big Dipper, Cassiopeia, Summer Triangle, and Winter Triangle), sun, moon phase, naked-eye planets, satellites and ISS, upcoming sky events, and a +/-12 hour sky clock scrubber.
- System: reset the Pi back to default config via `/api/config/reset` (plus the upstream anonymous daily ping toggle when connected to a server that has it).

### Live preview tab

- Interactive radar and sky dome synced with your Control Panel filters, units, rotation, mirroring, range rings, compass ticks, and runway overlays. Out-of-range aircraft are filtered out cleanly in Map mode instead of piling up on the outer rim.
- Two-pass drawing renders all aircraft glyphs first and labels second (selected and nearest aircraft first), flipping labels inward near the edge, clamping them inside the circular mask, and avoiding label overlap.
- Quick tray right on the preview screen for adjusting aircraft glyph size (plus aircraft label and detail sizes when connected to `ljohn2/skylight`) and toggling sky layers.
- Built-in sky layer calculated for your observer coordinates and sky clock offset: J2000 bright stars, constellation lines, sun, moon phase, Mercury, Venus, Mars, Jupiter, ringed Saturn, and live satellites (ISS and bright visual passes via CelesTrak GP JSON with WhereTheISS fallback). Large ceiling-projector size multipliers are scaled down on the phone canvas so stars and planets stay proportional.
- Bottom thumb-zone controls for pause/resume, range readout, zoom in/out, and recentering, plus tap-to-inspect cards for aircraft, planets, and satellites.

### Radio and API debug tab

- Separate Local Radio (`dump1090`/`readsb`) and Public API modes with a collapsible endpoint bar and preset descriptions.
- Local Radio mode queries `aircraft.json` directly with no web fallback, reporting message count, total aircraft, aircraft with GPS positions, average RSSI, searchable aircraft cards, and raw JSON copy/view.
- Public API mode syncs its endpoint automatically with your active aggregator preset, observer coordinates, and radius from the Control tab.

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
- `app/src/main/java/com/example/skylight/ui/screens/LiveRadarScreen.kt`: interactive radar and sky dome preview with two-pass label layout, quick sizing tray, thumb dock, and tap-to-inspect cards.
- `app/src/main/java/com/example/skylight/ui/screens/RadioDebugScreen.kt`: dual-mode Local Radio and Public API diagnostic screen.

## Issues and attribution

- Please open bug reports, questions, or feature requests for this Android app in this repo's [Issues tab](https://github.com/ljohn2/Skylight-Ceiling-Android-App/issues), not on the upstream Skylight repo.
- Skylight itself was created by Cameron Paczek at [cpaczek/skylight](https://github.com/cpaczek/skylight).

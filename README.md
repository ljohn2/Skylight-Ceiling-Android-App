# Skylight — Raspberry Pi Remote Control Panel (Android)

Native Android remote control application for a [**Skylight** Raspberry Pi](https://github.com/cpaczek/skylight) projector hub (`skylight-server`), built with **Kotlin** and **Jetpack Compose** (Material 3) with zero `WebView` components.

## Overview

This app replaces the `/control` web interface on the Raspberry Pi with a dedicated native Android control panel, live radar preview, and telemetry diagnostics suite that connects over your local network (default `http://skylight.local:3000`):

- **Raspberry Pi Connection**:
  - Live status pill (connected state, active ADS-B source, live aircraft count, server status messages), configurable host URL with dropdown URL picker and saved host presets, one-tap sync, and a sticky horizontal section quick-jump bar.
- **Location & Runways**:
  - Search and geocode cities, airport codes, or `lat,lon` coordinates (`/api/geocode`, built-in catalog, and Nominatim fallback).
  - Manual latitude, longitude, and radius (`mi` / `km`) inputs.
  - One-tap **Precise Location** button using Android GPS/Network location (`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`) to populate coordinates directly from your device.
  - Center coordinates on the live traffic centroid from `/api/aircraft`.
  - Saved location profiles (save, switch, and delete).
  - Airport runway overlay toggle and import by IATA/ICAO code (`/api/airport` with quick chips for `SFO`, `LAX`, `JFK`, `LHR`, `HND`).
- **ADS-B Source**:
  - Switch between **Local Radio (`dump1090`)** and **Public API** (`/api/source`).
  - Editable URL fields with dropdown pickers and preset chips from `cpaczek/skylight` for local decoders (`dump1090`, `Pi localhost`, `tar1090 / readsb`, `SkyAware`) and public aggregators (`adsb.fi`, `adsb.lol`, `airplanes.live`, `adsb.one`).
- **Calibration & Projection**:
  - Projection mode (`Map (Flat Ground)` vs. `Sky (Look-Up Dome)`).
  - Field rotation (`0°` to `360°`) with quick `0° / 90° / 180° / 270°` presets, label rotation (`0°` to `360°`), horizontal/vertical mirror toggles, and on-screen calibration HUD toggle.
- **Visuals & Theme**:
  - Display themes (`Ambient`, `Telemetry`, `Focus`), projector brightness slider, aircraft glyph size (`12–40 px`), comet trail duration (`0–120 s`), and altitude color-coding toggle.
- **Labels, Units & Routes**:
  - Label density (`All`, `Nearest N`, `Nearest Only`), primary identifier (`Flight Callsign` vs. `Airline Name`), destination format (`City Name` vs. `IATA Code`), and individual visible label field toggles (`Name`, `Type`, `Altitude`, `Speed`, `Vert. Rate`, `Departing / Arriving`, `Registration`).
  - Destination great-circle arc and destination local time & distance toggles.
  - Independent display units for speed (`kt`, `mph`, `km/h`), altitude (`ft`, `m`), and distance (`mi`, `km`).
- **Filtering & Motion**:
  - Minimum/maximum altitude (`ft`) sliders, hide aircraft on ground toggle, smooth 60fps interpolation toggle, position smoothing slider, stale target timeout slider, and projector frame rate cap (`Uncapped`, `30 FPS`, `60 FPS`).
- **Overlays & Live Sky Layer**:
  - Range rings, compass ticks, emergency squawk highlighting (`7500/7600/7700`), and Planetarium Mode (sky only).
  - Bright stars (with magnitude & label magnitude sliders and individual constellation line toggles for Orion, Big Dipper, Cassiopeia, Summer Triangle, and Winter Triangle), Sun, Moon & lunar phase, naked-eye planets, satellites & ISS (with non-ISS labels toggle), upcoming sky events nudge, and a ±12h sky clock offset scrubber.
- **System Controls**:
  - Anonymous daily usage ping toggle and reset to Raspberry Pi defaults (`/api/config/reset`).
- **Live Preview Tab**:
  - Real-time interactive radar and ceiling sky dome synced with Control Panel filters, altitude/speed/distance units, field rotation, horizontal/vertical mirroring, range rings, compass ticks, and runway overlays.
  - High-contrast outlined airplane glyphs and pill-backed callsign + altitude labels scaled live from **Glyph Size (`12–40 px`)**, with an on-screen **Glyphs & Sky** quick tray for instant size adjustments (`S / M / L` + slider) and layer toggles.
  - Real astronomical **Sky Layer** computed for your observer coordinates and sky clock offset: J2000 bright stars, constellation lines, Sun, Moon & illumination phase, naked-eye planets (Mercury, Venus, Mars, Jupiter, ringed Saturn), and live orbital satellites (ISS and bright visual satellites via CelesTrak GP JSON / WhereTheISS).
  - Dedicated bottom thumb-zone dock below the radar canvas for pause/resume, range readout, zoom in/out, and center-home actions without obstructing traffic, plus tap-to-inspect cards for aircraft, planets, and satellites.
- **Radio & Web Feed Debug Tab**:
  - Separate diagnostic modes for **Local Radio (`dump1090 / readsb`)** and **Public API** with a collapsible endpoint panel, context-aware `dump1090` defaults, and descriptive URL pickers explaining each decoder's use case.
  - Local Radio mode strictly queries direct `aircraft.json` receiver dumps with no web fallback, showing message counts, airframe counts, GPS counts, average RSSI, searchable telemetry cards, and raw JSON copy/inspect.
  - Public API mode automatically syncs its URL with the active aggregator preset, observer coordinates, and zoom range configured on the Control tab.

## Project Structure

- `app/src/main/java/com/example/skylight/MainActivity.kt` — App entry point hosting bottom navigation across `ControlPanelScreen`, `LiveRadarScreen`, and `RadioDebugScreen`, plus runtime LAN permission handling.
- `app/src/main/java/com/example/skylight/model/SkylightModels.kt` — Complete `SkylightConfig` data model, context-aware URL preset catalogs with use-case descriptions, airport/constellation catalogs, and wire-format enums matching `skylight-server`.
- `app/src/main/java/com/example/skylight/model/RadioDebugModels.kt` — `RadioAircraft` and `RadioDebugSnapshot` telemetry models.
- `app/src/main/java/com/example/skylight/data/PiControlClient.kt` — HTTP client for `/api/config`, `/api/config/reset`, `/api/status`, `/api/source`, `/api/aircraft`, `/api/geocode`, and `/api/airport`.
- `app/src/main/java/com/example/skylight/data/RadioDebugClient.kt` — Dedicated HTTP client and defensive JSON parser for direct `dump1090` radio dumps and public ADS-B web feeds.
- `app/src/main/java/com/example/skylight/data/SatelliteTrackerClient.kt` — Live orbital element fetcher (CelesTrak GP JSON + WhereTheISS fallback) with J2 Keplerian topocentric propagation for ISS and bright visible satellites.
- `app/src/main/java/com/example/skylight/util/RadarProjection.kt` — Haversine distance/bearing math, rotated/mirrored canvas projection, altitude color mapping, and unit conversions.
- `app/src/main/java/com/example/skylight/util/SkyAstronomyEngine.kt` — Spherical astronomy engine computing real-time overhead positions for bright stars, constellations, naked-eye planets, Sun, and Moon.
- `app/src/main/java/com/example/skylight/ui/SkylightViewModel.kt` — State management, debounced config patching, periodic Pi status/radar/satellite updates, and debug feed state.
- `app/src/main/java/com/example/skylight/ui/theme/Theme.kt` — Material 3 dark cockpit color palette and typography.
- `app/src/main/java/com/example/skylight/ui/components/UrlPickerField.kt` — Shared Material 3 grouped URL dropdown picker with inline descriptions, active helper captions, and quick-select preset chips.
- `app/src/main/java/com/example/skylight/ui/screens/ControlPanelScreen.kt` — Native Jetpack Compose Material 3 control interface with section subtitles, plain-English control descriptions, quick-jump bar, and GPS location helper.
- `app/src/main/java/com/example/skylight/ui/screens/LiveRadarScreen.kt` — Real-time interactive radar and sky dome preview with adjustable glyphs, stars/planets/satellites, bottom thumb-zone dock, and tap-to-inspect telemetry.
- `app/src/main/java/com/example/skylight/ui/screens/RadioDebugScreen.kt` — Dual-mode Local Radio and Public API diagnostic screen with collapsible URL presets.

## Contact

- Suggestions and comments go in issues

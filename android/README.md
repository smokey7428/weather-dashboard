# Android app

A native Kotlin + Jetpack Compose app. There is no WebView: the whole UI —
current conditions, the hourly and daily views, the charts, the radar map and
the date picker — is drawn with Compose, and every request goes through one
allow-listed HTTP layer. The website at the repository root is still the
reference for the design and the data sources; the APK does not contain it.

There is no analytics, no advertising, no crash reporting and no third-party
SDK.

## What it does

- **Favourite places** — a star on the location card saves the current place; a
  row of chips under it reloads or removes a saved place. Stored on the device
  only (SharedPreferences, JSON, at most 12), never sent or synced.
- **Current conditions and "now at a glance"** — temperature, feels-like,
  humidity, wind (with compass direction), gusts, precipitation, cloud cover,
  pressure, UV, dew point, visibility, snow depth, day/night.
- **Next 48 hours** — a temperature / feels-like chart with the precipitation
  probability as bars. Tap or drag the chart for the values at that hour.
- **8-day forecast** — day cards, plus a sortable daily detail table.
- **Rain radar and forecast precipitation map** — a hand-rolled slippy map
  (Esri dark basemap + labels, RainViewer observed frames and an Open-Meteo
  forecast grid). Pinch/pan, zoom buttons, recenter, playback, a fullscreen
  mode, and legends.
- **Precipitation outlook**, **climate vs the 1991–2020 normal** (with the
  annual trend since 1940) and **historical weather** for any date or range
  since 1940.
- **Air quality, sun/daylight, every hourly metric (next 72 h, sortable) and
  every current metric.**
- **Offline** — the last successful responses are kept and shown with an
  "offline — showing last saved data" badge when the network fails.

## Privacy, enforced in the app

These are invariants, not features (see the root `AGENTS.md`):

- **One network path.** `data/Http.kt` refuses non-HTTPS, refuses a host that
  is not in `data/Hosts.kt`, and refuses redirects outright. Radar and basemap
  tiles go through it too.
- **Coordinates are rounded to 2 decimals (~1.1 km)** before any request by
  `Geo.coord()` / `Geo.fixed2()`, which format with `Locale.US` so a European
  device cannot send `52,37`.
- **No reverse geocoding.** Place names come from the bundled GeoNames list
  (34 135 places) in `assets/`.
- **No Referer, no cookies, no query beyond what the builder wrote.**
- **Exactly three permissions**, declared in the manifest: `INTERNET`,
  `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`. A fourth, app-scoped
  permission is injected by `androidx.core` to protect its own broadcast
  receivers; it grants nothing to any other app. CI fails on any other
  permission.
- **No `ACCESS_NETWORK_STATE`.** The offline badge is triggered by a failed
  request with a cached response, not by querying connectivity.
- The "vibe coded" notice is not on the main screen (this is an installed app,
  matching the website's installed-app behaviour) but lives in the **About**
  dialog, behind the ⓘ button.

## Architecture

```
app/src/main/java/com/smokey7428/weatherdashboard/
  MainActivity.kt            Compose host, edge-to-edge, ViewModel factory
  data/
    Geo.kt                   rounding, formatting, WMO codes, labels
    Models.kt                Series / Snapshot / Forecast / AirQuality / Grid
    OpenMeteo.kt             every URL and every JSON parser (pure)
    Hosts.kt                 the complete allow-list
    Http.kt                  the only network path
    Store.kt                 saved place/units + response cache
    Cities.kt                offline nearest-place lookup
    Locator.kt               one location fix, then stop
    ClimateCalc.kt           today vs the 1991–2020 normal
    WeatherRepository.kt     network + offline fallback
  vm/WeatherViewModel.kt     StateFlow UI state and actions
  ui/
    Theme.kt, Components.kt  palette and shared widgets
    WeatherScreen.kt         the scrollable dashboard
    sections/                header, weather, map, climate, history, air/sun,
                             tables, privacy/footer
    charts/Charts.kt         Canvas lines/bars with a tap tooltip
    map/                     Web Mercator, tile store, Compose map
app/src/main/assets/         cities.txt, countries.tsv, regions.tsv (committed)
app/src/test/                36 JVM tests
```

The web app is **not** copied into the APK. The old `syncWebAssets` Gradle task
and the `assets/www` directory are gone.

### Data flow

`WeatherScreen` collects `WeatherViewModel.state` (a `StateFlow`). A place load
fetches the forecast and air quality concurrently, caches both, then starts the
climate (ERA5, two requests) and radar loads. Failures fall back to the cached
body; a failed forecast with no cache shows the error in the current-conditions
card and in "now at a glance".

## Toolchain

Everything installs under `~/Library/Android` with no `sudo`:

```bash
./tools/bootstrap-toolchain.sh    # Temurin JDK 17 + Android SDK (platform 36)
```

That provides `JAVA_HOME=~/Library/Android/jdk17/Contents/Home` and
`ANDROID_HOME=~/Library/Android/sdk`. The build script sets both, falling back
to whatever is already exported.

**Versions are pinned deliberately.** AGP 8.13.2 / Gradle 8.13 / Kotlin 2.3.21 /
`compileSdk` & `targetSdk` 36:

| Dependency | Version | Why not newer |
| --- | --- | --- |
| Compose BOM | 2026.06.01 (Compose 1.11.4, Material3 1.4.0) | 1.12+ requires compileSdk 37 and AGP 9.1 |
| `lifecycle-*` | 2.10.0 | 2.11+ requires compileSdk 37 and AGP 9.1 |
| `androidx.core:core-ktx` | 1.18.0 | 1.19 requires compileSdk 37 and AGP 9.1 |

AGP 9 (built-in Kotlin, new DSL) is a separate migration, not a drop-in upgrade.
CI and `bootstrap-toolchain.sh` install platform 36 + build-tools 36.

## Generated city data

The website's `vendor/cities/cities.js` is the source of truth. The APK ships a
plain-text export so it does not have to run JavaScript:

```bash
node tools/export-android-assets.js
```

That writes `assets/cities.txt`, `countries.tsv`, `regions.tsv`, the shared
city-lookup fixtures and copies of the recorded API responses into the test
resources. **All of it is committed** so CI needs no GeoNames download.
`tests/consistency.test.js` fails if the export drifts from the web app.

## Signing key

Android identifies an app by its signing key, so this is the app's identity.

```bash
./tools/make-keystore.sh
```

That creates `keystore/weatherdashboard.jks` and `keystore.properties` (both
git-ignored) and prints the certificate's SHA-256 fingerprint.

**Back both files up somewhere durable and private.** If you lose them you
cannot ship an update that installs over an existing copy — everyone would have
to uninstall and reinstall, losing their saved location. Re-running with
`--force` deliberately changes the app's identity.

## Testing

```bash
export JAVA_HOME="$HOME/Library/Android/jdk17/Contents/Home"
./gradlew :app:testDebugUnitTest
```

41 JVM tests, replayed against `app/src/test/resources/fixtures/` — no network:

- coordinate rounding, locale independence and number formatting;
- every request URL, ≤ 2 decimals, allowed hosts, the 400 grid points in order;
- parsing of the recorded forecast, air quality, both archives, radar and grid;
- the same 73 + 18 city fixtures as the website, plus the metro-radius case;
- climate comparison, trend, warmest/coldest;
- Web Mercator round-trip and clamping;
- the allow-list itself, and that other hosts and plain HTTP are refused;
- the favourites codec: round-trip, corrupt storage, the 12-place cap and the
  50 m duplicate check.

The instrumentation-free tests run in CI on every push.

## Building

```bash
./tools/build-apk.sh            # signed release APK
./tools/build-apk.sh debug      # debug APK (installs alongside, suffix .debug)
./tools/build-apk.sh clean
```

Output: `app/build/outputs/apk/release/app-release.apk`.
A debug build also succeeds without the keystore.

## Installing on a phone

Copy the APK to the phone and open it, or over USB with `adb`:

```bash
~/Library/Android/sdk/platform-tools/adb install -r app/build/outputs/apk/release/app-release.apk
```

Android will ask the user to allow installing from that source the first time.
Because the APK is not distributed through Google Play, no account or review is
involved. Location permission is only requested when 📍 is tapped; denying it
leaves the app fully usable by search.

## Verifying a build

```bash
BT=$(ls -d ~/Library/Android/sdk/build-tools/* | sort -V | tail -1)
APK=app/build/outputs/apk/release/app-release.apk

"$BT/aapt2" dump badging "$APK" | grep -E "package:|uses-permission:"
"$BT/apksigner" verify --print-certs "$APK"
```

The permission list should be:

```
android.permission.ACCESS_COARSE_LOCATION
android.permission.ACCESS_FINE_LOCATION
android.permission.INTERNET
com.smokey7428.weatherdashboard.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION
```

The three `android.permission.*` entries are declared in the manifest. The
fourth is injected by `androidx.core`: signature-level, scoped to this app's own
`applicationId`, granting nothing to any other app. CI fails if any *additional*
permission appears.

## Shipping an unsigned or sideloaded APK safely

1. **Publish the certificate fingerprint** printed by `make-keystore.sh`. Anyone
   can compare it:
   ```bash
   apksigner verify --print-certs weather-dashboard.apk
   ```
2. **Say that installation is a one-time "allow from this source" prompt.** It
   is what sideloading always looks like, not a sign of a malicious app.

## Continuous integration

`.github/workflows/build.yml` runs the web tests, the Android unit tests, then
builds the APK and attaches it to a GitHub Release when a `v*` tag is pushed. It
needs four secrets, taken from `keystore.properties` plus the key itself:

| Secret | Value |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | `base64 -i android/keystore/weatherdashboard.jks` |
| `ANDROID_KEYSTORE_PASSWORD` | `storePassword` |
| `ANDROID_KEY_ALIAS` | `keyAlias` |
| `ANDROID_KEY_PASSWORD` | `keyPassword` |

To cut a release:

```bash
git tag v2.1.0 && git push --tags
```

## Notes and gotchas

- **Minification is off on purpose.** R8 cannot be runtime-verified in this
  environment, and the dex is a small part of the APK (the bundled GeoNames list
  dominates it).
- **`--` is not allowed inside XML comments.** A comment referring to a CSS
  variable will fail `mergeReleaseResources`.
- **`android-actions/setup-android@v3` is broken on current runner images** —
  the workflow selects the preinstalled SDK and calls `sdkmanager` directly.
- **The Android unit tests need `org.json` from Maven.** `android.jar` only has
  stubs on the JVM; the reference implementation is a `testImplementation`.
- **`adb` is not on PATH here.** Use `~/Library/Android/sdk/platform-tools/adb`
  and pass `-s emulator-5554`; other AVDs have run alongside.
- **The emulator's DNS can break** after a system restart. If only IP pings
  work, restart the AVD with `-dns-server 8.8.8.8`.
- **The map consumes vertical drags**, like Leaflet on the website. Scroll the
  page outside the map, or use the ⛶ fullscreen view.
- `tools/bootstrap-toolchain.sh` and `tools/build-apk.sh` are safe to re-run.

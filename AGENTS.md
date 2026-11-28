# Weather Dashboard — project memory

## What this is
A weather dashboard for a location (geolocation + city search). It ships in two
forms:

- **Website / installable PWA** — https://smokey7428.github.io/weather-dashboard/
- **Native Android app** — Kotlin + Jetpack Compose, no WebView, built as a
  signed, sideloadable APK. It is a real app: its own UI, its own HTTP layer,
  its own map and charts, its own offline cache. It shares the *design* and the
  *data sources* with the site, not the code.

Shows current conditions, hourly/daily forecasts, air quality, observed rain
radar, a forecast-precipitation map, climate comparison vs the 1991–2020 normal,
a historical-weather date picker, and a set of saved favourite places.

Repo: **https://github.com/smokey7428/weather-dashboard** (public, branch
`master`). Host: GitHub Pages, `build_type: legacy`, source `master:/`.
Owner GitHub account: `smokey7428` (see the `github-account` skill).

## Privacy posture (this is a design constraint, not a feature)
The user asked for a version that is "secure and private", so these are
invariants — do not regress them:

- **No analytics, no advertising, no cookies, no tracking, no third-party
  scripts or SDKs.** Never add one. The native app has no crash reporting.
- **Coordinates are rounded to 2 decimals (~1.1 km)** before any outbound
  request.
  - Web: `r2()`, `apiLat()`, `apiLon()` in `index.html`.
  - Android: `Geo.r2()` / `Geo.coord()` in
    `android/.../data/Geo.kt`. Every URL builder in `data/OpenMeteo.kt` goes
    through it, and the grid POST uses `Geo.fixed2()`.
  - `Geo.coord()` must format with `Locale.US`: a Dutch or German device would
    otherwise produce `52,37` in a URL. There is a unit test for this.
- **Place names are resolved on-device** from a bundled GeoNames list. There is
  **no reverse-geocoding service** — BigDataCloud was removed deliberately.
  The APK carries `assets/cities.txt`, `countries.tsv`, `regions.tsv`
  (generated, committed; see `tools/export-android-assets.js`).
- **The Android app enforces the host allow-list itself.** Every request goes
  through `data/Http.kt`, which refuses non-HTTPS, refuses a host that is not in
  `data/Hosts.kt`, and refuses redirects (a redirect is how an allowed host
  could hand the request to one that is not). There is no WebView and no
  JavaScript bridge left to bypass it.
- **Adding a new upstream host** means editing all three of: the CSP in
  `index.html`, `ALLOWED_HOSTS` in `data/Hosts.kt`, and
  `isDataRequest`/`isTileRequest` in `sw.js`. `tests/consistency.test.js` fails
  if they drift.
- **Leaflet and Chart.js are self-hosted** for the *website* in `vendor/`.
  Never reintroduce a CDN. The native app draws its own map and charts and ships
  no third-party UI library.
- Android permissions are exactly three: `INTERNET`, `ACCESS_COARSE_LOCATION`,
  `ACCESS_FINE_LOCATION`. CI fails the build if that set changes, and
  `tests/consistency.test.js` checks the manifest locally.
- **Favourite places are local only.** Web: `wx.favorites` in `localStorage`
  (`loadFavorites`/`saveFavorites` in `index.html`). Android:
  `Store.favoritesJson()` + `data/Favorites.kt` (JSON in SharedPreferences).
  There is no account, no sync and no request; the coordinates still go through
  `r2()`/`Geo.coord()` when the place is loaded. Cap is 12 places
  (`FAV_MAX` / `Favorites.MAX`) — keep the two in step.
- No `Referer` is sent: the website sets `no-referrer`; the native `Http` never
  sets one. No cookies are sent either.
- No cleartext HTTP; `network_security_config.xml` refuses it.

`privacy.html` is the user-facing statement; keep it in step with the code.

**The "vibe coded — at your own risk" notice is deliberate and required.** It
appears in a browser: at the top of `index.html`, in its footer, at the top of
`privacy.html`, and at the top of `README.md`. It is **hidden once the app is
installed** — a browser-installed PWA gets an `installed-app` class on `<html>`.
The native Android app is an installed app, so the notice is **not on its main
screen**; it lives in the About dialog (the ⓘ button), one tap away. That is a
deliberate trade the owner accepted: a distributed APK carries no warning on
launch. Do not soften it, do not delete it, and do not widen the hiding.

## Files
### Website
- `index.html` — the entire web app (HTML + CSS + JS inline, ~1500 lines).
- `privacy.html` — standalone privacy statement.
- `sw.js` — service worker. Bump `VERSION` whenever you change cached assets.
- `manifest.json`, `icon-192.png`, `icon-512.png` — PWA manifest and icons.
- `vendor/leaflet/`, `vendor/chartjs/` — self-hosted browser libraries.
- `vendor/cities/cities.js` — **generated** offline city lookup (~1.2 MB).
- `tools/build-cities.js` — regenerates the city list from the GeoNames dump.

### Android (native)
```
android/app/src/main/java/com/smokey7428/weatherdashboard/
  MainActivity.kt              Compose host, edge-to-edge, ViewModel factory
  data/Geo.kt                  r2/coord/fmt/dur/compass/WMO codes/labels
  data/Models.kt               Series, Snapshot, Forecast, AirQuality, Grid…
  data/OpenMeteo.kt            every URL and every parser (pure, testable)
  data/Hosts.kt                ALLOWED_HOSTS
  data/Http.kt                 the only network path; allow-list + no redirects
  data/Store.kt                saved place/units + response cache
  data/Cities.kt               offline nearest-place lookup (34 135 places)
  data/Favorites.kt            saved places: JSON codec, dedupe, cap
  data/Locator.kt              one location fix, then stop
  data/ClimateCalc.kt          today vs the 1991–2020 normal
  data/WeatherRepository.kt    network + offline fallback
  vm/WeatherViewModel.kt       StateFlow UI state and actions
  ui/…                         theme, shared components, sections, charts, map
android/app/src/main/assets/   cities.txt, countries.tsv, regions.tsv (committed)
android/app/src/test/…         41 JVM tests (see Testing)
tools/export-android-assets.js regenerates the assets and test fixtures
```

### Shared
- `tests/cases.js` — city-lookup fixtures (website test, tuner and Android test).
- `tests/cities.test.js` — city lookup: 73 major cities + 18 small towns.
- `tests/consistency.test.js` — CSP vs `Hosts.kt` vs `sw.js`, Android manifest,
  generated assets and fixtures, “no WebView came back”.
- `tests/page.test.js` — headless Chromium privacy/CSP/layout checks.
- `tests/tune.js` — audits fixtures and sweeps the lookup's scoring constants.
- `tests/fixtures/` — recorded API responses (replayed by CI; copied into the
  Android test resources).
- `.github/workflows/build.yml` — web tests + Android unit tests + APK build.
- `serve.sh` — local dev helper (http.server + cloudflared tunnel).
- `.nojekyll` — stops GitHub Pages running Jekyll.

## Data sources (all free, keyless, CORS-enabled)
- **Open-Meteo forecast** `api.open-meteo.com/v1/forecast` — current, hourly (61
  vars), daily; also the multi-point POST used for the forecast grid.
- **Open-Meteo air quality** `air-quality-api.open-meteo.com`.
- **Open-Meteo geocoding** `geocoding-api.open-meteo.com` — only when the user
  searches by name.
- **Open-Meteo ERA5 archive** `archive-api.open-meteo.com/v1/archive` —
  historical daily data back to **1940**; climate normals + date picker.
- **RainViewer** `api.rainviewer.com` + `tilecache.rainviewer.com` — observed
  radar, **past ~2 h only** (free tier dropped nowcast and caps zoom at 7).
- **Esri World Dark Gray Canvas** `server.arcgisonline.com` — basemap + labels.
- **GeoNames** `cities15000` — place names, **bundled offline** (CC BY 4.0).

## Android architecture notes
- **No WebView.** The old shell is gone. `index.html` is not shipped in the APK.
  `tests/consistency.test.js` fails if `android.webkit`, `WebViewAssetLoader` or
  a JavaScript bridge reappears.
- **Compose versions are pinned for this toolchain.** AGP 8.13.2 / Gradle 8.13 /
  Kotlin 2.3.21 / compileSdk 36. Compose BOM **2026.06.01** (Compose 1.11.4,
  Material3 1.4.0) and lifecycle **2.10.0**. Compose 1.12+ and lifecycle 2.11+
  declare `minCompileSdk=37` and `minAndroidGradlePluginVersion=9.1.0` and will
  fail the build. AGP 9 is a separate migration, not a drop-in upgrade.
  `androidx.core:core-ktx` stays at **1.18.0** for the same reason.
- **One request path.** `Http` checks the scheme, the host and the redirect
  policy before opening a connection. All URLs are built in `OpenMeteo.kt`;
  unit tests parse them and assert no coordinate has more than 2 decimals.
- **Parsing is generic on purpose.** Open-Meteo returns one array per variable
  and the app shows everything it received, so `Series`/`Snapshot` keep JSON
  key order, numeric arrays and text arrays (`sunrise`, `sunset`) separately.
- **Time is the location's wall clock.** Open-Meteo returns local ISO strings
  for the requested location (`timezone=auto`) without an offset. The app
  formats those strings as-is via `Display`/`Geo.timeL`, and uses
  `utc_offset_seconds` only to determine "now" at the location
  (`OpenMeteo.localNowIso`) and for the status line. Do not convert them into
  the phone's timezone.
- **The map is hand-rolled** (`ui/map/`): Web Mercator, 256 px raster tiles,
  pinch/pan with a centroid anchor, a memory + disk tile cache, and a
  georeferenced bitmap for the forecast grid. Esri base + reference labels,
  RainViewer radar capped at native zoom 7, grid patch at 62 % opacity.
  The map consumes vertical drags, so page scrolling has to start outside it —
  the same as Leaflet on the website.
- **Charts are hand-rolled** (`ui/charts/Charts.kt`): Canvas lines/bars with a
  tap/drag tooltip, legend outside the canvas. No Chart.js.
- **Offline:** the last forecast, air quality, climate pair, history range and
  radar frame list are cached as raw JSON in `filesDir/response-cache`. On a
  failed request the cached body is parsed and the UI shows the "offline —
  showing last saved data" badge. There is no `ACCESS_NETWORK_STATE`
  permission, so connectivity is inferred from request failures, not queried.
- **First launch does not ask for location.** It shows Amsterdam and waits for
  the 📍 button, which requests permission at that moment. Denying it leaves the
  app fully usable by search.
- **Favourites** are a `LazyRow` of chips under the place card, plus a star in
  the place card. They are persisted as JSON in SharedPreferences, capped at 12,
  and deduped by ~50 m. The web equivalent is `#favorites` under `#locHost`.
- **The vibe-coded notice lives in the About dialog** (ⓘ). See Privacy posture.

### Native map / grid details
- Projection and tile maths are in `ui/map/WebMercator.kt` and tested.
- Tiles are requested through `Http.getBytes`, so the allow-list applies to
  radar and basemap tiles too.
- `TileStore` caches ~96 tiles in memory and up to 1 200 on disk (7 days) because
  radar frame URLs change every ten minutes.
- The forecast grid is the same 20×20, step 0.08°, 24-hour POST as the web app.
  Points run north→south then west→east; the body uses `%2C` and `fixed2`.
  The overlay is anchored on the *rounded* coordinates the grid was requested
  for, so it lines up with the cells (the website anchors on the unrounded
  location, a ~500 m mismatch).

## Testing
### Website
```bash
npm install
npm test                  # consistency + cities + headless page tests
npm run test:consistency  # fast, no browser
npm run test:cities       # fast, no browser
npm run test:page         # headless Chromium
node tests/page.test.js --record   # re-record API fixtures (then export assets)
```
The suites currently pass 15/15 consistency checks, 73/73 + 18/18 city cases and
28/28 page checks. `tests/page.test.js` resolves a browser automatically: a
cached Chromium under `~/Library/Caches/ms-playwright` (macOS), else whatever
Playwright installed. Override with `WX_BROWSER`. It asserts no CDN/third-party
requests, no reverse-geocoding request, every outbound coordinate ≤ 2 decimals
(query strings and POST bodies), the offline city list loaded, no CSP
violations, no uncaught errors, the privacy panel rendered, no overflow in both
map modes, and the service worker registering. It also exercises favourites:
the star adds and removes the current place, the chips survive a reload, and a
chip loads its place.

### Android
```bash
cd android
export JAVA_HOME="$HOME/Library/Android/jdk17/Contents/Home"
./gradlew :app:testDebugUnitTest     # 41 tests, must stay green
./gradlew :app:assembleDebug         # debug APK
./tools/build-apk.sh                 # signed release APK
```
The JVM tests replay the checked-in fixtures (no network) and cover:
- `GeoTest` — coordinate rounding, locale independence, `fmt`/`dur`/`compass`,
  WMO codes, labels.
- `OpenMeteoTest` — every URL, ≤ 2-decimal coordinates, allowed hosts, the 400
  grid points in the right order, the location clock, and parsing of all six
  recorded responses.
- `CitiesTest` — the same 73 + 18 fixtures as the website test (accent- and
  case-insensitive, like the JS test), the 34 135-place count, Toronto's metro
  radius, region/country.
- `ClimateCalcTest` — today vs normal, warmest/coldest on this date, trend.
- `FavoritesTest` — the saved-places codec: round-trip, corrupt data, the
  12-place cap, 50 m dedupe.
- `WebMercatorTest` — projection round-trip, clamping, zoom doubling.
- `HttpTest` — the allow-list is exactly the documented set, other hosts and
  plain HTTP are refused before any connection.

### Generated Android assets
`vendor/cities/cities.js` is the source of truth. After rebuilding it (or after
re-recording fixtures):
```bash
node tools/export-android-assets.js
```
That writes `assets/cities.txt`, `countries.tsv`, `regions.tsv`, the city-case
JSON and the fixture copies. `tests/consistency.test.js` fails if any of them
drift from the web app's copies.

## City lookup: how to change it
`vendor/cities/cities.js` is generated. Scoring constants live in
`tools/build-cities.js` and were chosen by measurement:

```bash
node tests/tune.js        # audits fixtures, sweeps W / P / metro-radius
node tests/cities.test.js # must stay 73/73 and 18/18
```
Current model: `score = max(0, km - metroRadius(pop)) - 2*log10(pop) + (hood ? 6 : 0)`,
with a metro radius only for places above 500k. It scores 73/73 cities and 18/18
towns and holds across the whole `W = 1.5–3` plateau, so it is not tuned to a
knife edge. `Cities.kt` implements exactly the same scoring; the Kotlin test
runs the same fixtures.

`tests/tune.js` **audits the fixtures** for a place of the expected name within
50 km of the test coordinates. Fixtures whose place is below the dataset's 15k
population floor cannot be tested and must not be added.

## How to update / deploy

**Website:**
```bash
cd "$(git rev-parse --show-toplevel)"
git add -A && git commit -m "<message>" && git push
```
Pages rebuilds in ~1 min. **Bump `sw.js` `VERSION` (currently `v8`) first if you
changed any cached asset** — `index.html` and `privacy.html` are both precached.

**Never commit under a real name, and never commit a home directory path.**
This repo is public, and with Pages source `master:/` *every* file in it is
served publicly — including `AGENTS.md` and `README.md`. There is no git
identity configured on this machine, so without an explicit override git falls
back to the macOS account name and hostname. Commit with:

```bash
git -c user.name="Weather Dashboard" -c user.email="weather@example.com" commit -m "..."
```
or set it once with `git config user.name` / `user.email`. Write paths as
`$(git rev-parse --show-toplevel)` or `~/...`, never `/Users/<name>/...`.

**Android:** see `android/README.md`. Short version:
```bash
cd android
./tools/bootstrap-toolchain.sh   # once — JDK 17 + SDK
./tools/make-keystore.sh         # once — back the keystore up
./tools/build-apk.sh             # signed APK
```
Tag `v*` to have CI build and attach the APK to a GitHub Release.

**Releases.** The four `ANDROID_*` signing secrets are now configured on the
repository, so a `v*` tag builds, signs and publishes automatically. Before
tagging, bump **both** `versionCode` and `versionName` in
`android/app/build.gradle.kts` and make the tag match `versionName` exactly
(`v2.1.0` for `2.1.0`); never move an existing tag. The workflow also fails the
tag if the permission set changed. Already published:

- `v2.0.0` — native Compose rewrite (`versionCode 2`)
- `v2.1.0` — saved favourite places (`versionCode 3`)

The asset is `app-release.apk`. Verify a downloaded copy with
`apksigner verify --print-certs`; the certificate is `c885d4e7…614e2`. Only
`v2.1.0` onwards can be built by CI, because the secrets did not exist before.

## Conventions
- No comments unless they explain *why*. Keep JS `"use strict"` inline.
- Reuse existing helpers: web `esc()`, `fmt()`, `mean()`, `wx()`, `lbl()`,
  `timeL()`, `dayL()`, `$()`, `r2()`, `apiLat()`, `apiLon()`, `locate()`;
  Android `Geo.fmt/coord/dur/compass/wx/label`, `Display.*`.
- New metrics: add a label to `LABELS` (both sides), then render via a
  `.metrics`/`.kv` block (web) or `MetricGrid`/`KeyValueList` (Android).
- New Android UI strings are English, matching the website; there is no
  translation layer.

## Things that bit us
### Website
- **GitHub's US-West runners intermittently hang on `api.open-meteo.com`**
  (upstream issue #2329: one backend IP accepts connections and never answers).
  CI used to fetch live on a cold fixture cache, so it timed out at "Loading…".
  The fixtures are committed for that reason — CI must replay, not fetch.
- **`android-actions/setup-android@v3` fails on the current runner image** — it
  tries to install the long-removed `tools` package. The workflow selects the
  preinstalled SDK and calls `sdkmanager` directly.
- **`--` is illegal inside XML comments.** A comment mentioning the CSS variable
  `--bg` fails `mergeReleaseResources`.
- **`set -o pipefail` + `tr < /dev/urandom | head`** makes the generator script
  die of SIGPIPE. Use `openssl rand` instead.
- **`jsdelivr` regenerates `chart.umd.min.js` itself** — the self-hosted copy is
  the official `chart.umd.js` (byte-identical across unpkg and jsdelivr).
- **GeoNames' own centroids are coarse** (Toronto +6 km, Dubai +15 km), which is
  why the lookup gives large cities a "metro radius".
- **Quantising stored city coordinates to 2 decimals** introduced a 6.6 km error
  for Toronto. The stored grid is 4 decimals (~11 m).
- **`.metrics` is a CSS grid; grid items default to `min-width:auto`**, so long
  values forced an 8 px overflow. Fixed with `min-width:0` on `.metric`.
- **Changing `index.html` without bumping `sw.js` `VERSION` leaves installed
  PWAs on the old shell.** The favourites change shipped in `v7` first; the
  version only moved to `v8` afterwards. Stale-while-revalidate would catch up
  on a later load, but the bump is the contract, not a nicety.
- **Fixture keys must normalise POST bodies too.** `normalizeCoords` replaced
  `latitude=52.3` but not the comma-encoded grid body
  (`latitude=53.13%2C53.13…`), so the favourites test recorded a brand-new grid
  fixture from the live API. It now replaces the whole value up to `&`, for query
  strings and form bodies alike.

### Android
- **An un-awaited failing `async` killed the app.** The first native build
  fetched forecast and air quality with two `async` calls; when the emulator had
  no DNS, the air-quality child failed, was never awaited, and the exception
  escaped the `viewModelScope` as a `FATAL EXCEPTION`. Air quality is now
  wrapped in `runCatching` inside the child, and only the forecast's failure is
  awaited. Any future concurrent fetch must make every child failure
  impossible to escape.
- **Compose BOM 2026.11.01 / Compose 1.13 and lifecycle 2.11.1 do not build
  here** — they require AGP 9.1 and compileSdk 37. The error names the offending
  AAR metadata; the fix is to pin older versions, not to raise compileSdk.
- **The emulator's DNS broke after a system crash.** `ping` to an IP worked but
  `api.open-meteo.com` did not resolve. Restarting with
  `-dns-server 8.8.8.8` fixed it; the AVD is `df-test`.
- **The emulator can ANR the app while the app is fine.** On this host the
  software-rendered AVD ended up ANRing `system_server`, the IME and other apps
  at the same time. `kill -3` showed the app's main thread idle in
  `MessageQueue.next`, so an "isn't responding" dialog is not proof of an app
  bug there — check the whole system, and cold-boot with more memory
  (`-memory 4096`) before chasing it.
- **The map takes vertical drags.** A page scroll that starts on the map pans
  the map instead (same as Leaflet). Scroll the page outside the map or use its
  fullscreen (⛶) button.
- **The map marker needs the map centre, not just its own coordinates.** An
  early version subtracted the marker from itself and pinned the label to the
  top edge whenever the map was panned.
- **`adb` is not on PATH** here; use
  `~/Library/Android/sdk/platform-tools/adb` and always pass
  `-s emulator-5554` (other AVDs have run alongside).
- **`Bitmap.createBitmap(IntArray, w, h, config)` with an ARGB array** needs the
  array length to be exactly `w*h`; the grid overlay is 8×8 pixels per cell.
- **The city list is 34 135 records.** Parsing it into objects on first use was
  fine but allocation-heavy, so `Cities` stores primitive arrays plus two small
  name tables keyed by index.
- The adaptive launcher icon's foreground is padded to ~66 %; `make-icons.sh`
  derives everything from the web app's `icon-512.png`.

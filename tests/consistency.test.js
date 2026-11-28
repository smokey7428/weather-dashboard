#!/usr/bin/env node
/* Guards the allow-list and the generated Android data.
 *
 * The allow-list appears in three separate places:
 *
 *   1. the Content-Security-Policy in index.html   (what the browser permits)
 *   2. ALLOWED_HOSTS in data/Hosts.kt              (what the native app permits)
 *   3. isDataRequest / isTileRequest in sw.js      (what gets cached)
 *
 * These must agree. If the CSP names a host the app blocks, the feature breaks
 * silently on Android only; if the app permits a host the CSP does not, the two
 * privacy claims stop matching each other. Neither is caught by any other test.
 *
 * It also checks that the city data and the test fixtures the Android app ships
 * are still derived from the web app's copies, and that the native rewrite has
 * not quietly grown a WebView, a permission or an unlisted server again.
 *
 * Usage: node tests/consistency.test.js
 */
"use strict";

const fs = require("fs");
const path = require("path");

const ROOT = path.join(__dirname, "..");
const read = (p) => fs.readFileSync(path.join(ROOT, p), "utf8");

const results = [];
function check(name, ok, detail) {
  results.push({ name, ok });
  console.log(`${ok ? "  ok  " : "  FAIL"}  ${name}${!ok && detail ? "\n         " + detail : ""}`);
}

/* ---- 1. CSP in index.html ---- */
const html = read("index.html");
const cspMatch = html.match(/http-equiv="Content-Security-Policy"\s+content="([\s\S]*?)"\s*\/>/);
if (!cspMatch) {
  console.log("  FAIL  could not find the Content-Security-Policy meta tag");
  process.exit(1);
}
const csp = cspMatch[1];

function cspHosts(directive) {
  const m = csp.match(new RegExp(directive + "([^;]*);"));
  if (!m) return [];
  return [...m[1].matchAll(/https:\/\/([a-z0-9.-]+)/gi)].map((x) => x[1].toLowerCase());
}
const cspAll = new Set([...cspHosts("connect-src"), ...cspHosts("img-src")]);

/* ---- 2. ALLOWED_HOSTS in Hosts.kt ---- */
const kotlin = read("android/app/src/main/java/com/smokey7428/weatherdashboard/data/Hosts.kt");
const ktMatch = kotlin.match(/ALLOWED_HOSTS\s*=\s*setOf\(([\s\S]*?)\)/);
if (!ktMatch) {
  console.log("  FAIL  could not find ALLOWED_HOSTS in data/Hosts.kt");
  process.exit(1);
}
const ktAll = new Set([...ktMatch[1].matchAll(/"([a-z0-9.-]+)"/gi)].map((x) => x[1].toLowerCase()));
/* The set may be written with named constants; resolve those too. */
const ktConsts = {};
for (const m of kotlin.matchAll(/const val ([A-Z0-9_]+) = "([a-z0-9.-]+)"/g)) ktConsts[m[1]] = m[2];
for (const m of ktMatch[1].matchAll(/\b([A-Z][A-Z0-9_]+)\b/g)) {
  if (ktConsts[m[1]]) ktAll.add(ktConsts[m[1]].toLowerCase());
}

/* ---- 3. predicates in sw.js ---- */
const sw = read("sw.js");
function swPredicate(fnName) {
  const re = new RegExp(
    "function " + fnName + "\\(url\\)\\s*\\{[\\s\\S]*?return\\s*(\\/.+?\\/)\\.test\\(url\\.hostname\\);"
  );
  const m = sw.match(re);
  if (!m) return null;
  return new RegExp(m[1].slice(1, -1));
}
const isData = swPredicate("isDataRequest");
const isTile = swPredicate("isTileRequest");

console.log(`CSP hosts (${cspAll.size}):        ${[...cspAll].sort().join(", ")}`);
console.log(`Kotlin hosts (${ktAll.size}):     ${[...ktAll].sort().join(", ")}`);
console.log("");

/* ---- comparisons ---- */
const onlyCsp = [...cspAll].filter((h) => !ktAll.has(h)).sort();
const onlyKotlin = [...ktAll].filter((h) => !cspAll.has(h)).sort();

check(
  "CSP and the app's native allow-list name the same hosts",
  onlyCsp.length === 0 && onlyKotlin.length === 0,
  [
    onlyCsp.length ? `only in CSP (would be blocked on Android): ${onlyCsp.join(", ")}` : "",
    onlyKotlin.length ? `only in Kotlin (not permitted by the CSP): ${onlyKotlin.join(", ")}` : "",
  ].filter(Boolean).join("\n         ")
);

check("both allow-lists are non-empty", cspAll.size > 0 && ktAll.size > 0);

if (!isData || !isTile) {
  check("could find the service-worker host predicates", false,
    "isDataRequest/isTileRequest not parsed");
} else {
  const uncovered = [...ktAll].filter((h) => !isData.test(h) && !isTile.test(h)).sort();
  check(
    "every allowed host is routed by the service worker",
    uncovered.length === 0,
    `not matched by isDataRequest or isTileRequest: ${uncovered.join(", ")}`
  );
}

/* ---- 4. the native app only names allowed hosts ---- */
const JAVA_DIR = "android/app/src/main/java";
function kotlinFiles(dir) {
  const out = [];
  for (const entry of fs.readdirSync(path.join(ROOT, dir), { withFileTypes: true })) {
    const rel = path.join(dir, entry.name);
    if (entry.isDirectory()) out.push(...kotlinFiles(rel));
    else if (entry.name.endsWith(".kt")) out.push(rel);
  }
  return out;
}
const sources = kotlinFiles(JAVA_DIR);
const allKotlin = sources.map(read).join("\n");
const literalHosts = new Set(
  [...allKotlin.matchAll(/https:\/\/([a-z0-9.-]+)/gi)].map((m) => m[1].toLowerCase())
);
/* These are opened in the user's browser by the footer, not requested by the
 * app, so they deliberately are not on the request allow-list. */
const BROWSER_LINKS = new Set([
  "open-meteo.com",
  "www.rainviewer.com",
  "www.esri.com",
  "www.geonames.org",
]);
const strayHosts = [...literalHosts]
  .filter((h) => !ktAll.has(h) && !BROWSER_LINKS.has(h))
  .sort();
check(
  "every literal URL in the Kotlin sources is on the allow-list or a browser link",
  strayHosts.length === 0,
  `not allowed: ${strayHosts.join(", ")}`
);

check(
  "the Android app no longer embeds a WebView",
  !/android\.webkit|WebViewAssetLoader|appassets\.androidplatform/.test(allKotlin),
  "a WebView reference came back; this app is meant to be native"
);
check(
  "no JavaScript bridge is left behind",
  !/JavascriptInterface|addJavascriptInterface/.test(allKotlin)
);

/* ---- 5. manifest permissions ---- */
const manifest = read("android/app/src/main/AndroidManifest.xml");
const perms = [...manifest.matchAll(/<uses-permission\s+android:name="([^"]+)"/g)]
  .map((m) => m[1])
  .sort();
const expectedPerms = [
  "android.permission.ACCESS_COARSE_LOCATION",
  "android.permission.ACCESS_FINE_LOCATION",
  "android.permission.INTERNET",
].sort();
check(
  "the manifest declares exactly three permissions",
  JSON.stringify(perms) === JSON.stringify(expectedPerms),
  `declared: ${perms.join(", ") || "(none)"}`
);

/* ---- 6. generated Android data still matches the web app ---- */
const citiesJs = read("vendor/cities/cities.js");
const rawMatch = citiesJs.match(/var RAW=("(?:[^"\\]|\\.)*");/);
const declaredCount = Number((citiesJs.match(/count:(\d+)/) || [])[1]);
if (!rawMatch || !declaredCount) {
  check("could parse vendor/cities/cities.js", false);
} else {
  const raw = JSON.parse(rawMatch[1]);
  const androidCities = read("android/app/src/main/assets/cities.txt").replace(/\n+$/, "");
  check(
    "Android cities.txt is byte-identical to the web city list",
    androidCities === raw,
    "run: node tools/export-android-assets.js"
  );
  const places = androidCities.split("\n");
  check(
    "Android cities.txt has the declared number of places",
    places.length === declaredCount,
    `${places.length} lines, cities.js says ${declaredCount}`
  );

  function tsvMap(file) {
    const out = {};
    for (const line of read(file).trim().split("\n")) {
      const [key, ...rest] = line.split("\t");
      if (key) out[key] = rest.join("\t");
    }
    return out;
  }
  const webCountry = JSON.parse(citiesJs.match(/var CC=(\{.*?\});/)[1]);
  const webRegion = JSON.parse(citiesJs.match(/var A1=(\{.*?\});/)[1]);
  const webRegions = Object.fromEntries(Object.entries(webRegion).filter(([, v]) => v));
  check(
    "Android countries.tsv matches the web country table",
    JSON.stringify(tsvMap("android/app/src/main/assets/countries.tsv")) === JSON.stringify(webCountry),
    "run: node tools/export-android-assets.js"
  );
  check(
    "Android regions.tsv matches the web region table",
    JSON.stringify(tsvMap("android/app/src/main/assets/regions.tsv")) === JSON.stringify(webRegions),
    "run: node tools/export-android-assets.js"
  );
  const countries = new Set(Object.keys(webCountry));
  const usedCountries = new Set(places.map((line) => line.split("|")[1]));
  const missingCountries = [...usedCountries].filter((c) => !countries.has(c));
  check(
    "every placeholder has a country name",
    missingCountries.length === 0,
    `missing: ${missingCountries.slice(0, 10).join(", ")}`
  );
}

const cases = require("./cases.js");
const androidCases = JSON.parse(read("android/app/src/test/resources/city-cases.json"));
check(
  "Android city fixtures match tests/cases.js",
  JSON.stringify(androidCases.cities) === JSON.stringify(cases.cities) &&
    JSON.stringify(androidCases.towns) === JSON.stringify(cases.towns),
  "run: node tools/export-android-assets.js"
);

const fixtureDir = "tests/fixtures";
const androidFixtureDir = "android/app/src/test/resources/fixtures";
let fixturesMatch = true;
const fixtureNotes = [];
for (const name of fs.readdirSync(path.join(ROOT, fixtureDir))) {
  if (!name.endsWith(".json")) continue;
  const a = fs.readFileSync(path.join(ROOT, fixtureDir, name));
  let b = null;
  try {
    b = fs.readFileSync(path.join(ROOT, androidFixtureDir, name));
  } catch (e) {
    // missing copy is reported below
  }
  if (!b || !a.equals(b)) {
    fixturesMatch = false;
    fixtureNotes.push(name);
  }
}
check(
  "Android test fixtures are identical to tests/fixtures",
  fixturesMatch,
  `out of date: ${fixtureNotes.join(", ")}; run: node tools/export-android-assets.js`
);

/* ---- 7. the saved-places cap is the same on both clients ---- */
const favMaxWeb = Number((html.match(/FAV_MAX\s*=\s*(\d+)/) || [])[1]);
const favoritesKt = read(
  "android/app/src/main/java/com/smokey7428/weatherdashboard/data/Favorites.kt"
);
const favMaxKt = Number((favoritesKt.match(/const val MAX\s*=\s*(\d+)/) || [])[1]);
check(
  "the web and Android favourite limits agree",
  favMaxWeb > 0 && favMaxWeb === favMaxKt,
  `web ${favMaxWeb || "?"}, Android ${favMaxKt || "?"}`
);

const failed = results.filter((r) => !r.ok);
console.log(`\n${results.length - failed.length}/${results.length} checks passed`);
console.log(failed.length ? "FAIL" : "PASS");
process.exit(failed.length ? 1 : 0);

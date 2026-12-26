#!/usr/bin/env node
// Checks the BUILT website (site/dist) against the promises the site makes, so a careless edit fails CI
// instead of reaching visitors. Run after `node site/tools/build-site.mjs`:
//
//   node site/tools/check-site.mjs                  checks site/dist
//   node site/tools/check-site.mjs --release 1.1.0  also checks the site is ready for that release
//
// What it checks:
//  1. Strict-CSP hygiene: no inline <script>, no inline event handlers, no remote scripts, styles, fonts or
//     images (the Content-Security-Policy in vercel.json would block them silently in production).
//  2. Pages: one <h1>, a <title>, a description, a canonical link, a skip link, `main` landmark, every <img> has
//     alt, width and height (no layout shift), every in-page #anchor exists.
//  3. Weight: total dist size and each script/stylesheet stay under a budget.
//  4. Website freshness: when the app version reaches the version named in data/coming.json, the "next release"
//     block must be removed (see "Updating the website at a release" in site/README.md). With --release it
//     fails for the version being released.
import { readFileSync, readdirSync, statSync, existsSync } from "node:fs";
import { join, dirname, extname } from "node:path";
import { fileURLToPath } from "node:url";
import { gzipSync } from "node:zlib";

const SITE = join(dirname(fileURLToPath(import.meta.url)), "..");
const ROOT = join(SITE, "..");
const DIST = join(SITE, "dist");
const args = process.argv.slice(2);
const releaseIdx = args.indexOf("--release");
const releasing = releaseIdx >= 0 ? args[releaseIdx + 1] : null;

const errors = [];
const warns = [];
const fail = (m) => errors.push(m);

if (!existsSync(DIST)) { console.error("site/dist is missing: run node site/tools/build-site.mjs first"); process.exit(2); }

function walk(dir) {
  return readdirSync(dir).flatMap((n) => {
    const p = join(dir, n);
    return statSync(p).isDirectory() ? walk(p) : [p];
  });
}
const files = walk(DIST);
const rel = (p) => p.slice(DIST.length + 1).replaceAll("\\", "/");

// ---- 3. weight ------------------------------------------------------------------------------------------------
const BUDGET_TOTAL = 1_200_000;      // bytes, everything in dist
const BUDGET_JS_GZ = 24_000;         // each script, gzipped
const BUDGET_CSS_GZ = 30_000;        // each stylesheet, gzipped
const total = files.reduce((n, f) => n + statSync(f).size, 0);
if (total > BUDGET_TOTAL) fail(`dist is ${(total / 1024) | 0} KB, over the ${(BUDGET_TOTAL / 1024) | 0} KB budget`);
for (const f of files) {
  const ext = extname(f);
  if (ext !== ".js" && ext !== ".css") continue;
  const gz = gzipSync(readFileSync(f)).length;
  const limit = ext === ".js" ? BUDGET_JS_GZ : BUDGET_CSS_GZ;
  if (gz > limit) fail(`${rel(f)} is ${gz} bytes gzipped, over its ${limit} budget`);
}

// ---- 1 + 2. html ------------------------------------------------------------------------------------------------
const REMOTE = /^(https?:)?\/\//i;
for (const f of files.filter((p) => p.endsWith(".html"))) {
  const name = rel(f);
  const html = readFileSync(f, "utf8");
  const isPage = name === "index.html";

  for (const m of html.matchAll(/<script\b([^>]*)>([\s\S]*?)<\/script>/gi)) {
    const attrs = m[1];
    const src = /\bsrc\s*=\s*["']([^"']+)["']/i.exec(attrs);
    if (!src && m[2].trim() && !/type\s*=\s*["']application\/(ld\+)?json["']/i.test(attrs)) {
      fail(`${name}: inline <script> (the CSP blocks it): ${m[2].trim().slice(0, 60)}`);
    }
    if (src && REMOTE.test(src[1])) fail(`${name}: remote script ${src[1]}`);
  }
  for (const m of html.matchAll(/\son(?:click|load|error|mouse\w+|key\w+|focus|blur|change|submit)\s*=/gi)) {
    fail(`${name}: inline event handler (${m[0].trim()})`);
  }
  for (const m of html.matchAll(/<link\b[^>]*>/gi)) {
    const rel_ = /\brel\s*=\s*["']([^"']+)["']/i.exec(m[0]);
    const href = /\bhref\s*=\s*["']([^"']+)["']/i.exec(m[0]);
    if (href && REMOTE.test(href[1]) && rel_ && !/canonical|alternate|me|author|license/.test(rel_[1])) {
      fail(`${name}: remote <link rel=${rel_[1]}> ${href[1]}`);
    }
  }
  for (const m of html.matchAll(/<(img|source|iframe|video|audio)\b[^>]*\bsrc(?:set)?\s*=\s*["']([^"']+)["']/gi)) {
    if (REMOTE.test(m[2].trim())) fail(`${name}: remote <${m[1]}> source ${m[2].slice(0, 70)}`);
  }
  for (const m of html.matchAll(/url\(\s*["']?(https?:)?\/\/[^)]+\)/gi)) fail(`${name}: remote url() ${m[0].slice(0, 70)}`);
  for (const m of html.matchAll(/<img\b[^>]*>/gi)) {
    const t = m[0];
    if (!/\balt\s*=/.test(t)) fail(`${name}: <img> without alt: ${t.slice(0, 80)}`);
    if (!/\bwidth\s*=/.test(t) || !/\bheight\s*=/.test(t)) fail(`${name}: <img> without width and height (layout shift): ${t.slice(0, 80)}`);
  }
  if (!/<title>[^<]+<\/title>/i.test(html)) fail(`${name}: no <title>`);

  if (isPage) {
    const h1 = (html.match(/<h1[\s>]/gi) || []).length;
    if (h1 !== 1) fail(`${name}: ${h1} <h1> elements (want exactly one)`);
    if (!/<meta[^>]+name=["']description["']/i.test(html)) fail(`${name}: no meta description`);
    if (!/<link[^>]+rel=["']canonical["']/i.test(html)) fail(`${name}: no canonical link`);
    if (!/<meta[^>]+property=["']og:image["']/i.test(html)) fail(`${name}: no og:image`);
    if (!/<meta[^>]+name=["']viewport["']/i.test(html)) fail(`${name}: no viewport meta`);
    if (!/<main\b/i.test(html)) fail(`${name}: no <main> landmark`);
    if (!/class=["'][^"']*\bskip\b/i.test(html)) fail(`${name}: no skip link`);
    if (/\{\{[a-z_]+\}\}/i.test(html)) fail(`${name}: an unfilled {{placeholder}} is left in the page`);
    const ids = new Set([...html.matchAll(/\sid=["']([^"']+)["']/g)].map((m) => m[1]));
    for (const m of html.matchAll(/\shref=["']#([^"']+)["']/g)) {
      if (!ids.has(m[1])) fail(`${name}: link to #${m[1]} but no element has that id`);
    }
  }
}

// ---- security headers contract ----------------------------------------------------------------------------------
try {
  const v = JSON.parse(readFileSync(join(SITE, "vercel.json"), "utf8"));
  const csp = JSON.stringify(v.headers ?? "");
  if (!/script-src 'self'/.test(csp) || /unsafe-inline[^;]*script|script-src[^;]*unsafe-inline/.test(csp)) {
    fail("vercel.json: the script-src of the Content-Security-Policy must stay 'self' only");
  }
  if (!/connect-src 'none'/.test(csp)) fail("vercel.json: connect-src must stay 'none' (the site never talks to a server)");
} catch (e) { fail("vercel.json: " + e.message); }

// ---- 4. website freshness -----------------------------------------------------------------------------------------
function versionParts(s) { return String(s).replace(/^v/, "").split(".").map((n) => parseInt(n, 10) || 0); }
function cmp(a, b) {
  const x = versionParts(a), y = versionParts(b);
  for (let i = 0; i < 3; i++) { if ((x[i] || 0) !== (y[i] || 0)) return (x[i] || 0) - (y[i] || 0); }
  return 0;
}
const gradle = readFileSync(join(ROOT, "app/build.gradle.kts"), "utf8");
const appVersion = (/versionName\s*=\s*"([^"]+)"/.exec(gradle) || [])[1];
const comingFile = join(SITE, "data/coming.json");
if (existsSync(comingFile)) {
  const c = JSON.parse(readFileSync(comingFile, "utf8"));
  if (!c.version) {
    fail('data/coming.json needs a "version" (the release it announces, for example "1.1.0") so CI can remind us to remove it');
  } else {
    const shipped = (appVersion && cmp(appVersion, c.version) >= 0) || (releasing && cmp(releasing, c.version) >= 0);
    if (shipped) {
      fail(`The website still announces ${c.version} as "coming next", but the app is at ${releasing ?? appVersion}. ` +
        `Update the website: delete site/data/coming.json, change "Four widgets"/permissions/feature copy that the release ` +
        `changed, add the release's screenshots, and add a news post. See "Updating the website at a release" in site/README.md.`);
    }
  }
} else if (releasing) {
  warns.push(`No data/coming.json: fine if ${releasing} is already described on the page.`);
}
if (releasing && appVersion && releasing.replace(/^v/, "") !== appVersion) {
  fail(`--release ${releasing} does not match versionName ${appVersion}`);
}

for (const w of warns) console.log("warning: " + w);
if (errors.length) {
  console.error(`\nsite check failed (${errors.length}):`);
  for (const e of errors) console.error(" - " + e);
  process.exit(1);
}
console.log(`site check passed: ${files.length} files, ${(total / 1024) | 0} KB${appVersion ? `, app ${appVersion}` : ""}`);

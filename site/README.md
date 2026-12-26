# Emberbyte website

A static site (no framework, no analytics, no cookies) deployed on Vercel from this folder.

## How it works
- `index.html` is a template. `tools/build-site.mjs` fills it in and writes the finished site to `dist/`:
  the latest version, size and download link, the changelog (from the latest GitHub Release notes), the earlier
  releases, the news list (`news/*.md`), `robots.txt`, `sitemap.xml` and `404.html`. It needs only Node 18+.
- If GitHub's API is unreachable the build uses `data/releases.json` (a committed snapshot), so a deploy never fails
  because of it. `--offline` forces the snapshot.
- `python tools/make-assets.py` (needs `pip install fonttools brotli pillow`) generates the 12 themes from the app's
  palettes, the link preview image and the icon. With `--captures FOLDER` it also cuts the hero phone again from a full
  1080 px capture named `theme_ember_dark.png`. That phone is the only screenshot on the page.
- Everything else that shows the app is an explainer: HTML, CSS and a few inline SVG shapes. `index.html` holds each one
  in its **finished** state, which is what visitors without JavaScript or with reduced motion see. `app.js` puts it back
  to its first frame with the classes `w1`, `w2`, ... ("waiting for step n") and removes them on a timeline;
  the curves and durations are in the motion block at the end of `styles.css`. To add one: give it `class="x"`,
  `data-x="name"` and a `ready.name` function.
- The widget's soft shapes are computed in `build-site.mjs` with the same number of points, so any shape morphs into any
  other. The widget explainer shows shapes and themes from the next release: change its caption when that ships.
- The hero's wave is CSS and has to meet the wave inside the screenshot. If the Home screen changes, update the
  `--line-y` numbers and `.rest` in `styles.css`.
- `assets/team/*.webp` are the makers' public GitHub pictures at 192 px. Replace the files when the pictures change.
- Vendored as published: Mona Sans (SIL OFL, `assets/fonts/OFL-mona-sans.txt`) and four Phosphor icons inlined in
  `index.html` (MIT, `assets/vendor/phosphor-icons-LICENSE.txt`). The GitHub, Orion Store and Obtainium marks are the
  official ones, inlined once at the top of `index.html`; sources and licences are in `assets/vendor/store-marks.txt`. There is no JavaScript library.
- Motion is one system, described in the comment at the top of the motion block in `styles.css` (curves, durations, one
  stagger step, what stays still). Put `data-r` on anything that should arrive when it is scrolled to, and
  `style="--d:n"` to place it n steps later. An `h2` with `data-r` rises line by line.
- The welcome screen (1.6 s) is the `.intro` element and the `.opening` rules in `styles.css`. `assets/mode.js` decides
  before the first paint if it shows: once a browser session, never with a `#section` in the address or reduced motion.
  Any click, key, touch or scroll skips it. To see it again, clear the session storage. To remove it for good, delete
  `data-intro` from the script tag in `index.html`.
- `app.js` only adds behaviour. The page is complete without it, and motion is off when the visitor asks for less.

## The "next release" section
`data/coming.json` holds a headline and a few items (`title`, `text`). The build turns it into a section and a link in
the menus. Delete the file when the release is out and both disappear. Do not put dates in it.

## Post news
Add `news/YYYY-MM-DD-title.md`:

```
---
title: Short headline
date: 2026-11-01
link: https://optional.example/link
---
Optional Markdown text.
```

Push to `main`: Vercel redeploys. A new GitHub Release rebuilds the site by itself (see below).

## Preview locally
```
node site/tools/build-site.mjs --offline
python -m http.server 5188 --directory site/dist
```

## Vercel setup (once)
1. Import the GitHub repository in Vercel. **Root Directory: `site`**. The build command, output directory and
   security headers come from `vercel.json`.
2. Settings, Git, Deploy Hooks: create a hook for `main` and save its URL as the repository secret
   `VERCEL_DEPLOY_HOOK` (GitHub, Settings, Secrets and variables, Actions). The workflow
   `.github/workflows/site-rebuild.yml` then rebuilds the site whenever a release is published or edited.
3. Optional: set `SITE_URL` (for example `https://emberbyte.app`; on Vercel the production address is detected automatically, currently `https://emberbyte-site.vercel.app`) in the Vercel environment variables so the preview
   image, canonical link and sitemap use your own domain.

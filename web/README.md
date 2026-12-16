# PyMob website

Landing page for [PyMob](https://github.com/abukiw86-oss/pyMob) built with
Next.js (App Router). It uses the same "blueprint at night" palette as the app
(`ui/theme/Color.kt`).

## What it does

- **Describes PyMob** — purpose, features, requirements and install steps.
- **Download section** — links point at GitHub Releases
  (`…/releases/latest/download/<apk>`), so the APKs always come from CI.
- **Architecture detection** — reads `navigator.userAgent`/`navigator.platform`
  for CPU tokens (`aarch64`, `armv7`, `x86_64` …) and falls back to the WebGL
  renderer string (Adreno/Mali/PowerVR ⇒ ARM, Intel ⇒ x86) to recommend the
  matching split APK:
  | Detected | Build |
  |---|---|
  | arm64 / ARMv8 | `app-arm64-v8a-release.apk` |
  | armv7 / armv6 | `app-armeabi-v7a-release.apk` |
  | x86_64 | `app-x86_64-release.apk` |
- **Desktop / unknown device** — shows all four builds with detailed
  descriptions instead, plus an iOS notice on iPhones/iPads.
- **Star + repo links** — the star button links to `…/starring` and shows the
  live star count from the GitHub API.
- Release status comes from `GET /repos/…/releases/latest`; until the first tag
  is published a “release pending” note is shown.

## Run

```bash
cd web
npm install
npm run dev      # http://localhost:3000
```

## Build / deploy

```bash
npm run build    # production build in .next/
npm run start    # serve the production build
```

Deploys anywhere Node runs — Vercel, Railway, a VPS (`npm ci && npm run build
&& npm run start`). The page is fully client-rendered for the download logic;
metadata/SEO tags live in `app/layout.js`.

## Files

```
app/layout.js               metadata, IBM Plex fonts, html shell
app/page.js                 hero, features, install steps, requirements, footer
app/globals.css             design tokens + responsive/animated styles
components/Reveal.js        scroll-into-view fade-up (IntersectionObserver)
components/DownloadSection.js  architecture detection + APK cards
components/StarButton.js    GitHub star link + live count
```

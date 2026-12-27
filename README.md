# MyReelDiary

Track and rate the movies you watch, ticket-stub style — now available as **both** a fixed web app (PWA) and a **native Android app** (Kotlin + Jetpack Compose) backed by **GitHub as the database and automatic update feed**.

## Project Layout

- `index.html`, `manifest.json`, `sw.js`, `icon-*.png` — Web app (PWA), updated to build 18
- `data/movies.json`, `data/challenges.json`, `data/meta.json` — **GitHub database** (pre-seeded with all 71 movies exported from Firebase, with missing `createdAt` timestamps backfilled)
- `android/` — Native Android app (Kotlin, Jetpack Compose, Material 3, Vintage Leather & Brass theme)
- `.github/workflows/android-release.yml` — Automatically builds and publishes a new APK release on every push to `main`
- `.github/workflows/pages.yml` — Automatically deploys the web app to GitHub Pages

## Web App Fixes (Build 18)

1. Fixed fatal startup crash on `#encBackupBtn` / `#encRestoreBtn` (were bound before `renderStats()` created them).
2. Fixed invalid `ref(moviesRef, id)` / `ref(challengesRef, id)` calls (now `child(...)`).
3. Fixed missing `createdAt` on new movies (`persistMovie()` previously forced the edit branch).
4. Fixed TMDb poster CORS console errors inside `extractDominantColor`.
5. Fixed floating label overlap (`Year`, `Director`) in the Add/Edit sheet.
6. Fixed `#newChallengeBtn` duplicate click handler.
7. Switched `sw.js` HTML caching to network-first so updates aren't stuck on stale cache.
8. Added **GitHub Database & Sync** settings so web & Android share `data/movies.json` (with Firebase RTDB still selectable).

## Connecting to GitHub

1. Create a repository named **`PlayNationX/MyReelDiary`** on GitHub (public recommended so reads work without a token, or private with a token).
2. Push this project:
   ```bash
   git push -u origin main
   ```
3. GitHub Actions will automatically:
   - Build & attach `MyReelDiary-v1.0.<run>.apk` under **Releases**
   - Deploy the web app to GitHub Pages (enable *Settings → Pages → Source: GitHub Actions*)
4. To **save edits directly to GitHub** from either the Android app or the web app:
   - Create a Fine-Grained Personal Access Token on GitHub scoped to `MyReelDiary` with **Contents: Read and write**
   - Paste it in **Settings → GitHub Database & Sync** in the app (stored in Android `EncryptedSharedPreferences`).

## Native Android App Features

- Vintage Leather & Brass ticket-stub UI (+ OLED, Indigo, and Light Paper themes)
- Pre-seeded offline-first local database (`data/movies.json`) — all 71 movies load instantly
- Live TMDb search, OMDb ratings (IMDb / Rotten Tomatoes / Metacritic), India streaming providers, cast filmographies, recommendations, alternate poster picker
- Half-star 1–10 rating picker, favorites, swipe-to-delete with Undo, duplicate detection
- Watched / Watching / Want / Stats tabs, List / Poster Grid / Timeline views, advanced filters
- Streaks, challenges, achievements, clickable rating histogram, CSV export, Firebase one-click import
- Optional 4-digit PIN + Biometric (Fingerprint/Face) app lock
- Automatic GitHub Releases updater (checks on launch or manually in Settings, downloads APK with progress, launches installer)

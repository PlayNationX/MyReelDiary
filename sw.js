/*
  MyReelDiary service worker.
  Caches the app shell (index.html, manifest, icons) so the app opens offline.
  All other requests (Firebase, TMDb, OMDb) pass straight through to the network —
  we never intercept or cache API calls, so live data and the app's own
  offline-queue logic keep working exactly as before.

  IMPORTANT: bump CACHE_NAME every time you redeploy index.html, same discipline
  as the APP_BUILD constant inside index.html — otherwise old tabs may keep
  serving a stale cached shell.
*/
const CACHE_NAME = 'reeldiary-shell-v19';
const SHELL_FILES = [
  './',
  './index.html',
  './manifest.json',
  './icon-192.png',
  './icon-512.png'
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME)
      .then((cache) => cache.addAll(SHELL_FILES))
      .then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter(k => k !== CACHE_NAME).map(k => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  const url = new URL(event.request.url);

  // Only handle same-origin GET requests for the app shell.
  // Never intercept data/*.json or cross-origin API calls (GitHub, Firebase, TMDb, OMDb).
  if (url.origin !== location.origin || event.request.method !== 'GET' || url.pathname.includes('/data/')) return;

  // Network-first for HTML so updates ship immediately without getting stuck on a stale cache.
  const isHtml = event.request.mode === 'navigate' || url.pathname.endsWith('.html') || url.pathname.endsWith('/');
  if (isHtml) {
    event.respondWith(
      fetch(event.request)
        .then((networkResponse) => {
          if (networkResponse && networkResponse.ok) {
            const clone = networkResponse.clone();
            caches.open(CACHE_NAME).then((cache) => cache.put(event.request, clone));
          }
          return networkResponse;
        })
        .catch(() => caches.match(event.request))
    );
    return;
  }

  event.respondWith(
    caches.match(event.request).then((cached) => {
      const networkFetch = fetch(event.request)
        .then((networkResponse) => {
          if (networkResponse && networkResponse.ok) {
            const clone = networkResponse.clone();
            caches.open(CACHE_NAME).then((cache) => cache.put(event.request, clone));
          }
          return networkResponse;
        })
        .catch(() => cached); // offline fallback

      return cached || networkFetch;
    })
  );
});

/*
  Periodic Background Sync — HONEST SCOPE NOTE:
  This API only exists in Chromium browsers, only fires for installed PWAs with a
  high-enough site engagement score, and Chrome itself decides the actual interval
  (your requested minInterval is a floor, not a guarantee). It does not exist at all
  in Safari/iOS. There is no way for a plain client-side web app to run real Firebase
  sync logic in the background without a much heavier setup (a backend push service).
  So rather than pretend to "sync your data" while the app is closed, this handler
  does the one honest, useful thing available to it: refreshing the cached app shell,
  so that the next time you do open the app — online or offline — you're less likely
  to be looking at a stale cached version.
*/
self.addEventListener('periodicsync', (event) => {
  if(event.tag === 'reeldiary-shell-refresh'){
    event.waitUntil(
      caches.open(CACHE_NAME).then((cache) =>
        Promise.all(SHELL_FILES.map((f) =>
          fetch(f, {cache:'no-store'}).then((res) => res.ok && cache.put(f, res)).catch(() => {})
        ))
      )
    );
  }
});

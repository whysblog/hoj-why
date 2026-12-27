const CACHE_NAME = 'akioi-excalidraw-v1';
const PRECACHE = [
  '/excalidraw/',
  '/excalidraw/index.html',
  '/excalidraw/manifest.json',
  '/excalidraw/react.production.min.js',
  '/excalidraw/react-dom.production.min.js',
  '/excalidraw/excalidraw.production.min.js',
  '/excalidraw/icon-192.png',
  '/excalidraw/icon-512.png'
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(PRECACHE)).then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k)))
    ).then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  if (event.request.method !== 'GET') return;
  event.respondWith(
    caches.match(event.request).then((cached) => {
      if (cached) return cached;
      return fetch(event.request).then((resp) => {
        if (resp && resp.status === 200 && event.request.url.indexOf('/excalidraw/') !== -1) {
          const clone = resp.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(event.request, clone));
        }
        return resp;
      }).catch(() => cached);
    })
  );
});

// Funciona sense connexió. Amb connexió mana sempre la versió publicada; si no n'hi ha, la guardada.
const CAU = 'purgatonic';
const FITXERS = ['./', 'estil.css', 'app.js', 'so.js', 'nucli.js', 'jost.ttf', 'manifest.webmanifest',
  'icones/icona.svg', 'icones/icona-180.png', 'icones/icona-192.png', 'icones/icona-512.png'];

self.addEventListener('install', (e) => {
  self.skipWaiting();
  e.waitUntil(caches.open(CAU).then((c) => c.addAll(FITXERS.map((f) => new Request(f, { cache: 'reload' })))));
});
self.addEventListener('activate', (e) => e.waitUntil(self.clients.claim()));
self.addEventListener('fetch', (e) => {
  if (e.request.method !== 'GET' || !e.request.url.startsWith(self.registration.scope)) return;
  e.respondWith((async () => {
    const cau = await caches.open(CAU);
    try {
      const r = await fetch(e.request, { cache: 'no-cache', signal: AbortSignal.timeout(4000) });
      if (r.ok) e.waitUntil(cau.put(e.request, r.clone()));
      return r;
    } catch {
      return (await cau.match(e.request, { ignoreSearch: true })) || Response.error();
    }
  })());
});

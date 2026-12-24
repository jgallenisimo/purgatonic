// Funciona sense connexió. Amb connexió mana sempre la versió publicada; si no n'hi ha, la guardada.
const CAU = 'purgatonic';
const FITXERS = ['./', 'estil.css', 'comu.js', 'audio.js', 'lliure.js', 'sequencies.js', 'exemples.js', 'manual.js', 'programat.js',
  'app.js', 'so.js', 'nucli.js', 'jost.ttf', 'manifest.webmanifest',
  'icones/icona.svg', 'icones/icona-180.png', 'icones/icona-192.png', 'icones/icona-512.png'];

self.addEventListener('install', (e) => {
  self.skipWaiting();
  e.waitUntil(caches.open(CAU).then((c) => c.addAll(FITXERS.map((f) => new Request(f, { cache: 'reload' })))));
});
self.addEventListener('activate', (e) => e.waitUntil(self.clients.claim()));
self.addEventListener('fetch', (e) => {
  if (e.request.method !== 'GET' || !e.request.url.startsWith(self.registration.scope)) return;
  if (e.request.url.startsWith(new URL('instala/', self.registration.scope))) return;     // la pàgina de baixada i l'APK, sempre directes
  e.respondWith((async () => {
    const cau = await caches.open(CAU);
    const control = new AbortController();
    const espera = setTimeout(() => control.abort(), 4000);      // només fins que el servidor contesta
    try {
      const r = await fetch(e.request, { cache: 'no-cache', signal: control.signal });
      clearTimeout(espera);
      if (r.ok) e.waitUntil(cau.put(e.request, r.clone()));
      return r;
    } catch {
      return (await cau.match(e.request, { ignoreSearch: true })) || Response.error();
    }
  })());
});

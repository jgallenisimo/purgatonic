'use strict';
// Quan ja s'ha carregat tot: la primera pantalla.
mostra('lliure');
pinta();

// Sense connexió: la pàgina es guarda al navegador la primera vegada que s'obre.
if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').catch(() => {});

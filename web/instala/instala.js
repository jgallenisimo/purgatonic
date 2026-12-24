'use strict';
// El mòbil de qui obre la pàgina, primer.
if (/iPhone|iPad|iPod/.test(navigator.userAgent)) document.querySelector('main').insertBefore(document.getElementById('iphone'), document.getElementById('android'));

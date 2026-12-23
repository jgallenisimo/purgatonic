'use strict';
const VERSIO = '0.6';
const { Cataleg: cataleg, Volum } = PurgatonicNucli.cat.cellodrone.proves;
const $ = (id) => document.getElementById(id);

// ------------------------------------------------------------------ ajustos

const CLAU = 'purgatonic-ajustos';
const SOLS = [['nota', 'nota sola'], ['buit', 'quinta buida']];
const HABITUALS = [['M', 'major'], ['m', 'menor'], ['7', 'setena']];
const esHabitual = (codi) => [...SOLS, ...HABITUALS].some(([c]) => c === codi);

/** posicio: la del lliscador de volum. altre: el tipus que ocupa el botó de l'esquerra de «Més…», l'últim que s'hi ha triat. */
const ajustos = { nota: 0, tipus: 'M', natural: false, la: 440, amplitud: 'ampli', posicio: 0.8, altre: 'dis' };
const valids = {
  nota: (v) => Number.isInteger(v) && v >= 0 && v < 12,
  tipus: (v) => cataleg.tipus.includes(v),
  natural: (v) => typeof v === 'boolean',
  la: (v) => [440, 441, 442].includes(v),
  amplitud: (v) => ['ampli', 'estret'].includes(v),
  altre: (v) => cataleg.tipus.includes(v) && !esHabitual(v),
  posicio: (v) => typeof v === 'number' && v >= 0 && v <= 1,
};
try {
  const desats = JSON.parse(localStorage.getItem(CLAU)) || {};
  if (desats.posicio === undefined && valids.posicio(desats.volum)) desats.posicio = Volum.migra(desats.volum);
  for (const k in valids) if (valids[k](desats[k])) ajustos[k] = desats[k];
} catch { /* navegació privada o dades malmeses: valors inicials */ }
if (!esHabitual(ajustos.tipus)) ajustos.altre = ajustos.tipus;

function desa() {
  try { localStorage.setItem(CLAU, JSON.stringify(ajustos)); } catch { /* sense emmagatzematge */ }
}

// ----------------------------------------------------------------------- so

let sonant = false;
let context = null;
let node = null;

const so = () => ({ nota: ajustos.nota, tipus: ajustos.tipus, natural: ajustos.natural, la: ajustos.la, amplitud: ajustos.amplitud });

/**
 * Cada «Toca» obre una sortida d'àudio nova. Així, si s'ha connectat o desconnectat un altaveu
 * Bluetooth, n'hi ha prou d'aturar i tornar a tocar perquè el so s'hi adapti.
 */
async function toca() {
  if (sonant) return;
  sonant = true;
  avisa('');
  pinta();
  // A l'iPhone, «playback» fa que soni encara que l'interruptor de silenci estigui posat.
  try { if (navigator.audioSession) navigator.audioSession.type = 'playback'; } catch { /* no compatible */ }
  let meu = null;
  try {
    meu = context = new AudioContext({ latencyHint: 'playback' });
    const engegat = meu.resume();               // dins del mateix toc: Safari ho exigeix
    await meu.audioWorklet.addModule('so.js');
    await engegat;
    if (context !== meu) return;                // s'ha aturat mentre es preparava
    node = new AudioWorkletNode(meu, 'drone', { numberOfInputs: 0, outputChannelCount: [1] });
    node.onprocessorerror = () => falla(meu);
    node.connect(meu.destination);
    node.port.postMessage({ so: so(), volum: Volum.guany(ajustos.posicio), toca: true });
    meu.onstatechange = () => { if (meu === context && meu.state !== 'running') repren(); };
    pantallaEncesa();
  } catch (e) {
    console.error(e);
    if (context === meu) falla(meu);
  }
}

function atura() {
  if (!sonant) return;
  sonant = false;
  const vell = context;
  if (node) node.port.postMessage({ toca: false });
  context = node = null;
  setTimeout(() => vell?.close().catch(() => {}), 400);     // deixa acabar la fosa i la memòria intermèdia
  bloqueig?.release().catch(() => {});
  bloqueig = null;
  pinta();
}

function falla(meu) {
  if (meu !== context) return;
  atura();
  avisa(window.AudioWorkletNode
    ? "No s'ha pogut engegar el so. Torna a prémer «Toca»."
    : 'Aquest navegador és massa antic per fer sonar Purgatònic. Actualitza\'l i torna-ho a provar.');
}

/** Una trucada, l'alarma o canviar d'app poden aturar l'àudio: es reprèn en tornar a la pàgina. */
async function repren() {
  const meu = context;
  if (!sonant || !meu || document.visibilityState !== 'visible') return;
  if (meu.state !== 'running') {
    await Promise.race([meu.resume().catch(() => {}), new Promise((r) => setTimeout(r, 1000))]);
    if (meu === context && meu.state !== 'running') {
      atura();
      avisa('El mòbil ha aturat el so. Prem «Toca» per continuar.');
      return;
    }
  }
  pantallaEncesa();
}
document.addEventListener('visibilitychange', repren);

let bloqueig = null;
async function pantallaEncesa() {
  if (!navigator.wakeLock || (bloqueig && !bloqueig.released)) return;
  try {
    const nou = await navigator.wakeLock.request('screen');
    if (sonant) bloqueig = nou; else nou.release();
  } catch { /* estalvi de bateria: la pantalla es pot apagar */ }
}

// ----------------------------------------------------------------- pantalla

/** Canvia ajustos; si sona, el so canvia amb una fosa curta. */
function canvia(canvis) {
  Object.assign(ajustos, canvis);
  if (!esHabitual(ajustos.tipus)) ajustos.altre = ajustos.tipus;
  desa();
  node?.port.postMessage({ so: so() });
  pinta();
}

/** Triar una nota o un tipus d'acord el fa sonar de seguida, com a l'app. */
function tria(canvis) {
  canvia(canvis);
  toca();
}

function avisa(text) {
  $('avis').textContent = text;
  $('avis').hidden = !text;
}

const botons = [];
function boto(pare, text, triat, accio) {
  const b = document.createElement('button');
  b.textContent = text;
  b.onclick = accio;
  $(pare).append(b);
  if (triat) botons.push([b, triat]);
  return b;
}

for (const n of [false, true]) boto('afinacio', n ? 'NATURAL' : 'TEMPERADA', () => ajustos.natural === n, () => canvia({ natural: n }));
cataleg.notes.forEach((nom, i) => boto('notes', nom, () => ajustos.nota === i, () => tria({ nota: i })));
for (const [codi, nom] of SOLS) boto('sols', nom, () => ajustos.tipus === codi, () => tria({ tipus: codi }));
for (const [codi, nom] of HABITUALS) boto('tipus', nom, () => ajustos.tipus === codi, () => tria({ tipus: codi }));
const altre = boto('tipus', '', () => ajustos.tipus === ajustos.altre, () => tria({ tipus: ajustos.altre }));
boto('tipus', 'Més…', null, () => $('tots').showModal());
for (const codi of cataleg.tipus) boto('llista', cataleg.etiqueta(codi), () => ajustos.tipus === codi, () => { $('tots').close(); tria({ tipus: codi }); });
for (const la of [440, 441, 442]) boto('la', String(la), () => ajustos.la === la, () => canvia({ la }));
boto('amplitud', 'Estret · 1 octava', () => ajustos.amplitud === 'estret', () => canvia({ amplitud: 'estret' }));
boto('amplitud', 'Ample · 5 octaves', () => ajustos.amplitud === 'ampli', () => canvia({ amplitud: 'ampli' }));

function pinta() {
  const titol = cataleg.titol(ajustos.nota, ajustos.tipus);
  $('acord').textContent = titol;
  $('acord').classList.toggle('llarg', titol.length > 11);
  $('resum').textContent = `${ajustos.natural ? 'NATURAL' : 'TEMPERADA'} · La ${ajustos.la} Hz · ${ajustos.amplitud === 'ampli' ? 'Ample' : 'Estret'}`;
  $('estat').textContent = sonant ? 'SONANT' : 'ATURAT';
  document.body.classList.toggle('sonant', sonant);
  $('toca').textContent = sonant ? 'Atura' : 'Toca';
  altre.textContent = cataleg.nom(ajustos.altre);
  for (const [b, triat] of botons) b.setAttribute('aria-pressed', triat());
}

$('volum').value = Math.round(ajustos.posicio * 100);
$('volum').oninput = (e) => {
  ajustos.posicio = e.target.value / 100;
  desa();
  node?.port.postMessage({ volum: Volum.guany(ajustos.posicio) });
};
$('toca').onclick = () => (sonant ? atura() : toca());
function menu(obert) {
  $('menu').hidden = !obert;
  $('obre-menu').setAttribute('aria-expanded', obert);
}
$('obre-menu').onclick = (e) => { e.stopPropagation(); menu($('menu').hidden); };
document.addEventListener('click', () => menu(false));
document.addEventListener('keydown', (e) => { if (e.key === 'Escape') menu(false); });
$('obre-quant').onclick = () => $('quant').showModal();
$('obre-ajustos').onclick = () => $('ajustos').showModal();
for (const d of document.querySelectorAll('dialog')) {
  d.querySelector('.tanca').onclick = () => d.close();
  d.onclick = (e) => { if (e.target === d) d.close(); };
}
$('versio').textContent = `web de prova ${VERSIO}`;
pinta();

// Sense connexió: la pàgina es guarda al navegador la primera vegada que s'obre.
if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').catch(() => {});

'use strict';
// El que comparteixen tots els modes: ajustos, pestanyes, menús i diàlegs.
const VERSIO = '0.16';
const { Cataleg: cataleg, Volum } = PurgatonicNucli.cat.cellodrone.proves;
const $ = (id) => document.getElementById(id);

// ------------------------------------------------------------------ ajustos

const CLAU = 'purgatonic-ajustos';
const SOLS = [['nota', 'nota sola'], ['buit', 'quinta buida']];
const HABITUALS = [['M', 'major'], ['m', 'menor'], ['7', 'setena']];
const esHabitual = (codi) => [...SOLS, ...HABITUALS].some(([c]) => c === codi);

/** posicio, volAcords i volClic: les dels lliscadors de volum. altre: el tipus que ocupa el botó de l'esquerra de «Més…», l'últim que s'hi ha triat. */
const ajustos = {
  nota: 0, tipus: 'M', natural: false, la: 442, timbre: 'pur', posicio: 0.8, altre: 'dis',
  volAcords: Volum.posicio(0.6), volClic: Volum.posicio(0.6), pedalSeguent: '', pedalAnterior: '',
};
const esPosicio = (v) => typeof v === 'number' && v >= 0 && v <= 1;
const valids = {
  nota: (v) => Number.isInteger(v) && v >= 0 && v < 12,
  tipus: (v) => cataleg.tipus.includes(v),
  natural: (v) => typeof v === 'boolean',
  la: (v) => [440, 441, 442].includes(v),
  timbre: (v) => cataleg.sons.includes(v),
  altre: (v) => cataleg.tipus.includes(v) && !esHabitual(v),
  posicio: esPosicio,
  volAcords: esPosicio,
  volClic: esPosicio,
  pedalSeguent: (v) => typeof v === 'string',
  pedalAnterior: (v) => typeof v === 'string',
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

// --------------------------------------------------------------- pantalles

// Els noms i les definicions, com a l'app (Modes.kt). Una seqüència oberta és una pantalla a part: «sequencia» a Manual i «programada» a Programat.
const MODES = {
  lliure: ['Lliure', 'El so es manté sonant: una nota, una quinta o un acord.'],
  manual: ['Manual', "Prepares una seqüència d'acords i passes al següent quan vols, amb el pedal o tocant la pantalla."],
  programat: ['Programat', "Prepares una seqüència d'acords i l'app avança sola seguint el tempo i el compàs, amb el metrònom."],
};
let pantalla = 'lliure';

function mostra(quina) {
  // El drone continua sonant entre Lliure i Manual; una seqüència programada, només al seu mode.
  if (quina !== pantalla && (quina === 'programada' || sonant === 'sequencia')) atura();
  pantalla = quina;
  document.body.dataset.pantalla = quina;
  for (const p of document.querySelectorAll('.pantalla')) p.hidden = p.id !== quina;
  for (const el of document.querySelectorAll('[data-nomes]')) el.hidden = !el.dataset.nomes.split(' ').includes(quina);
  for (const b of $('modes').children) b.setAttribute('aria-current', b.value === quina ? 'page' : 'false');
  $('definicio').textContent = MODES[quina]?.[1] ?? '';
  if (quina === 'manual') pintaManuals();
  if (quina === 'programat') pintaProgramats();
  avisa('');
  scrollTo(0, 0);
}
for (const [id, [nom]] of Object.entries(MODES)) {
  const b = document.createElement('button');
  b.value = id;
  b.textContent = nom;
  b.onclick = () => mostra(id);
  $('modes').append(b);
}
// «Enrere» surt de la seqüència oberta i torna a la llista.
window.addEventListener('popstate', () => {
  if (pantalla === 'sequencia') mostra('manual');
  if (pantalla === 'programada') mostra('programat');
});

// ------------------------------------------------------------------- peces

/** Missatge a la franja de baix. Amb segons, s'esborra sol; sense, es queda fins al següent. */
let rellotge = 0;
function avisa(text, segons = 0) {
  clearTimeout(rellotge);
  for (const el of document.querySelectorAll('.avis')) {
    el.textContent = text;
    el.hidden = !text;
  }
  if (segons) rellotge = setTimeout(avisa, segons * 1000, '');
}

function omple(select, opcions) {
  select.replaceChildren(...opcions.map(([valor, text]) => new Option(text, valor)));
}

/** Selector que es veu com un botó amb el valor triat i desplega les opcions en tocar-lo. */
function desplegable(select, opcions, posa) {
  omple(select, opcions);
  select.onchange = () => posa(opcions[select.selectedIndex][0]);
}
// «Justa» en pantalla (Jordi, 31-12-2026); al codi i als fitxers desats es continua dient natural, com a l'app.
const AFINACIONS = [[false, 'Temperada'], [true, 'Justa']];
const SONS = cataleg.sons.map((codi) => [codi, cataleg.nomSo(codi)]);

function pregunta(text, siSi, boto = 'Esborra') {
  $('pregunta-text').textContent = text;
  $('pregunta-si').textContent = boto;
  $('pregunta-si').onclick = () => { $('pregunta').close(); siSi(); };
  $('pregunta').showModal();
}

/** Demana el nom d'una seqüència, nova o no. */
function demanaNom(titol, inicial, fet) {
  $('nova-titol').textContent = titol;
  $('nom-nova').value = inicial;
  $('dialeg-nova').querySelector('form').onsubmit = () => fet($('nom-nova').value.trim() || 'Seqüència sense nom');
  $('dialeg-nova').showModal();
}

/** La llista de seqüències de Manual o de Programat: una targeta per a cadascuna. */
function pintaTargetes(pare, totes, detall, obre) {
  $(`${pare}-buit`).hidden = totes.length > 0;
  $(pare).replaceChildren(...totes.map((s, i) => {
    const b = document.createElement('button');
    b.className = 'targeta';
    const nom = document.createElement('strong');
    nom.textContent = s.nom || 'Sense nom';
    const acords = document.createElement('span');
    acords.textContent = detall(s.acords);
    b.append(nom, acords);
    b.onclick = () => obre(i);
    return b;
  }));
}

/** Obre la pantalla d'una seqüència, amb el seu nom a dalt i «enrere» per tornar a la llista. */
function entra(quina, mode, nom) {
  history.pushState({ pantalla: quina }, '');
  mostra(quina);
  $('nom-sequencia').textContent = nom;
  $('mode-sequencia').textContent = MODES[mode][0];
}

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
  for (const b of d.querySelectorAll('.tanca')) b.onclick = () => d.close();
  // Tocar a fora tanca el diàleg, menys els que tenen un formulari: s'hi perdria la feina.
  if (!d.querySelector('form')) d.onclick = (e) => { if (e.target === d) d.close(); };
}
$('versio').textContent = `web de prova ${VERSIO}`;

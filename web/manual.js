'use strict';
// Mode Manual: una llista de seqüències i, en obrir-ne una, rajoles grans per passar d'un acord a l'altre.

let actual = null;                       // la seqüència oberta
let index = 0;                           // el seu lloc a la llista desada
let posicio = 0;                         // l'acord on som

function pintaManuals() {
  const totes = manuals.tot();
  $('manuals-buit').hidden = totes.length > 0;
  $('manuals').replaceChildren(...totes.map((s, i) => {
    const b = document.createElement('button');
    b.className = 'targeta';
    const nom = document.createElement('strong');
    nom.textContent = s.nom;
    const acords = document.createElement('span');
    acords.textContent = s.acords.map((a) => cataleg.nomSencer(a.nota, a.tipus)).join('  ·  ') || 'Sense acords';
    b.append(nom, acords);
    b.onclick = () => obreSequencia(i);
    return b;
  }));
}

/** La seqüència que s'obre passa a ser la primera de la llista (la darrera feta servir, a dalt). */
function obreSequencia(i) {
  const totes = manuals.tot();
  const [s] = totes.splice(i, 1);
  index = i === 0 || manuals.desa([s, ...totes]) ? 0 : i;
  actual = s;
  posicio = 0;
  // Si ja sonava alguna cosa, continua sonant amb el primer acord de la seqüència.
  if (s.acords.length) canvia(s.acords[0]);
  history.pushState({ sequencia: true }, '');
  mostra('sequencia');
  pintaRajoles();
}

function pintaRajoles() {
  $('nom-sequencia').textContent = actual.nom;
  $('sense-acords').hidden = actual.acords.length > 0;
  $('nota-pedal').hidden = !actual.acords.length;
  $('rajoles').replaceChildren(...actual.acords.map((a, i) => {
    const b = document.createElement('button');
    b.append(String(i + 1), document.createElement('br'), cataleg.nomSencer(a.nota, a.tipus));
    b.onclick = () => ves(i);
    return b;
  }));
  pintaSequencia();
}

function pintaSequencia() {
  if (!actual) return;
  const { acords } = actual;
  const n = acords.length;
  const nom = (a) => cataleg.nomSencer(a.nota, a.tipus);
  $('lloc').textContent = n ? `${posicio + 1} de ${n}` : '';
  [...$('rajoles').children].forEach((b, i) => b.setAttribute('aria-pressed', i === posicio));
  $('ara').textContent = n ? nom(acords[posicio]) : '—';
  $('despres').textContent = n > 1 ? `Següent: ${nom(acords[(posicio + 1) % n])}` : '';
  $('toca-sequencia').textContent = sonant ? 'Atura' : 'Toca';
  $('toca-sequencia').disabled = $('seguent').disabled = !n;
  $('anterior').disabled = n < 2;
}

function ves(i) {
  const n = actual.acords.length;
  if (!n) return;
  posicio = (i + n) % n;
  tria(actual.acords[posicio]);
  $('rajoles').children[posicio].scrollIntoView({ block: 'nearest' });
}

$('toca-sequencia').onclick = () => (sonant ? atura() : toca());
$('importa-manual').onclick = importa;
$('anterior').onclick = () => ves(posicio - 1);
$('seguent').onclick = () => ves(posicio + 1);
$('torna').onclick = () => history.back();
$('comparteix-manual').onclick = () => comparteix('manual', actual);

// ------------------------------------------------------------------- edició

let feina = null;                        // la còpia que s'edita, fins que es prem «Desa»
let editant = -1;                        // l'acord que es canvia, o -1 si se n'afegeix un

function edita() {
  feina = structuredClone(actual);
  $('nom-edicio').value = feina.nom;
  pintaEdicio();
  $('edicio').showModal();
}
$('edita').onclick = edita;

$('nova').onclick = () => {
  $('nom-nova').value = '';
  $('dialeg-nova').showModal();
};
$('dialeg-nova').querySelector('form').onsubmit = () => {
  const nom = $('nom-nova').value.trim() || 'Seqüència sense nom';
  if (!manuals.desa([{ nom, acords: [] }, ...manuals.tot()])) return;
  obreSequencia(0);
  edita();
};

function pintaEdicio() {
  const { acords } = feina;
  $('edicio-buida').hidden = acords.length > 0;
  $('afegeix-manual').disabled = acords.length >= LIMITS.acords;
  $('edicio-acords').replaceChildren(...acords.map((a, i) => {
    const fila = document.createElement('div');
    fila.className = 'fila-acord';
    const mou = (lloc) => { acords.splice(lloc, 0, ...acords.splice(i, 1)); pintaEdicio(); };
    const nom = cataleg.nomSencer(a.nota, a.tipus);
    const crea = (t, etiqueta, accio, actiu = true) => {
      const b = document.createElement('button');
      b.type = 'button';
      b.textContent = t;
      if (etiqueta) b.setAttribute('aria-label', etiqueta);
      b.disabled = !actiu;
      b.onclick = accio;
      fila.append(b);
    };
    crea(`${i + 1}. ${nom}`, '', () => triaAcord(i));
    crea('↑', `Puja ${nom}`, () => mou(i - 1), i > 0);
    crea('↓', `Baixa ${nom}`, () => mou(i + 1), i < acords.length - 1);
    crea('✕', `Treu ${nom}`, () => { acords.splice(i, 1); pintaEdicio(); });
    return fila;
  }));
}

function triaAcord(i) {
  editant = i;
  const inicial = feina.acords[i] ?? feina.acords.at(-1) ?? ajustos;
  $('acord-titol').textContent = i < 0 ? 'Afegeix un acord' : `Canvia l'acord ${i + 1}`;
  $('acord-nota').value = inicial.nota;
  $('acord-tipus').value = inicial.tipus;
  $('dialeg-acord').showModal();
}
omple($('acord-nota'), cataleg.notes.map((nom, i) => [i, nom]));
omple($('acord-tipus'), cataleg.tipus.map((codi) => [codi, cataleg.etiqueta(codi)]));
$('afegeix-manual').onclick = () => triaAcord(-1);
$('dialeg-acord').querySelector('form').onsubmit = () => {
  const acord = { nota: Number($('acord-nota').value), tipus: $('acord-tipus').value };
  if (editant < 0) feina.acords.push(acord); else feina.acords[editant] = acord;
  pintaEdicio();
};

$('edicio').querySelector('form').onsubmit = () => {
  feina.nom = $('nom-edicio').value.trim() || 'Seqüència sense nom';
  const totes = manuals.tot();
  totes[index] = feina;
  if (!manuals.desa(totes)) return;
  actual = feina;
  posicio = Math.min(posicio, Math.max(0, actual.acords.length - 1));
  if (actual.acords.length) canvia(actual.acords[posicio]);
  pintaRajoles();
};
$('esborra-manual').onclick = () => pregunta(`Vols esborrar «${actual.nom}»?`, () => {
  const totes = manuals.tot();
  totes.splice(index, 1);
  if (!manuals.desa(totes)) return;
  $('edicio').close();
  history.back();
});

// ------------------------------------------------------------------- pedal

/**
 * Un pedal de passar pàgines Bluetooth fa de teclat (fletxes, pàgina avall i amunt, espai, Enter) o de
 * roda de ratolí. Les tecles assignades a Ajustos manen sobre les habituals.
 */
const PEDAL = {
  ArrowRight: 1, ArrowDown: 1, PageDown: 1, Space: 1, Enter: 1, NumpadEnter: 1, MediaTrackNext: 1, End: 1,
  ArrowLeft: -1, ArrowUp: -1, PageUp: -1, MediaTrackPrevious: -1, Home: -1,
};
const tecla = (e) => e.code || (e.key === ' ' ? 'Space' : e.key);     // alguns teclats Bluetooth no diuen el codi
const sentit = (k) => (k === ajustos.pedalSeguent ? 1 : k === ajustos.pedalAnterior ? -1 : PEDAL[k]);
const escoltaPedal = () => pantalla === 'sequencia' && !document.querySelector('dialog[open]') && $('menu').hidden;

/** Qui es mou pels botons amb el tabulador els ha de poder prémer amb espai o Enter. */
let ambTabulador = false;
document.addEventListener('pointerdown', () => { ambTabulador = false; });

function pedal(d) {
  ves(posicio + d);
  avisa(d > 0 ? 'Pedal: següent' : 'Pedal: anterior', 4);
}

document.addEventListener('keydown', (e) => {
  const k = tecla(e);
  if (assignant) { assigna(e, k); return; }
  if (e.key === 'Tab') ambTabulador = true;
  const d = sentit(k);
  if (!d || !escoltaPedal() || e.ctrlKey || e.altKey || e.metaKey) return;
  if (ambTabulador && ['Space', 'Enter', 'NumpadEnter'].includes(k)) return;
  e.preventDefault();                    // que l'espai o la fletxa no premin cap botó ni moguin la pàgina
  if (!e.repeat) pedal(d);
}, true);
document.addEventListener('keyup', (e) => {
  if (assignant || (sentit(tecla(e)) && escoltaPedal() && !ambTabulador)) e.preventDefault();
}, true);

/** Pedals en mode ratolí: un pas per gest. Als ordinadors sense pantalla tàctil la roda mou la pàgina, com sempre. */
let ultimaRoda = 0;
document.addEventListener('wheel', (e) => {
  if (!escoltaPedal() || e.ctrlKey || !matchMedia('(any-pointer: coarse)').matches) return;
  const quant = Math.abs(e.deltaY) >= Math.abs(e.deltaX) ? e.deltaY : e.deltaX;
  if (!quant) return;
  e.preventDefault();
  if (e.timeStamp - ultimaRoda > 250) pedal(Math.sign(quant));
  ultimaRoda = e.timeStamp;
}, { passive: false });

/** «Prem el pedal per a Següent», després «…per a Anterior». */
let assignant = null;
function assigna(e, k) {
  if (e.key === 'Escape') return;        // tanca el diàleg
  e.preventDefault();
  if (e.repeat) return;
  if (assignant.includes(k)) { $('assigna-text').textContent = 'Aquest pedal ja és «Següent». Prem l\'altre per a «Anterior».'; return; }
  assignant.push(k);
  if (assignant.length < 2) { $('assigna-text').textContent = 'Fet. Ara prem el pedal que vols per a «Anterior».'; return; }
  [ajustos.pedalSeguent, ajustos.pedalAnterior] = assignant;
  desa();
  $('assigna').close();
  pintaPedal();
}
$('assigna-pedal').onclick = () => {
  assignant = [];
  $('assigna-text').textContent = 'Prem el pedal que vols per a «Següent».';
  $('assigna').showModal();
};
$('assigna').onclose = () => { assignant = null; };
$('pedal-habitual').onclick = () => {
  ajustos.pedalSeguent = ajustos.pedalAnterior = '';
  desa();
  pintaPedal();
};
function pintaPedal() {
  const propi = Boolean(ajustos.pedalSeguent || ajustos.pedalAnterior);
  $('pedal-ara').textContent = propi
    ? `Ara: Següent = ${ajustos.pedalSeguent} · Anterior = ${ajustos.pedalAnterior}`
    : 'Ara: tecles habituals (fletxes, pàgina avall i amunt, espai…)';
  $('pedal-habitual').hidden = !propi;
}
pintaPedal();

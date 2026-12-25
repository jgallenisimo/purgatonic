'use strict';
// Mode Programat: una seqüència amb durades que avança sola seguint el tempo i el compàs, amb metrònom.

let seq = null;                          // la seqüència oberta
let lloc = 0;                            // el seu lloc a la llista desada

const nomPas = (a) => (a.tipus === SILENCI ? SILENCI : cataleg.nomSencer(a.nota, a.tipus));

const pintaProgramats = () => pintaTargetes('programats', programats.tot(),
  (acords) => acords.map(nomPas).filter((nom, i, tots) => nom !== tots[i - 1]).join('  ·  ') || 'Només metrònom', obreProgramada);

/** La seqüència que s'obre passa a ser la primera de la llista, com a Manual. */
function obreProgramada(i) {
  const totes = programats.tot();
  [seq] = totes.splice(i, 1);
  lloc = i === 0 || programats.desa([seq, ...totes]) ? 0 : i;
  entra('programada', 'programat', seq.nom || 'Sense nom');
  pintaEditor();
}

/** Els canvis es desen sols: no hi ha cap botó «Desa». */
function canviat() {
  const totes = programats.tot();
  totes[lloc] = seq;
  programats.desa(totes);
  pintaTempo();
}

/** Una seqüència nova comença amb l'afinació i el La que fas servir a la resta de l'app. */
$('nova-programat').onclick = () => demanaNom('Seqüència nova', '', (nom) => {
  const totes = programats.tot();
  const s = programat({
    nom: nomLliure(nomNet(nom), totes.map((t) => t.nom)),
    mode: ajustos.natural ? 'natural' : 'temperat', a4: ajustos.la,
  });
  if (programats.desa([s, ...totes])) obreProgramada(0);
});

$('canvia-nom').onclick = () => demanaNom('Canvia el nom', seq.nom, (nom) => {
  seq.nom = nomLliure(nomNet(nom), programats.tot().filter((_, i) => i !== lloc).map((s) => s.nom));
  $('nom-sequencia').textContent = seq.nom;
  canviat();
});

$('esborra-programat').onclick = () => pregunta(`Vols esborrar «${seq.nom}»?`, () => {
  const totes = programats.tot();
  totes.splice(lloc, 1);
  if (programats.desa(totes)) history.back();
});

// Fins a la 0.11, el que s'editava sense desar es guardava a part. Si hi havia feina, passa a la llista.
try {
  const CLAU_VELLA = 'purgatonic-programat-esborrany';
  const vell = JSON.parse(localStorage.getItem(CLAU_VELLA));
  if (vell) {
    const s = programat(vell);
    const totes = programats.tot();
    const igual = (a, b) => JSON.stringify(a) === JSON.stringify(b);
    const exemple = [[2, 'm'], [7, 'm'], [9, '7'], [2, 'm']].map(([n, tipus]) => ({ nota: n, tipus, temps: 4 }));
    const buit = !s.nom.trim() && (!s.acords.length || igual(s.acords, exemple));
    if (!buit && !totes.some((t) => igual(t, s))) {
      s.nom = nomLliure(nomNet(s.nom) || 'Seqüència sense nom', totes.map((t) => t.nom));
      localStorage.setItem('purgatonic-programat', JSON.stringify([s, ...totes]));
    }
    localStorage.removeItem(CLAU_VELLA);
  }
} catch { /* sense emmagatzematge, o esborrany malmès */ }

// ------------------------------------------------------------------- editor

const camps = {
  compas: cataleg.compassos.map((c) => [c, c]),
  entrada: [0, 1, 2].map((n) => [n, `Entrada: ${n}`]),
  mode: AFINACIONS.map(([natural, nom]) => [natural ? 'natural' : 'temperat', nom]),
  a4: LAS.map((v) => [v, v]),
};
for (const camp in camps) desplegable($(`p-${camp}`), camps[camp], (valor) => { seq[camp] = valor; canviat(); });
desplegable($('p-timbre'), SONS, (timbre) => canvia({ timbre }));        // el tipus de so és de tota l'app, no de la seqüència
const INTERRUPTORS = { bucle: 'Bucle', clic: 'Clic' };
for (const camp in INTERRUPTORS) $(`p-${camp}`).onclick = () => { seq[camp] = !seq[camp]; pintaInterruptors(); canviat(); };
function pintaInterruptors() {
  for (const [camp, nom] of Object.entries(INTERRUPTORS)) {
    $(`p-${camp}`).textContent = seq[camp] ? `✓ ${nom}` : nom;
    $(`p-${camp}`).setAttribute('aria-pressed', seq[camp]);
  }
}

function pintaEditor() {
  for (const camp in camps) $(`p-${camp}`).value = seq[camp];
  $('p-timbre').value = ajustos.timbre;
  pintaInterruptors();
  pintaPassos();
}

/** Una targeta per acord: el nom (en tocar-lo es canvia), els temps que dura i ✕ per treure'l. */
function pintaPassos() {
  $('passos-buit').hidden = seq.acords.length > 0;
  $('passos').replaceChildren(...seq.acords.map((a, i) => {
    const fila = $('plantilla-pas').content.firstElementChild.cloneNode(true);
    const [nom, menys, temps, mes, treu] = fila.children;
    const nomAra = nomPas(a);
    nom.textContent = `${i + 1}. ${nomAra[0].toUpperCase()}${nomAra.slice(1)}`;
    nom.onclick = () => demanaAcord(`Canvia l'acord ${i + 1}`, a, true, (acord) => { Object.assign(a, acord); pintaPassos(); });
    const pintaTemps = () => {
      temps.textContent = a.temps;
      temps.setAttribute('aria-label', a.temps === 1 ? '1 temps' : `${a.temps} temps`);
      menys.disabled = a.temps < 2;
      mes.disabled = a.temps >= LIMITS.temps;
    };
    menys.onclick = () => { a.temps--; pintaTemps(); canviat(); };
    mes.onclick = () => { a.temps++; pintaTemps(); canviat(); };
    treu.setAttribute('aria-label', `Treu l'acord ${i + 1}`);
    treu.onclick = () => { seq.acords.splice(i, 1); pintaPassos(); };
    pintaTemps();
    return fila;
  }));
  canviat();
}
$('afegeix-programat').onclick = () => {
  if (seq.acords.length >= LIMITS.acords) { avisa(`El màxim són ${LIMITS.acords} acords.`, 4); return; }
  seq.acords.push(seq.acords.length ? { ...seq.acords.at(-1) } : { nota: 0, tipus: 'M', temps: cataleg.temps(seq.compas) });
  pintaPassos();
};

// -------------------------------------------------------------------- tocar

const volums = () => ({ acords: Volum.guany(ajustos.volAcords), clic: Volum.guany(ajustos.volClic) });

function pintaTempo() {
  $('tempo').textContent = `${seq.compas.endsWith('/8') ? '♪' : '♩'} = ${seq.tempo}`;
}
for (const b of $('tempos').querySelectorAll('button')) b.onclick = () => {
  seq.tempo = entre(seq.tempo + Number(b.value), TEMPO.min, TEMPO.max);
  canviat();
  if (sonant === 'sequencia') envia({ tempo: seq.tempo });      // s'aplica de seguida, també mentre sona
};
for (const [id, clau] of [['vol-acords', 'volAcords'], ['vol-clic', 'volClic']]) {
  $(id).value = Math.round(ajustos[clau] * 100);
  $(id).oninput = (e) => {
    ajustos[clau] = e.target.value / 100;
    desa();
    if (sonant === 'sequencia') envia({ volums: volums() });
  };
}

/** Què sona i on som: només es veu mentre toca. */
function pintaAra(que, on) {
  $('ara-programat').hidden = !que && !on;
  $('acord-ara').textContent = que;
  $('acord-ara').classList.toggle('llarg', que.length > 22);
  $('batec').textContent = on;
}

function engegaSequencia(nomesMetronom) {
  const acords = nomesMetronom ? [] : seq.acords;
  const files = [...$('passos').children];
  const marca = (pas) => files.forEach((f, i) => {
    const ara = i === pas;
    if (ara && !f.classList.contains('ara')) f.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
    f.classList.toggle('ara', ara);
  });
  const [visible, amagat] = nomesMetronom ? ['metronom', 'tocar'] : ['tocar', 'metronom'];
  engega('sequencia', () => ({
    sequencia: { ...seq, acords, timbre: ajustos.timbre, clic: nomesMetronom || seq.clic || !acords.length },
    tempo: seq.tempo, volums: volums(),
  }), (m) => {
    if (m.final) { atura(); return; }
    const on = `Compàs ${m.compas} · temps ${m.temps}`;
    if (m.entrada) pintaAra(`Entrada: ${m.temps}`, ' ');
    else if (acords.length) pintaAra(m.pas >= 0 ? nomPas(acords[m.pas]) : '', on);
    else pintaAra(`Temps ${m.temps}`, `Compàs ${m.compas}`);
    marca(m.pas);
  }, () => {
    $('editor').disabled = false;
    $('tocar').textContent = 'Tocar';
    $('metronom').textContent = 'Metrònom';
    $(amagat).hidden = false;
    pintaAra('', '');
    marca(-1);
  });
  // Un sol botó «Atura»: l'altre s'amaga mentre sona, i l'editor queda bloquejat.
  $('editor').disabled = true;
  $(visible).textContent = 'Atura';
  $(amagat).hidden = true;
  pintaAra(' ', ' ');
}
$('tocar').onclick = () => (sonant ? atura() : engegaSequencia(false));
$('metronom').onclick = () => (sonant ? atura() : engegaSequencia(true));

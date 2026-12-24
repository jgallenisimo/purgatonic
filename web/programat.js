'use strict';
// Mode Programat: una seqüència amb durades que avança sola seguint el tempo i el compàs, amb metrònom.

/** Una seqüència nova comença amb l'afinació, el La i l'amplitud que fas servir a la resta de l'app. */
const nova = (acords = []) => programat({
  mode: ajustos.natural ? 'natural' : 'temperat', a4: ajustos.la, amplitud: ajustos.amplitud, acords,
});
const EXEMPLE = [[2, 'm'], [7, 'm'], [9, '7'], [2, 'm']].map(([n, tipus]) => ({ nota: n, tipus, temps: 4 }));

// El que s'està editant es guarda sempre, perquè no es perdi si el mòbil tanca la pàgina.
const ESBORRANY = 'purgatonic-programat-esborrany';
let seq = null;
try { const e = JSON.parse(localStorage.getItem(ESBORRANY)); if (e) seq = programat(e); } catch { /* cap esborrany */ }
seq ??= programats.tot()[0] ?? nova(EXEMPLE);

function canviat() {
  try { localStorage.setItem(ESBORRANY, JSON.stringify(seq)); } catch { /* sense emmagatzematge */ }
  const desada = programats.tot().some((s) => s.nom === seq.nom);
  $('titol-programat').textContent = !seq.nom.trim() ? 'Seqüència nova (sense desar)' : desada ? seq.nom : `${seq.nom} (sense desar)`;
  pintaTempo();
}

function obreProgramada(s) {
  if (sonant === 'sequencia') atura();
  seq = s;
  pintaEditor();
}

// ------------------------------------------------------------------- editor

const camps = {
  compas: cataleg.compassos.map((c) => [c, c]),
  entrada: [0, 1, 2].map((n) => [n, n]),
  mode: [['temperat', 'TEMPERADA'], ['natural', 'NATURAL']],
  a4: LAS.map((v) => [v, `${v} Hz`]),
  amplitud: [['ampli', 'Ample · 5 octaves'], ['estret', 'Estret · 1 octava']],
};
for (const [camp, opcions] of Object.entries(camps)) {
  omple($(`p-${camp}`), opcions);
  $(`p-${camp}`).onchange = (e) => { seq[camp] = typeof opcions[0][0] === 'number' ? Number(e.target.value) : e.target.value; canviat(); };
}
for (const camp of ['bucle', 'clic']) $(`p-${camp}`).onchange = (e) => { seq[camp] = e.target.checked; canviat(); };
$('p-nom').oninput = (e) => { seq.nom = e.target.value; canviat(); };

function pintaEditor() {
  $('p-nom').value = seq.nom;
  for (const camp in camps) $(`p-${camp}`).value = seq[camp];
  for (const camp of ['bucle', 'clic']) $(`p-${camp}`).checked = seq[camp];
  $('obre-programat').textContent = `Obre (${programats.tot().length})`;
  pintaPassos();
}

/** Una fila per acord: nota i tipus; a sota, durada en temps i botó per treure'l. */
function pintaPassos() {
  $('passos-buit').hidden = seq.acords.length > 0;
  $('passos').replaceChildren(...seq.acords.map((a, i) => {
    const fila = $('plantilla-pas').content.firstElementChild.cloneNode(true);
    const [numero, selNota, selTipus, menys, temps, mes, treu] = fila.children;
    const pintaTemps = () => { temps.textContent = `${a.temps} temps`; menys.disabled = a.temps < 2; mes.disabled = a.temps >= LIMITS.temps; };
    numero.textContent = `${i + 1}.`;
    omple(selNota, cataleg.notes.map((nom, n) => [n, nom]));
    omple(selTipus, [...cataleg.tipus.map((codi) => [codi, cataleg.etiqueta(codi)]), [SILENCI, SILENCI]]);
    const pintaNota = () => selNota.classList.toggle('invisible', a.tipus === SILENCI);
    selNota.value = a.nota;
    selTipus.value = a.tipus;
    selNota.onchange = () => { a.nota = Number(selNota.value); canviat(); };
    selTipus.onchange = () => { a.tipus = selTipus.value; pintaNota(); canviat(); };
    menys.onclick = () => { a.temps--; pintaTemps(); canviat(); };
    mes.onclick = () => { a.temps++; pintaTemps(); canviat(); };
    treu.onclick = () => { seq.acords.splice(i, 1); pintaPassos(); };
    pintaTemps();
    pintaNota();
    return fila;
  }));
  canviat();
}
$('afegeix-programat').onclick = () => {
  if (seq.acords.length >= LIMITS.acords) { avisa(`El màxim són ${LIMITS.acords} acords.`, 4); return; }
  seq.acords.push(seq.acords.length ? { ...seq.acords.at(-1) } : { nota: 0, tipus: 'M', temps: cataleg.temps(seq.compas) });
  pintaPassos();
};

// ------------------------------------------------------------------ fitxers

$('nou-programat').onclick = () => obreProgramada(nova());
$('obre-programat').onclick = () => {
  const totes = programats.tot();
  $('obre-buit').hidden = totes.length > 0;
  $('obre-llista').replaceChildren(...totes.map((s) => {
    const b = document.createElement('button');
    b.textContent = `${s.nom}  ·  ${s.compas}, ${s.acords.length === 1 ? '1 acord' : `${s.acords.length} acords`}, ${s.tempo}`;
    b.onclick = () => { $('dialeg-obre').close(); obreProgramada(s); };
    return b;
  }));
  $('dialeg-obre').showModal();
};
$('importa-programat').onclick = () => { $('dialeg-obre').close(); importa(); };

/** Sense nom no es pot desar ni compartir. */
function teNom(per) {
  seq.nom = seq.nom.trim();
  if (!seq.nom) { avisa(`Posa-li un nom abans de ${per}.`, 5); $('p-nom').focus(); }
  return Boolean(seq.nom);
}
$('desa-programat').onclick = () => {
  if (!teNom('desar-la')) return;
  const totes = [...programats.tot().filter((s) => s.nom !== seq.nom), seq].sort((a, b) => a.nom.localeCompare(b.nom, 'ca'));
  if (!programats.desa(totes)) return;
  pintaEditor();
  avisa(`Desada: ${seq.nom}`, 4);
};
$('comparteix-programat').onclick = () => { if (teNom('compartir-la')) comparteix('programat', seq); };
$('esborra-programat').onclick = () => {
  const totes = programats.tot();
  if (!totes.some((s) => s.nom === seq.nom)) { avisa('Aquesta seqüència no està desada.', 4); return; }
  pregunta(`Vols esborrar «${seq.nom}»?`, () => {
    const queden = totes.filter((s) => s.nom !== seq.nom);
    if (programats.desa(queden)) obreProgramada(queden[0] ?? nova());
  });
};

// -------------------------------------------------------------------- tocar

const ESPERA = 'Prem «Tocar» o «Metrònom»';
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

function engegaSequencia(nomesMetronom) {
  const acords = nomesMetronom ? [] : seq.acords;
  const files = [...$('passos').children];
  const marca = (pas) => files.forEach((f, i) => {
    const ara = i === pas;
    if (ara && !f.classList.contains('ara')) f.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
    f.classList.toggle('ara', ara);
  });
  const [visible, amagat] = nomesMetronom ? ['metronom', 'tocar'] : ['tocar', 'metronom'];
  let final = false;
  engega('sequencia', () => ({
    sequencia: { ...seq, acords, clic: nomesMetronom || seq.clic || !acords.length },
    tempo: seq.tempo, volums: volums(),
  }), (m) => {
    if (m.final) { final = true; atura(); return; }
    const acord = acords[m.pas];
    $('batec').textContent = m.entrada ? `Entrada: ${m.temps}` : `Compàs ${m.compas} · temps ${m.temps}`;
    $('acord-ara').textContent = !acord ? '' : acord.tipus === SILENCI ? SILENCI : cataleg.nomSencer(acord.nota, acord.tipus);
    marca(m.pas);
  }, () => {
    $('editor').disabled = false;
    $('tocar').textContent = 'Tocar';
    $('metronom').textContent = 'Metrònom';
    $(amagat).hidden = false;
    $('batec').textContent = final ? 'Final' : ESPERA;
    $('acord-ara').textContent = '';
    marca(-1);
  });
  // Un sol botó «Atura»: l'altre s'amaga mentre sona, i l'editor queda bloquejat.
  $('editor').disabled = true;
  $(visible).textContent = 'Atura';
  $(amagat).hidden = true;
  $('batec').textContent = '…';
}
$('tocar').onclick = () => (sonant ? atura() : engegaSequencia(false));
$('metronom').onclick = () => (sonant ? atura() : engegaSequencia(true));
$('batec').textContent = ESPERA;
pintaEditor();

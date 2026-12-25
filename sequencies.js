'use strict';
// Les seqüències dels modes Manual i Programat: desar-les, i compartir-les amb els mateixos fitxers que l'app Android.

const SILENCI = 'silenci';
const TEMPO = { min: 20, max: 300 };
const LAS = [440, 441, 442];
// Límits dels fitxers que arriben de fora: les mateixes xifres que l'app (Imports.kt).
const LIMITS = { octets: 256 * 1024, acords: 200, temps: 999, nom: 80 };
const enter = (v, sino) => (Number.isFinite(Number(v)) && v !== null && v !== '' ? Math.trunc(Number(v)) : sino);
const entre = (v, min, max) => Math.min(max, Math.max(min, v));
const nota = (v) => entre(enter(v, 0), 0, 11);
const text = (v) => (typeof v === 'string' ? v : '');
const llista = (v) => (Array.isArray(v) ? v.filter((x) => x && typeof x === 'object') : []);

/** Manual: { nom, acords: [{ nota, tipus }] }. Els tipus que no coneixem es treuen. */
function manual(j) {
  return {
    nom: text(j.nom),
    acords: llista(j.acords).filter((a) => cataleg.tipus.includes(a.tipus)).map((a) => ({ nota: nota(a.nota), tipus: a.tipus })),
  };
}

/** Programat. Els camps que falten prenen els valors de l'app, i els tipus que no coneixem són silencis. */
function programat(j) {
  return {
    nom: text(j.nom),
    compas: cataleg.compassos.includes(j.compas) ? j.compas : '4/4',
    tempo: entre(enter(j.tempo, 80), TEMPO.min, TEMPO.max),
    entrada: entre(enter(j.entrada, 1), 0, 2),
    bucle: j.bucle !== false,
    clic: j.clic !== false,
    mode: j.mode === 'natural' ? 'natural' : 'temperat',
    a4: LAS.includes(j.a4) ? j.a4 : 440,
    amplitud: 'ampli',                  // ja no es tria: s'hi posa perquè les versions anteriors puguin llegir el fitxer
    acords: llista(j.acords).map((a) => ({
      nota: nota(a.nota),
      tipus: cataleg.tipus.includes(a.tipus) ? a.tipus : SILENCI,
      temps: entre(enter(a.temps, 4), 1, LIMITS.temps),
    })),
  };
}

// ------------------------------------------------------------------- desar

/** Una llista de seqüències desada al navegador. */
function magatzem(clau, llegeix) {
  return {
    tot() {
      try { return llista(JSON.parse(localStorage.getItem(clau))).map(llegeix); } catch { return []; }
    },
    desa(totes) {
      try {
        localStorage.setItem(clau, JSON.stringify(totes));
        navigator.storage?.persist?.().catch(() => {});      // que el navegador no les esborri per fer lloc
        return true;
      } catch {
        avisa('Aquest navegador no deixa desar les seqüències. Prova-ho fora de la navegació privada.');
        return false;
      }
    },
  };
}
const manuals = magatzem('purgatonic-manual', manual);
const programats = magatzem('purgatonic-programat', programat);

/** «Nom», o «Nom (2)», «Nom (3)»… si ja n'hi ha una amb aquest nom. */
function nomLliure(nom, existents) {
  let lliure = nom;
  for (let i = 2; existents.includes(lliure); i++) lliure = `${nom} (${i})`;
  return lliure;
}

// --------------------------------------------------------------- compartir

// «voluntari» era el nom antic del mode Manual: l'app el manté al fitxer, i aquí també.
const FORMATS = { manual: 'purgatonic-voluntari', programat: 'cellodrone-acompanyament' };

const codifica = (mode, s) => JSON.stringify({ ...s, format: FORMATS[mode], versio: 1 }, null, 1);

/** { mode, seq }, o null si el text no és una seqüència de Purgatònic. */
function descodifica(contingut) {
  let j;
  try { j = JSON.parse(contingut.replace(/^\uFEFF/, '')); } catch { return null; }
  if (!Array.isArray(j?.acords)) return null;
  if (j.format === FORMATS.manual) return { mode: 'manual', seq: manual(j) };
  if (j.format === FORMATS.programat) return { mode: 'programat', seq: programat(j) };
  return null;
}

const nomFitxer = (nom) => `${nom.trim().replace(/[^\p{L}\p{N} ._-]/gu, '').replaceAll(' ', '_').slice(0, 60) || 'sequencia'}.json`;

/** Obre el menú de compartir del mòbil. Si no accepta aquests fitxers (Chrome, per exemple), el baixa. */
async function comparteix(mode, s) {
  const fitxer = new File([codifica(mode, s)], nomFitxer(s.nom), { type: 'application/json' });
  if (navigator.canShare?.({ files: [fitxer] })) {
    try { await navigator.share({ files: [fitxer] }); return; } catch (e) { if (e.name === 'AbortError') return; }
  }
  const a = document.createElement('a');
  a.href = URL.createObjectURL(fitxer);
  a.download = fitxer.name;
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 60000);
  avisa(`S'ha baixat «${fitxer.name}». Envia aquest fitxer a qui vulguis: s'obre a l'app i a la web.`, 10);
}

/** Nom d'un fitxer importat: una sola línia, sense caràcters invisibles i no gaire llarg. */
const nomNet = (nom) => nom.replace(/[\s\p{Cc}\p{Cf}\p{Zl}\p{Zp}]+/gu, ' ').trim().slice(0, LIMITS.nom).trim();

/** Tria un fitxer, pregunta, desa la seqüència que hi ha i va al seu mode, sigui quina sigui la pantalla on som. */
$('fitxer').onchange = async () => {
  const [fitxer] = $('fitxer').files;
  $('fitxer').value = '';                  // perquè es pugui tornar a triar el mateix
  if (!fitxer) return;
  if (fitxer.size > LIMITS.octets) { avisa('Aquest fitxer és massa gran per ser una seqüència.', 6); return; }
  const llegit = descodifica(await fitxer.text().catch(() => ''));
  if (!llegit) { avisa('Aquest fitxer no és una seqüència de Purgatònic.', 6); return; }
  const { mode, seq } = llegit;
  const quants = seq.acords.length;
  if (quants > LIMITS.acords) { avisa(`Aquesta seqüència té massa acords (${quants}). El màxim és ${LIMITS.acords}.`, 6); return; }
  seq.nom = nomNet(seq.nom) || 'Importada';
  pregunta(`Vols importar «${seq.nom}»? ${quants === 1 ? '1 acord' : `${quants} acords`}, mode ${MODES[mode][0]}.`, () => {
    const desades = mode === 'manual' ? manuals : programats;
    const totes = desades.tot();
    seq.nom = nomLliure(seq.nom, totes.map((s) => s.nom));
    if (!desades.desa([seq, ...totes])) return;
    if (mode === 'manual') { mostra('manual'); obreSequencia(0); } else { mostra('programat'); }
    avisa(`Importada i desada: ${seq.nom}`, 5);
  }, 'Importa');
};
$('importa').onclick = () => $('fitxer').click();
$('comparteix').onclick = () => (pantalla === 'sequencia' ? comparteix('manual', actual) : comparteix('programat', seq));

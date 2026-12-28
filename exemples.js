'use strict';
// Seqüències d'exemple dels modes Manual i Programat, les mateixes que porta l'app (Examples.kt): canvieu-les als dos llocs.
// S'afegeixen una sola vegada, al final de les llistes. Si se n'esborra una, no torna.

/** Per afegir-ne més endavant, apugeu aquest número: només s'afegeixen les que en porten un de més gran que el ja instal·lat. */
const VERSIO_EXEMPLES = 3;

const passos = (...llista) => llista.map(([n, tipus, temps]) => ({ nota: n, tipus, temps }));

// Acords trets de les partitures. Les inversions i les notes pedal no es poden fer: sona l'acord en estat fonamental.
const EXEMPLES = [
  { des: 1, nom: 'Bach · Preludi de la Suite 1', compas: '4/4', tempo: 66,
    acords: passos([7, 'M', 4], [0, 'M', 4], [2, '7', 4], [7, 'M', 4]) },
  // És en 6/4, que no hi és: es fa amb 6/8, comptant negres.
  { des: 1, nom: 'Saint-Saëns · El cigne', compas: '6/8', tempo: 60,
    acords: passos([7, 'M', 6], [7, 'M', 6], [9, 'm7', 6], [9, 'm7', 3], [2, '7', 3], [7, 'M', 6], [7, 'M', 6],
      [10, 'dis7', 3], [6, '7', 3], [11, 'm', 6]) },
];

// El cigne fins a la web 0.14. Jordi el va escurçar als 7 primers acords: es canvia només a qui no l'hagi tocat.
const CIGNE_LLARG = [...EXEMPLES[1].acords.slice(0, -1), ...passos([11, 'm', 3], [6, '7', 3], [11, 'm', 6])];

/** Per al mode Manual: els acords en ordre, sense repetir el mateix dues vegades seguides. */
const senseRepetir = (acords) => acords.filter((a, i) => i === 0 || a.nota !== acords[i - 1].nota || a.tipus !== acords[i - 1].tipus);

(function installa() {
  const CLAU_EXEMPLES = 'purgatonic-exemples';
  try {
    const fetes = Number(localStorage.getItem(CLAU_EXEMPLES)) || 0;
    if (fetes >= VERSIO_EXEMPLES) return;
    const noves = EXEMPLES.filter((e) => e.des > fetes);
    if (fetes === 2) {
      const { nom, acords, compas, tempo } = EXEMPLES[1];
      const escurca = (clau, desades, vells, nous) => localStorage.setItem(clau, JSON.stringify(
        desades.map((s) => (s.nom === nom && (s.tempo ?? tempo) === tempo && (s.compas ?? compas) === compas
          && JSON.stringify(s.acords) === JSON.stringify(vells) ? { ...s, acords: nous } : s))));
      const curts = (llista) => manual({ acords: senseRepetir(llista) }).acords;
      escurca('purgatonic-manual', manuals.tot(), curts(CIGNE_LLARG), curts(acords));
      escurca('purgatonic-programat', programats.tot(), CIGNE_LLARG, acords);
    }
    const afegeix = (clau, desades, llegeix) => localStorage.setItem(clau, JSON.stringify(
      [...desades, ...noves.filter((e) => !desades.some((s) => s.nom === e.nom)).map(llegeix)]));
    afegeix('purgatonic-manual', manuals.tot(), (e) => manual({ nom: e.nom, acords: senseRepetir(e.acords) }));
    // Amb l'afinació i el La que ja es fan servir.
    afegeix('purgatonic-programat', programats.tot(), (e) => programat({
      ...e, mode: ajustos.natural ? 'natural' : 'temperat', a4: ajustos.la,
    }));
    localStorage.setItem(CLAU_EXEMPLES, VERSIO_EXEMPLES);
  } catch { /* sense emmagatzematge: sense exemples */ }
})();

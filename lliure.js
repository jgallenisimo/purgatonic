'use strict';
// Mode Lliure: una nota, una quinta o un acord que es manté. Manual fa sonar el mateix drone.

const so = () => ({ nota: ajustos.nota, tipus: ajustos.tipus, natural: ajustos.natural, la: ajustos.la, amplitud: ajustos.amplitud });

function toca() {
  engega('drone', () => ({ so: so(), volum: Volum.guany(ajustos.posicio) }), () => {}, pinta);
  pinta();
}

/** Canvia ajustos; si sona, el so canvia amb una fosa curta. */
function canvia(canvis) {
  Object.assign(ajustos, canvis);
  if (!esHabitual(ajustos.tipus)) ajustos.altre = ajustos.tipus;
  desa();
  if (sonant === 'drone') envia({ so: so() });
  pinta();
}

/** Triar una nota o un tipus d'acord el fa sonar de seguida, com a l'app. */
function tria(canvis) {
  canvia(canvis);
  toca();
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

for (const pare of ['afinacio', 'afinacio-manual']) for (const n of [false, true]) boto(pare, n ? 'NATURAL' : 'TEMPERADA', () => ajustos.natural === n, () => canvia({ natural: n }));
cataleg.notes.forEach((nom, i) => boto('notes', nom, () => ajustos.nota === i, () => tria({ nota: i })));
for (const [codi, nom] of SOLS) boto('sols', nom, () => ajustos.tipus === codi, () => tria({ tipus: codi }));
for (const [codi, nom] of HABITUALS) boto('tipus', nom, () => ajustos.tipus === codi, () => tria({ tipus: codi }));
const altre = boto('tipus', '', () => ajustos.tipus === ajustos.altre, () => tria({ tipus: ajustos.altre }));
boto('tipus', 'Més…', null, () => $('tots').showModal());
for (const codi of cataleg.tipus) boto('llista', cataleg.etiqueta(codi), () => ajustos.tipus === codi, () => { $('tots').close(); tria({ tipus: codi }); });
for (const pare of ['la', 'la-manual']) for (const la of [440, 441, 442]) boto(pare, String(la), () => ajustos.la === la, () => canvia({ la }));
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
  pintaSequencia();
}

$('volum').value = Math.round(ajustos.posicio * 100);
$('volum').oninput = (e) => {
  ajustos.posicio = e.target.value / 100;
  desa();
  if (sonant === 'drone') envia({ volum: Volum.guany(ajustos.posicio) });
};
$('toca').onclick = () => (sonant ? atura() : toca());

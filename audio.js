'use strict';
// La sortida d'àudio. En cada moment només sona una cosa: el drone (Lliure i Manual) o una seqüència (Programat).

let context = null;
let node = null;
let sonant = null;                       // null, 'drone' o 'sequencia'
let enParar = () => {};
let bloqueig = null;

/**
 * Cada «Toca» obre una sortida d'àudio nova. Així, si s'ha connectat o desconnectat un altaveu
 * Bluetooth, n'hi ha prou d'aturar i tornar a tocar perquè el so s'hi adapti.
 * quin: el processador de so.js. ordres(): el primer missatge. enMissatge(dades): el que en torna.
 * parat(): es crida quan deixa de sonar, sigui quin sigui el motiu.
 */
async function engega(quin, ordres, enMissatge, parat) {
  if (sonant) return;
  sonant = quin;
  enParar = parat;
  avisa('');
  // A l'iPhone, «playback» fa que soni encara que l'interruptor de silenci estigui posat.
  try { if (navigator.audioSession) navigator.audioSession.type = 'playback'; } catch { /* no compatible */ }
  let meu = null;
  try {
    meu = context = new AudioContext({ latencyHint: 'playback' });
    const engegat = meu.resume();               // dins del mateix toc: Safari ho exigeix
    await meu.audioWorklet.addModule('so.js');
    await engegat;
    if (context !== meu) return;                // s'ha aturat mentre es preparava
    node = new AudioWorkletNode(meu, quin, { numberOfInputs: 0, outputChannelCount: [2] });
    node.onprocessorerror = () => falla(meu);
    // El que arriba del fil d'àudio encara s'ha de sentir: amb Bluetooth pot trigar unes dècimes.
    node.port.onmessage = ({ data }) => setTimeout(() => { if (meu === context) enMissatge(data); }, (meu.outputLatency || 0) * 1000);
    node.connect(meu.destination);
    node.port.postMessage({ ...ordres(), toca: true });
    meu.onstatechange = () => { if (meu === context && meu.state !== 'running') repren(); };
    pantallaEncesa();
  } catch (e) {
    console.error(e);
    if (context === meu) falla(meu);
  }
}

/** Envia ordres al que sona; si no sona res, no fa res. */
const envia = (ordres) => node?.port.postMessage(ordres);

function atura() {
  if (!sonant) return;
  sonant = null;
  const vell = context;
  envia({ toca: false });
  context = node = null;
  setTimeout(() => vell?.close().catch(() => {}), 1800);    // deixa acabar la fosa (1,2 s) i la memòria intermèdia
  bloqueig?.release().catch(() => {});
  bloqueig = null;
  enParar();
}

function falla(meu) {
  if (meu !== context) return;
  atura();
  avisa(window.AudioWorkletNode
    ? "No s'ha pogut engegar el so. Torna-ho a provar."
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
      avisa('El mòbil ha aturat el so. Torna a engegar-lo per continuar.');
      return;
    }
  }
  pantallaEncesa();
}
document.addEventListener('visibilitychange', repren);

async function pantallaEncesa() {
  if (!navigator.wakeLock || (bloqueig && !bloqueig.released)) return;
  try {
    const nou = await navigator.wakeLock.request('screen');
    if (sonant) bloqueig = nou; else nou.release();
  } catch { /* estalvi de bateria: la pantalla es pot apagar */ }
}

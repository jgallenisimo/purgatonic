// Fil d'àudio: el so el calcula el nucli comú (nucli/), el mateix codi que l'app Android.
import './nucli.js';

const { DroneWeb, SequenciaWeb } = globalThis.PurgatonicNucli.cat.cellodrone.proves;

/** Calcula el bloc següent i el copia a la sortida, en estèreo. */
function omple(font, [esquerra, dreta]) {
  const mostres = esquerra.length;
  font.bloc(mostres);
  const e = font.esquerra, d = font.dreta;
  for (let i = 0; i < mostres; i++) { esquerra[i] = e[i]; dreta[i] = d[i]; }
}

class Drone extends AudioWorkletProcessor {
  constructor() {
    super();
    this.drone = new DroneWeb(sampleRate);
    this.viu = true;
    this.port.onmessage = ({ data }) => {
      if (data.so) this.drone.so(data.so.nota, data.so.tipus, data.so.natural, data.so.la, data.so.timbre);
      if (data.volum !== undefined) this.drone.volum(data.volum);
      if (data.toca === true) this.drone.toca();
      if (data.toca === false) { this.drone.atura(); this.viu = false; }
    };
  }

  process(_, [canals]) {
    omple(this.drone, canals);
    return this.viu || !this.drone.callat;      // en aturar, viu fins que acaba la fosa
  }
}

registerProcessor('drone', Drone);

/** Mode Programat. A cada temps diu a la pantalla on som. */
class Sequencia extends AudioWorkletProcessor {
  constructor() {
    super();
    this.batec = -1;
    this.port.onmessage = ({ data }) => {
      if (data.sequencia) {
        const s = data.sequencia;
        this.seq = new SequenciaWeb(sampleRate, s.mode === 'natural', s.a4, s.timbre, s.compas, s.entrada, s.bucle, s.clic);
        for (const a of s.acords) this.seq.afegeix(a.nota, a.tipus === 'silenci' ? null : a.tipus, a.temps);
      }
      if (data.tempo) this.seq.tempo(data.tempo);
      if (data.volums) this.seq.volums(data.volums.acords, data.volums.clic);
      if (data.toca === false) this.seq.atura();
    };
  }

  process(_, [canals]) {
    if (!this.seq) return true;
    omple(this.seq, canals);
    if (this.seq.acabat) { this.port.postMessage({ final: true }); return false; }
    if (this.seq.batec !== this.batec) {
      this.batec = this.seq.batec;
      this.port.postMessage({ entrada: this.seq.aEntrada, compas: this.seq.numCompas, temps: this.seq.numTemps, pas: this.seq.pas });
    }
    return true;
  }
}

registerProcessor('sequencia', Sequencia);

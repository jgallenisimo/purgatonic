// Fil d'àudio: el so el calcula el nucli comú (nucli/), el mateix codi que l'app Android.
import './nucli.js';

const { DroneWeb } = globalThis.PurgatonicNucli.cat.cellodrone.proves;

class Drone extends AudioWorkletProcessor {
  constructor() {
    super();
    this.drone = new DroneWeb(sampleRate);
    this.viu = true;
    this.port.onmessage = ({ data }) => {
      if (data.so) this.drone.so(data.so.nota, data.so.tipus, data.so.natural, data.so.la, data.so.amplitud);
      if (data.volum !== undefined) this.drone.volum(data.volum);
      if (data.toca === true) this.drone.toca();
      if (data.toca === false) { this.drone.atura(); this.viu = false; }
    };
  }

  process(_, [canals]) {
    const mostres = canals[0].length;
    const bloc = this.drone.bloc(mostres);
    for (const canal of canals) for (let i = 0; i < mostres; i++) canal[i] = bloc[i];
    return this.viu || !this.drone.callat;      // en aturar, viu fins que acaba la fosa
  }
}

registerProcessor('drone', Drone);

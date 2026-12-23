# Purgatònic

Drone d'acords per afinar, en afinació TEMPERADA o NATURAL. De Jordi Gallén.

- `nucli/`: acords, afinacions i síntesi en Kotlin, sense dependre de cap plataforma. Es compila a JavaScript per a la web.
- `web/`: la versió web (HTML, CSS i JavaScript, sense biblioteques).
- `android/`: l'app Android (2.7). Encara fa servir la seva pròpia còpia dels acords i la síntesi; el pas següent és que faci servir `nucli/`.

## Compilar

- Web: `gradle :nucli:lloc` deixa la pàgina a punt per publicar a `build/lloc/`. A GitHub Pages es publica des de la branca `gh-pages`.
- Proves del nucli: `gradle :nucli:jvmTest`
- Android: `cd android && gradle :app:assembleRelease` (cal l'SDK d'Android).

La lletra Jost es distribueix amb la llicència OFL (`web/LICENSE-Jost-OFL.txt`).

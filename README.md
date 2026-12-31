# Purgatònic

Una eina per aprendre a afinar: afinador, drons i reptes d'afinació, en afinació TEMPERADA o JUSTA. De Jordi Gallén.

- `nucli/`: acords, afinacions i síntesi en Kotlin, sense dependre de cap plataforma. Es compila a JavaScript per a la web.
- `web/`: la versió web, amb els drons (HTML, CSS i JavaScript, sense biblioteques), amb els modes Lliure, Manual i Programat. Els fitxers de seqüències (`sequencies.js`) són els mateixos que els de l'app Android.
- `android/`: l'app Android (5.2): afinador, drons i reptes (una nota, escales i arpegis). Encara fa servir la seva pròpia còpia dels acords i la síntesi; el pas següent és que faci servir `nucli/`.

## Compilar

- Web: `gradle :nucli:lloc` deixa la pàgina a punt per publicar a `build/lloc/`. A GitHub Pages es publica des de la branca `gh-pages`.
  La pàgina per als alumnes és `web/instala/`; el botó d'Android baixa el fitxer `Purgatonic.apk` de l'última release de GitHub.
- Proves del nucli: `gradle :nucli:jvmTest`
- Android: `cd android && gradle :app:assembleRelease` (cal l'SDK d'Android).

La lletra Jost es distribueix amb la llicència OFL (`web/LICENSE-Jost-OFL.txt`), amb els signes ♭ i ♯ de Noto Music.

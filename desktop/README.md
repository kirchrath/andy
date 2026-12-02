# desktop

Die **Hülle der lokalen Ausgabe** von Andy (Electron): Sie startet `andy-local` (alle Services, eingebettetes PostgreSQL, ein Port),
öffnet das Fenster und hält Tray, Benachrichtigungen und die Geheimnisse. Hintergrund: [LOCAL.md](../LOCAL.md) (nur bei Fragen zur
lokalen Ausgabe lesen). Stand: **Entwicklungsstand**; Java-Laufzeit zum Mitliefern (jlink), Installer, Signierung und Updates sind
Stufe 5.

## Ablauf

1. **Einzelinstanz** (`requestSingleInstanceLock`): ein zweiter Start öffnet das Fenster des ersten.
2. **Token je Start** (`token.ts`) und freier Port von `127.0.0.1` (`ports.ts`); `andy-local` wird als Prozess gestartet
   (`command.ts`, `supervisor.ts`) mit Datenverzeichnis im Benutzerverzeichnis der App (`userData/data`).
3. **Bereitschaft** (`readiness.ts`): Die Health-Endpunkte aller Services (`/api/andy-<service>/actuator/health` am Gateway) müssen
   antworten; sonst Fehlermeldung und Ende.
4. **Geheimnisse** (`secrets.ts`, `secretPush.ts`): API-Schlüssel der KI und Passwörter der Postfächer legt die Einstellungsseite
   über `window.andyShell.saveSecret` (Preload) bei der Hülle ab; sie liegen **verschlüsselt mit dem Schlüsselbund des Systems**
   (`safeStorage`) in `userData/secrets.bin`. Die Services halten sie nur im Speicher; die Hülle übergibt sie nach jedem Start wieder
   (`PUT /api/andy-<service>/settings/secrets/<name>`).
5. **Fenster** mit `http://127.0.0.1:<port>/#token=<token>` (das Token verschwindet aus der Adresse und liegt nur im
   `sessionStorage` des Tabs). Schließen versteckt das Fenster: Andy bleibt im **Tray** und die Benachrichtigungen (Warnungen,
   Termine, neue Aufgaben) laufen weiter. Links auf fremde Seiten öffnen im Browser; nur Benachrichtigungen sind als Berechtigung
   erlaubt.
6. **Beenden** (Tray-Menü oder Cmd+Q): `andy-local` wird mit SIGTERM beendet (so fährt auch PostgreSQL sauber herunter), nach 30 s
   mit SIGKILL. Endet `andy-local` von selbst, zeigt die Hülle einen Fehler und beendet sich.

## Symbole

`assets/icon.svg` ist das Symbol von Andy (wie das Logo der Oberfläche); daraus entstehen `icon.png` (512 px: Fenster, Taskleiste,
Dock) und `tray.png` (32 px, farbig: Tray unter Windows und Linux). `assets/tray-template.svg` ist das schwarze Glyph für die
Menüleiste von macOS (`trayTemplate.png` und `trayTemplate@2x.png`; der Namensteil „Template“ lässt macOS es dem hellen oder dunklen
Modus anpassen). Die PNGs sind eingecheckt; wer die SVGs ändert, rendert sie neu (z. B. mit Playwright, transparenter Hintergrund).

## Starten (Entwicklung)

Alles in einem Schritt (Services, Oberfläche und Hülle bauen, optional starten): `./build-desktop.sh [--skip-tests] [--start]`
im Hauptverzeichnis. Einzeln:

```bash
./mvnw -pl andy-local -am package -DskipTests               # andy-local und die Services bauen
(cd frontend && npm ci && npm run build -- --mode localedition)  # Oberfläche der lokalen Ausgabe
cd desktop && npm ci && npm start                           # Hülle bauen und starten
```

Java: `ANDY_JAVA`, sonst `JAVA_HOME/bin/java`, sonst `java` (Version 25 oder neuer). Ohne Bildschirm (z. B. in einem Container):
`xvfb-run -a npx electron . --no-sandbox --user-data-dir=/tmp/andy`.

## Tests

```bash
npm test          # Tests
npm run coverage  # Abdeckung: 100 % (ohne `main.ts`, das Electron braucht; das Preload-Skript `preload.cjs` ist CommonJS, weil ein Preload-Skript im Sandbox-Fenster keine ES-Module laden kann, und wird mit einem nachgebauten Electron getestet)
npm run lint
```

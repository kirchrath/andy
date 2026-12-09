# desktop

Die **Hülle der lokalen Ausgabe** von Andy (Electron): Sie startet `andy-local` (alle Services, eingebettetes PostgreSQL, ein Port),
öffnet das Fenster und hält Tray, Benachrichtigungen und die Geheimnisse. Hintergrund: [LOCAL.md](../LOCAL.md) (nur bei Fragen zur
lokalen Ausgabe lesen). Stand: **Entwicklungsstand**; Java-Laufzeit zum Mitliefern (jlink), Installer, Signierung und Updates sind
Stufe 5.

## Ablauf

1. **Einzelinstanz** (`requestSingleInstanceLock`): ein zweiter Start öffnet das Fenster des ersten.
2. **Token je Start** (`token.ts`) und freier Port von `127.0.0.1` (`ports.ts`); `andy-local` wird als Prozess gestartet
   (`command.ts`, `supervisor.ts`) mit Datenverzeichnis im Benutzerverzeichnis der App (`userData/data`).
3. **Hauptschlüssel** (`masterKey.ts`): Beim ersten Start entsteht ein zufälliger Hauptschlüssel (32 Bytes); er liegt **verschlüsselt mit dem
   Schlüsselbund des Systems** (`safeStorage`) in `userData/master-key.bin` und geht beim Start in der Umgebung (`ANDY_MASTER_KEY`, nicht in
   der Befehlszeile) an `andy-local`. Er wickelt die Datenschlüssel der Mandanten: ohne ihn sind die Daten nicht lesbar, die Datei gehört in
   jede Sicherung. API-Schlüssel und Passwörter der Mandanten liegen verschlüsselt in der Datenbank von `andy`, die Hülle hält sonst keine
   Geheimnisse.
4. **Bereitschaft** (`readiness.ts`): Der Health-Endpunkt von `andy` (`/api/andy/actuator/health` am Gateway) muss antworten; sonst
   Fehlermeldung und Ende.
5. **Fenster** mit `http://127.0.0.1:<port>/#token=<token>` (das Token verschwindet aus der Adresse und liegt nur im
   `sessionStorage` des Tabs). Schließen versteckt das Fenster: Andy bleibt im **Tray** und die Benachrichtigungen (Warnungen,
   Termine, neue Aufgaben) laufen weiter. Links auf fremde Seiten öffnen im Browser; nur Benachrichtigungen sind als Berechtigung
   erlaubt.
6. **Beenden** (Tray-Menü oder Cmd+Q): `andy-local` wird mit SIGTERM beendet (so fährt auch PostgreSQL sauber herunter), nach 30 s
   mit SIGKILL. Endet `andy-local` von selbst, zeigt die Hülle einen Fehler und beendet sich.

## Starten (Entwicklung)

Alles in einem Schritt (Services, Oberfläche und Hülle bauen, optional starten): `./build-desktop.sh [--skip-tests] [--start]`
im Hauptverzeichnis. Einzeln:

```bash
./mvnw -pl andy-local -am package -DskipTests               # andy-local und die Services bauen
(cd frontend && npm ci && npm run build -- --mode localedition)  # Oberfläche der lokalen Ausgabe
cd desktop && npm ci && npm start                           # Hülle bauen und starten
```

Ohne neuen Build, aus einem früheren Stand von `./build-desktop.sh`: `./start-desktop.sh [--headless]` (prüft, ob alles gebaut ist).

Java: `ANDY_JAVA`, sonst `JAVA_HOME/bin/java`, sonst `java` (Version 25 oder neuer). Ohne Bildschirm (z. B. in einem Container):
`xvfb-run -a npx electron . --no-sandbox --user-data-dir=/tmp/andy`.

## Tests

```bash
npm test          # Tests
npm run coverage  # Abdeckung: 100 % (ohne `main.ts`, das Electron braucht)
npm run lint
```

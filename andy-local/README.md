# andy-local

Die **lokale Ausgabe** von Andy: ein Java-Programm, das alle Services von Andy in **einem Prozess** startet, mit eingebettetem
PostgreSQL und auf **einem Port**. Kein Docker, kein Kafka, kein Keycloak. Hintergrund und Plan: [LOCAL.md](../LOCAL.md) (nur bei
Fragen zur lokalen Ausgabe lesen).

## Aufbau

- **Ein Kontext je Service:** Jeder Service läuft aus seinem ausführbaren Jar (`services/andy.jar` für den Service `andy` der
  Version 1, `services/andy-<name>.jar` für die übrigen) in einem **eigenen Class Loader** (`ServiceLauncher`, Spring Boot Loader). Er sieht nichts von den anderen: weder deren Klassen noch deren
  `application.yml` oder Flyway-Migrationen. Die Services bleiben dadurch **unverändert**, nur ihre Konfiguration kommt aus den
  Argumenten (`andy.mode=local`, Datenbank, Token, Port auf `127.0.0.1`). Der Class Loader sieht auch die Wurzel des Jars: Der
  Spring-Boot-Repackager lässt die Dateien unter `META-INF/` (z. B. die Liste der Auto-Konfigurationen von `andy`) dort liegen,
  wo der Launcher nicht sucht.
- **Eingebettetes PostgreSQL** ([zonky](https://github.com/zonkyio/embedded-postgres)): im Datenverzeichnis (`--data`), auf einem
  freien Port von `127.0.0.1`. Jeder Service hat sein Schema (`andy_<name>`, über `currentSchema`), Flyway migriert beim Start; **`andy`** bekommt keines, es
  verwaltet seine Schemas (global und eines je Mandant) selbst.
  **Passwort:** Beim ersten Start entsteht ein zufälliges Passwort (`<data>/postgres.password`, nur für den Benutzer lesbar). Der
  Server startet ohne Passwort (so braucht ihn die Bibliothek) und verlangt es unmittelbar danach (scram) für jede Verbindung; vor
  jedem Start wird die Konfiguration dafür kurz zurückgesetzt. Ein anderes Programm auf dem Rechner kommt im laufenden Betrieb
  nicht ohne das Passwort an die Datenbank, wohl aber, wer die Datei lesen darf, und in der Sekunde zwischen Start und Absicherung.
- **Ereignisbus im Prozess:** In `andy.mode=local` schreiben die Services ihre Events in das Log der Datenbank
  (`andy_events`, siehe [andy-platform](../andy-platform/README.md)); Kafka ist ausgeschaltet (`KafkaConfig` der Services nur im Modus
  `server`, die Auto-Konfiguration von Kafka wird ausgeschlossen).
- **Authentifizierung:** das Token dieses Starts (`--token`, sonst zufällig und im Log) im Header `Authorization: Bearer …`
  (am WebSocket als `access_token`); fremde `Host`- oder `Origin`-Werte werden abgelehnt (siehe `andy-platform`).
- **Gateway** (`GatewayApplication`, `GatewayFilter`, `HttpProxy`, `WebSocketProxy`): ein Port (Standard **7090**, `--port`) wie Traefik im
  Stack: `/api/andy/…` geht an den Service `andy`, `/api/andy-<service>/…` an die übrigen (HTTP und STOMP-WebSocket `/api/andy-<service>/ws`), alles andere ist die
  Oberfläche aus `--frontend` (mit `index.html` für die Routen der Seite). Das Gateway prüft `Host` und `Origin` selbst und gibt
  `Origin` nicht weiter (der Service hielte den anderen Port sonst für eine fremde Herkunft).
- **Stand (Schritt 9a, TASK-32):** `andy-local` startet nur noch `andy`. Mandantenverwaltung (9b) und OAuth über Loopback (9d: `andy-local` setzt
  `app.oauth.redirect-url` auf das Gateway und ein `state-secret`, siehe [andy/README.md](../andy/README.md)) sind umgesetzt; Hülle und Oberfläche (9c)
  und die lokalen E2E-Tests (9e, `tests-local/` gehen bis dahin nicht) folgen; der folgende Absatz beschreibt noch V0.
- **KI und E-Mail:** Anbieter der KI (je Lebensbereich) und IMAP-Konten/Eingangsordner stellt der Benutzer in der Oberfläche ein
  (`/settings/ai` in `andy-core`, `/settings/mail` in `andy-mail`, Tabellen in deren Schemas). **API-Schlüssel und Passwörter
  speichern die Services nicht:** sie liegen nur im Speicher (`PUT /settings/secrets/{name}`, siehe `andy-platform`) und werden von
  der Hülle aus dem Schlüsselbund des Betriebssystems nach jedem Start übergeben. Ohne Anbieter wartet die Eingabe (Status `Empfangen`, kein
  Fehlversuch; die Einstellungsseite weist darauf hin) und wird analysiert, sobald der Anbieter eingestellt ist. Fehlgeschlagene
  Eingaben desselben Bereichs werden beim Speichern der Einstellung neu eingereiht; sonst hilft „Erneut analysieren“ an der Eingabe.

## Bauen und starten

```bash
./mvnw -pl andy-local -am package -DskipTests        # Services bauen, Jars nach andy-local/target/services kopieren
(cd frontend && npm ci && npm run build -- --mode localedition) # Oberfläche (.env.localedition); npm ci einmalig, sonst fehlt tsc
java -jar andy-local/target/andy-local-0.0.1-SNAPSHOT.jar \
  --data=./andy-data --services=andy-local/target/services --frontend=frontend/dist --token=geheim --master-key=$(head -c 32 /dev/urandom | base64)
# Oberfläche: http://127.0.0.1:7090/#token=geheim   (das Token steht danach nur noch im sessionStorage des Tabs)
```

| Argument | Bedeutung | Standard |
| --- | --- | --- |
| `--data` | Datenverzeichnis (PostgreSQL) | `./andy-data` |
| `--services` | Ordner mit `andy-<name>.jar` | `./services` |
| `--frontend` | Ordner der gebauten Oberfläche | keiner (nur API) |
| `--token` | Token dieses Starts | zufällig, im Log |
| `--port` | Port des Gateways | `7090` |
| `--only=a,b` | nur diese Services (Reihenfolge wie angegeben) | `andy` |
| `--master-key` | Hauptschlüssel der Mandanten (Base64 von 32 Bytes; sonst die Umgebungsvariable `ANDY_MASTER_KEY`), nötig für `andy` | – |

Ein fehlgeschlagener Start eines Services beendet den Prozess nicht von selbst (die schon laufenden Services halten ihn am Leben);
die Hülle (Stufe 4) überwacht den Prozess und beendet ihn.

## Tests

```bash
./mvnw -pl andy-local -am verify    # Tests und Abdeckung von 100 %
cd e2e && npm run test:local        # Ende-zu-Ende gegen das laufende Programm (ohne Docker), siehe e2e/README.md
```

Die Tests brauchen kein Service-Jar: `FixtureJar` baut ein kleines ausführbares Jar mit einem JDK-HTTP-Server, `EchoUpstream` ist ein
Service mit WebSocket. Die Service-Jars stehen nur für den Bau vor diesem Modul im Reaktor und sind im Test nicht auf dem Klassenpfad.

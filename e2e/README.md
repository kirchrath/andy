# Andy E2E-Tests

Ende-zu-Ende-Tests mit Playwright gegen eine eigene Test-Umgebung (Docker Compose), die alle Teile von Andy so
verbindet wie der Stack: Traefik, Frontend (nginx-Image), `andy-core`, `andy-task`, `andy-alert`, `andy-note`, `andy-appointment`, `andy-project`, `andy-mail`, `andy-kafka`, `andy-graph`, `andy-ask`, `andy-invoice`, `andy-contract` und `andy-shopping` (Jib-Images), ein
Test-Mailserver (GreenMail), Keycloak, PostgreSQL
und Kafka.
Statt eines KI-Anbieters antwortet ein Stub mit festen Antworten (jede Eingabe wird zu einer Aufgabe; Fragen an Andy beantwortet er mit einem Werkzeugaufruf und dann einem Antworttext, als Strom wie die echten Anbieter).

## Voraussetzungen

- Docker (mit Compose), Java 25 oder neuer (für die Images der Backends), Node.js 24 (siehe `.nvmrc`)
- Port **7180** frei (Traefik der Test-Umgebung)

## Befehle

```bash
cd e2e
npm ci
npx playwright install chromium   # einmalig: Browser für die gepinnte Playwright-Version

npm test            # Images bauen, Umgebung starten, testen, Umgebung entfernen
npm run env:up      # nur Umgebung bauen und starten (z. B. zum Debuggen unter http://localhost:7180)
npm run env:down    # Umgebung samt Volumes entfernen
npm run lint        # TypeScript, ESLint und Prettier
```

| Variable                    | Wirkung                                                                                    |
| --------------------------- | ------------------------------------------------------------------------------------------ |
| `E2E_SKIP_BUILD=true`       | Images nicht neu bauen (sie müssen als `andy-frontend:e2e` und `<backend>:e2e` existieren) |
| `E2E_KEEP_ENVIRONMENT=true` | Umgebung nach `npm test` stehen lassen, z. B. zur Fehlersuche                              |
| `E2E_CHROMIUM_EXECUTABLE`   | Pfad zu einem vorhandenen Chromium, falls `playwright install` nicht möglich ist           |

Traces sind standardmäßig aus; für die Fehlersuche einzelne Tests mit `npx playwright test <datei> --trace on` erneut
starten. Der HTML-Report liegt danach in `playwright-report/`.

## Lokale Ausgabe (ohne Docker)

`npm run test:local` startet `andy-local` (alle Services in einem Prozess, eingebettetes PostgreSQL, Port 7090) und prüft es mit
Playwright: Seite mit Token ohne Anmeldung, 401 ohne Token und 403 bei fremdem Host, Projekt anlegen und im Graph sehen (Ereignisbus
im Prozess). Voraussetzung: `./mvnw -pl andy-local -am package -DskipTests` und `cd ../frontend && npm ci && npm run build -- --mode localedition`.
Die Szenarien liegen in `tests-local/`, die Konfiguration in `playwright.local.config.ts`.

## Aufbau

| Pfad                  | Inhalt                                                                                                                                                                                                                  |
| --------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `docker-compose.yml`  | Test-Umgebung (Projekt `andy-e2e`, erreichbar unter `http://localhost:7180`)                                                                                                                                            |
| `traefik/dynamic.yml` | Routing wie im Stack, ohne TLS: `/api/<backend>` (mit StripPrefix), `/auth`, Rest ans Frontend                                                                                                                          |
| `ai-stub/stub.py`     | OpenAI-kompatibler Stub für `andy-core`                                                                                                                                                                                 |
| `environment/`        | Bauen, Starten, Warten und Vorbereiten von Keycloak (Weiterleitung auf Port 7180, Testbenutzer)                                                                                                                         |
| `tests/`              | Szenarien: Anmelden/Abmelden, Schnelleingabe mit Push-Signal, Aufgaben, Notizen, Warnungen und Termine (Push, Bearbeiten, Statuswechsel, Monat), E-Mail (SMTP an GreenMail → „Letzte Eingaben“), Navigation und Sprache |

- Das Frontend-Image wird mit `--build-arg MODE=e2e` gebaut und nutzt `frontend/.env.e2e`.
- Alle Backends laufen mit und müssen bereit sein (`/api/<backend>/actuator/health`).
- Der KI-Stub macht aus jeder Eingabe eine Aufgabe, mit `[e2e-alert-…]`, `[e2e-note-…]` bzw.
  `[e2e-appointment-…]` eine Warnung, Notiz bzw. einen Termin (morgen 10:00 UTC); die Markierung landet im Titel, damit jeder Test sein eigenes Element findet.
- Keycloak importiert den Realm aus `swarm/keycloak/andy-realm.json`; die zusätzliche Weiterleitung auf
  `http://localhost:7180/*` setzt nur die Test-Umgebung über die Admin-API, der Realm im Repo bleibt unverändert.
- Alle Werte (Passwörter, Testbenutzer `e2e`) sind Testwerte ohne Bedeutung außerhalb dieser Umgebung.
- Jeder Test läuft in Chromium als Desktop und als Smartphone (Pixel 7).

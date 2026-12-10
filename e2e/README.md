# Andy E2E-Tests

Ende-zu-Ende-Tests mit Playwright gegen eine eigene Test-Umgebung (Docker Compose), die alle Teile von Andy so
verbindet wie der Stack: Traefik, Frontend (nginx-Image), `andy` und `andy-admin` (Jib-Images), ein
Test-Mailserver (GreenMail), Keycloak (Realms `andy` und `andy-admin`), PostgreSQL
und Kafka.
Statt eines KI-Anbieters antwortet ein Stub mit festen Antworten (jede Eingabe wird zu einer Aufgabe).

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

| Variable                    | Wirkung                                                                                                 |
| --------------------------- | ------------------------------------------------------------------------------------------------------- |
| `E2E_SKIP_BUILD=true`       | Images nicht neu bauen (sie müssen als `andy-frontend:e2e` und `andy:e2e`, `andy-admin:e2e` existieren) |
| `E2E_KEEP_ENVIRONMENT=true` | Umgebung nach `npm test` stehen lassen, z. B. zur Fehlersuche                                           |
| `E2E_CHROMIUM_EXECUTABLE`   | Pfad zu einem vorhandenen Chromium, falls `playwright install` nicht möglich ist                        |

Traces sind standardmäßig aus; für die Fehlersuche einzelne Tests mit `npx playwright test <datei> --trace on` erneut
starten. Der HTML-Report liegt danach in `playwright-report/`.

## Lokale Ausgabe (ohne Docker)

`npm run test:local` startet `andy-local` (der Service `andy` in einem Prozess, eingebettetes PostgreSQL, Port 7090, neuer Hauptschlüssel und neues
Datenverzeichnis je Lauf) und prüft es mit Playwright: Seite mit Token ohne Anmeldung im Startmandanten „Persönlich“, 401 ohne Token und 403 bei
fremdem Host, offener OAuth-Callback, Mandanten anlegen, umbenennen und löschen (der letzte bleibt: 409), Projekt anlegen und im Graph sehen
(Ereignisbus im Prozess), Tabs der Einstellungen und die Mandantenverwaltung in der Oberfläche (anlegen, umbenennen, löschen). Voraussetzung: `./mvnw -pl andy-local -am package -DskipTests` und `cd ../frontend && npm ci && npm run build -- --mode localedition`.
Die Szenarien liegen in `tests-local/`, die Konfiguration in `playwright.local.config.ts`.

## Aufbau

| Pfad                    | Inhalt                                                                                                                                                                                                                                                                               |
| ----------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `docker-compose.yml`    | Test-Umgebung (Projekt `andy-e2e`, erreichbar unter `http://localhost:7180`)                                                                                                                                                                                                         |
| `traefik/dynamic.yml`   | Routing wie im Stack, ohne TLS: `/api/<backend>` (mit StripPrefix), `/auth`, Rest ans Frontend                                                                                                                                                                                       |
| `provider-stub/stub.py` | Stub für CalDAV, Google (OAuth, Tasks) und die Meldungen der Tests; Browser-Zugriff über `/oauth-stub`                                                                                                                                                                               |
| `ai-stub/stub.py`       | OpenAI-kompatibler Stub für `andy`                                                                                                                                                                                                                                                   |
| `environment/`          | Bauen, Starten, Warten, Vorbereiten von Keycloak (Weiterleitung auf Port 7180, Client-Secrets, Testbenutzer, Betreiber) und Anlegen des Test-Mandanten über `andy-admin`                                                                                                             |
| `tests/`                | Szenarien: KI-Einstellung (`setup`), Anmelden/Abmelden, Schnelleingabe mit Push-Signal, Aufgaben, Notizen, Termine, Projekte, Einkauf, Finanzen (Verträge, Rechnungen, Dokumente), Tags, Graph, Einstellungen, Benachrichtigungen, E-Mail-Quelle (GreenMail), Navigation und Sprache |

- Das Frontend-Image wird mit `--build-arg MODE=e2e` gebaut und nutzt `frontend/.env.e2e`.
- `andy` und `andy-admin` müssen bereit sein (`/api/andy/actuator/health`, `/api/andy-admin/actuator/health`).
- Der KI-Stub macht aus jeder Eingabe eine Aufgabe, mit `[e2e-note-…]`, `[e2e-appointment-…]`, `[e2e-shopping-…]`,
  `[e2e-contract-…]` bzw. `[e2e-invoice-…]` eine Notiz, einen Termin (morgen 10:00 UTC), einen Einkaufsposten, einen Vertrag bzw. eine Rechnung; die Markierung landet im Titel, damit jeder Test sein eigenes Element findet.
  Ziele, OAuth-Verbindungen und Meldungen prüft `tests/targets.spec.ts` gegen den **Anbieter-Stub** (`provider-stub/stub.py`, nur Desktop,
  die Tests laufen nacheinander und räumen auf, weil der Testbenutzer je Art ein Ziel hat): CalDAV (`/caldav/`, Benutzer `me`, Passwort `secret`;
  Aufgaben und Einkaufszettel als VTODO, abhaken, löschen), Google (OAuth mit dem Stub, Aufgabenliste „Einkauf“, Meldung „Ziel neu verbinden“
  und erneutes Verbinden) und eine Gmail-Quelle (Verbinden, Meldung bei abgelehntem Token). Der Stub steht für den Browser unter
  `/oauth-stub/…` (`/authorize`, `/state`, `/control/revoke|refuse|accept`), `andy` erreicht ihn direkt (`http://provider-stub:8080`);
  `app.allow-private-hosts=true` erlaubt in dieser Umgebung auch `http`-Adressen von Zielen. Mit `E2E_SKIP_BUILD=true` bleiben die Images stehen.
- Keycloak importiert die Realms aus `swarm/keycloak/andy-realm.json` und `andy-admin-realm.json`; die zusätzliche Weiterleitung auf
  `http://localhost:7180/*` setzt nur die Test-Umgebung über die Admin-API, der Realm im Repo bleibt unverändert.
- Alle Werte (Passwörter, Testbenutzer `e2e`) sind Testwerte ohne Bedeutung außerhalb dieser Umgebung.
- Jeder Test läuft in Chromium als Desktop und als Smartphone (Pixel 7).

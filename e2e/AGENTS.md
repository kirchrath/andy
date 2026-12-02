# Ende-zu-Ende-Tests (`e2e/`)

Allgemeine Arbeitsregeln stehen in [../AGENTS.md](../AGENTS.md), Details zur Umgebung in [README.md](README.md).

- **Playwright** für E2E-Tests über Frontend und Backend hinweg, im eigenen npm-Projekt **`e2e/`** (Node 24,
  `@playwright/test` exakt gepinnt, ESLint/Prettier, Testnamen und given/when/then wie überall).
- Getestet wird gegen eine **eigene Test-Umgebung** (`e2e/docker-compose.yml`, Projekt `andy-e2e`,
  `http://localhost:7180`): Traefik mit demselben Routing wie im Stack (ohne TLS), Frontend-Image (`MODE=e2e`,
  `frontend/.env.e2e`), die Images von `andy-core`, `andy-task`, `andy-alert`, `andy-note`, `andy-appointment`, `andy-project`, `andy-mail`, `andy-kafka`, `andy-graph` und `andy-ask`, Keycloak mit Realm-Import, PostgreSQL, Kafka ohne TLS, ein
  Test-Mailserver (**GreenMail**, Tests senden per SMTP, `andy-mail` liest per IMAP) und ein
  **OpenAI-kompatibler KI-Stub** mit festen Antworten (deterministisch).
- `npm test` baut die Images, startet die Umgebung, bereitet Keycloak vor (Weiterleitung auf Port 7180 und
  Testbenutzer per Admin-API – der Realm im Repo bleibt unverändert), testet und räumt auf.
- Browser: **Chromium Desktop und Smartphone (Pixel 7)**; Unterschiede (Overlay-Navigation) im Test über `isMobile`.
- Push-Signale werden echt geprüft: Die Liste wird nie gepollt, ein Statuswechsel im Test beweist das Signal.


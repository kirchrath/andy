# Ende-zu-Ende-Tests (`e2e/`)

Allgemeine Arbeitsregeln stehen in [../AGENTS.md](../AGENTS.md), Details zur Umgebung in [README.md](README.md).

- **Playwright** für E2E-Tests über Frontend und Backend hinweg, im eigenen npm-Projekt **`e2e/`** (Node 24,
  `@playwright/test` exakt gepinnt, ESLint/Prettier, Testnamen und given/when/then wie überall).
- Getestet wird gegen eine **eigene Test-Umgebung** (`e2e/docker-compose.yml`, Projekt `andy-e2e`,
  `http://localhost:7180`): Traefik mit demselben Routing wie im Stack (ohne TLS), Frontend-Image (`MODE=e2e`,
  `frontend/.env.e2e`), die Images von `andy` und `andy-admin` (Version 1), Keycloak mit den Realm-Importen `andy` und `andy-admin`, PostgreSQL, Kafka ohne TLS, ein
  Test-Mailserver (**GreenMail**, Tests senden per SMTP, `andy` liest per IMAP über eine Quelle) und ein
  **OpenAI-kompatibler KI-Stub** mit festen Antworten (deterministisch) und ein **Anbieter-Stub** (`provider-stub/`: CalDAV, Google-OAuth und -Tasks). `andy` läuft mit `app.allow-private-hosts=true`
  (nur diese Umgebung), damit Stub und Mailserver im privaten Netz erreichbar sind.
- `npm test` baut die Images, startet die Umgebung, bereitet Keycloak vor (Weiterleitung auf Port 7180, Client-Secrets,
  Testbenutzer und Betreiber per Admin-API – die Realms im Repo bleiben unverändert), legt den **Test-Mandanten wie der
  Betreiber über `andy-admin`** an (der Testbenutzer ist Owner; die ID steht in `.tenant`, Hilfe `tenantPath()` in
  `tests/signIn.ts`), testet und räumt auf.
- Das **Projekt `setup`** (`tests/setup.spec.ts`) stellt die KI des Mandanten einmal über die Einstellungsseite auf den Stub; die
  Projekte `desktop` und `mobile` hängen davon ab. Alle Tests teilen den Mandanten: Tests, die Einstellungen ändern, stellen sie zurück.
- Browser: **Chromium Desktop und Smartphone (Pixel 7)**; Unterschiede (Overlay-Navigation) im Test über `isMobile`.
- Push-Signale werden echt geprüft: Die Liste wird nie gepollt, ein Statuswechsel im Test beweist das Signal.

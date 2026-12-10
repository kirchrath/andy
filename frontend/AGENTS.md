# Frontend (`frontend/`)

Regeln für das React-Frontend. Allgemeine Arbeitsregeln und die Architektur stehen in [../AGENTS.md](../AGENTS.md),
die visuelle Planung in [docs/README.md](docs/README.md).

| Thema           | Entscheidung                                                                                                                                                                                                                                                                                                                               |
| --------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Framework       | **React**                                                                                                                                                                                                                                                                                                                                  |
| Routing         | **React Router**                                                                                                                                                                                                                                                                                                                           |
| Sprache         | **TypeScript**, `strict` plus Zusatzprüfungen (u. a. `noUncheckedIndexedAccess`)                                                                                                                                                                                                                                                           |
| Build-Tool      | **Vite**                                                                                                                                                                                                                                                                                                                                   |
| Paketmanager    | **npm**                                                                                                                                                                                                                                                                                                                                    |
| Node.js         | aktuelle **LTS (Node 24)**, festgehalten in `.nvmrc` und `engines`                                                                                                                                                                                                                                                                         |
| CSS             | **Bulma 1.x** über **Sass** (Anpassung über Sass-Variablen)                                                                                                                                                                                                                                                                                |
| UI-Komponenten  | **keine UI-Bibliothek** – eigene Komponenten in `src/ui`                                                                                                                                                                                                                                                                                   |
| API-Zugriff     | generierter Wrapper in `src/api/<backend>/` (**openapi-typescript** + **openapi-fetch**)                                                                                                                                                                                                                                                   |
| State           | **MobX** mit **mobx-react-lite**; Stores unter `src/stores/`, ein `RootStore` per React-Context (`StoresProvider`, `useStores()`)                                                                                                                                                                                                          |
| i18n            | **react-i18next**; Sprachen **Deutsch (Standard/Fallback)** und **Englisch**                                                                                                                                                                                                                                                               |
| Tests           | **Vitest** + **Testing Library**; E2E mit **Playwright**                                                                                                                                                                                                                                                                                   |
| Testabdeckung   | **100 %** (Statements, Branches, Functions, Lines), per Vitest-Coverage (v8) erzwungen; ausgenommen `main.tsx`, Typdefinitionen und der generierte API-Wrapper                                                                                                                                                                             |
| Codequalität    | **ESLint** (typescript-eslint `strictTypeChecked`, React-Hooks) und **Prettier** (`npm run lint`)                                                                                                                                                                                                                                          |
| Icons           | **lucide-react**; Logo als eigene Komponente                                                                                                                                                                                                                                                                                               |
| Schriften       | **Inter** und **Space Grotesk** (Überschriften), lokal über `@fontsource-variable`                                                                                                                                                                                                                                                         |
| Design          | Ruhige, graue Oberfläche: Hintergrund **`#f3f4f6`** (Bulma `--bulma-background`), Primärfarbe **`#4a5260`** (Bulma `$primary`); kräftige Farbe nur für Highlights: Petrol **`#1f7a8c`** (Bulma `$link`), für Überfälliges und kritische Warnungen Orange **`#d9822b`** (`$andy-overdue`); dunkler Modus automatisch nach Geräteeinstellung |
| Install-Skripte | npm 11 führt Install-Skripte von Abhängigkeiten nur nach Freigabe aus (`allowScripts` in `package.json`). Jedes neue Skript **prüfen** und bewusst freigeben (`true`) oder ablehnen (`false`); abgelehnt sind `@parcel/watcher` und `fsevents` (bringen fertige Binaries mit, die Skripte würden nur nativ kompilieren)                    |
| Versionen       | in `package.json` **exakt gepinnt** (`.npmrc`: `save-exact`), `package-lock.json` eingecheckt; TypeScript **5.9.x** (neuere Versionen werden von typescript-eslint und openapi-typescript noch nicht unterstützt)                                                                                                                          |

- **Keine UI-Komponentenbibliothek** (kein MUI, Ant Design, Chakra, shadcn o. ä.).
  Wiederverwendbare Komponenten werden im Projekt erstellt und unter **`src/ui`** abgelegt.
  - Vor dem Bau einer neuen Komponente prüfen, ob in `src/ui` bereits eine passende existiert oder erweitert werden kann.
  - Komponenten in `src/ui` sind fachneutral (keine Geschäftslogik, keine API-Aufrufe) und nutzen Bulma-Klassen.
- **Backend-Zugriff:** Eigene Backends werden **ausschließlich** über den aus der OpenAPI-Spec generierten
  TypeScript-Wrapper unter **`src/api`** aufgerufen.
  - **Ein Unterordner pro Backend** (`src/api/andy/`, Version 1: ein Service) mit eigenem Client und eigenen Typen.
  - Die **Basis-URL des Backends ist konfigurierbar** (Vite-Umgebungsvariable `VITE_ANDY_URL`):
    lokal direkt der Backend-Port (`http://localhost:7091`), in Produktion das Pfad-Präfix
    (`/api/andy`). Keine URLs fest im Code.
  - Keine direkten `fetch`/`axios`-Aufrufe an eigene Backends außerhalb von `src/api`.
  - **Jede Kommunikation mit einem Backend läuft über MobX-Stores** (ausgenommen die OIDC-Anmeldung).
    Komponenten rufen den API-Wrapper nie direkt auf, sondern lesen Daten und Ladezustand aus Stores
    (`observer`) und lösen Aktionen über Store-Methoden aus. Alle Stores erzeugt der `RootStore`.
  - Reiner UI-Zustand (z. B. Sprache, eingeklappte Navigation) bleibt in React-State bzw. i18next.
  - MobX läuft mit **`enforceActions: 'always'`**. Zustand eines Stores liegt in **privaten `_`-Feldern** mit
    öffentlichem Getter und **privatem Setter** (`makeAutoObservable` macht Setter zu Actions); Änderungen laufen
    immer über den Setter, auch nach `await`. **`runInAction` wird nie verwendet** (leicht vergessen); ESLint
    verbietet den Import.
  - Stores bekommen ihre Abhängigkeiten (API-Client, Push-Verbindung) im Konstruktor; `createRootStore` baut sie
    aus den Vite-Variablen. In Tests liefert `fakeRootStore()` (`src/test`) einen Client, der Anfragen nach Pfad an die
    gemockten Clients der Module verteilt (`combineClients`).
  - **Mandantenbezogener Client:** `createAndyTenantClient(baseUrl, tenantId, tokenSource)` hängt `/t/<id>` an die Basis-URL;
    die Stores benutzen daher Pfade ohne Mandant (`/tasks`, `/tasks/{id}`), der Typ `TenantPaths` leitet sie aus der Spec ab.
  - `src/api/shared/` enthält den gemeinsamen Code aller Backends: `createAuthorizedClient` (`openapi-fetch` mit
    Token-Middleware, Token aus dem gemeinsamen `UserManager`) und `createPushConnector` (`@stomp/stompjs`, ein Topic
    je Verbindung). `src/api/<backend>/` enthält das generierte `schema.d.ts`, dünne Fabriken
    (`createAndyClient`, `createAndyTenantClient`, `createAndyPushConnector` mit `PUSH_PATHS`) und Typ-Aliase.
    Das `schema.d.ts` wird nicht über `index.ts` exportiert (die Namen `paths`/`components` kollidieren sonst).
    Für Endpunkte, die nur die lokale Ausgabe hat (Verwaltung der Mandanten), gibt es zusätzlich `localSchema.d.ts` (aus `andy/openapi-local.yaml`,
    `npm run generate:api:andy-local`) und `AndyLocalClient`; den bekommt nur der `TenantStore` im Modus `local`, die Seite „Mandanten“ der Einstellungen
    erscheint nur dort.
    Push-DTOs nimmt der springdoc-`OpenApiCustomizer` des Backends (`config/OpenApiConfig`) als Schemas in die
    OpenAPI-Definition auf, damit auch ihre Typen generiert werden.
  - Basis-URL in `.env.development`/`.env.production`/`.env.e2e` (`VITE_ANDY_URL`).
  - Generierter Code wird **eingecheckt** und nie von Hand geändert (auch nicht von Prettier: `schema.d.ts` steht in
    `.prettierignore`). Bei API-Änderungen: Backend anpassen,
    Spec erzeugen, Wrapper neu generieren und im selben Commit mit einchecken.
- **Docker-Image:** Das Frontend wird als eigenes **nginx-Image** ausgeliefert (Dockerfile im Frontend-Projekt,
  nur `linux/amd64`, lokal gebaut). nginx liefert ausschließlich die statischen Dateien aus;
  API-Aufrufe routet **Traefik direkt an das jeweilige Backend**.
  - Image **`andy-frontend:<version>`** (Version aus `frontend/package.json`), gebaut per
    `docker build --platform linux/amd64 -t andy-frontend:<version> frontend`.
  - **Multi-Stage:** `node:24.22.3-alpine` baut (`npm ci`, `npm run build`), ausgeliefert wird
    **`nginxinc/nginx-unprivileged:1.30.6-alpine`** (ohne Root, Port **8080**). Die Plattform kommt vom Build-Befehl,
    nicht aus den `FROM`-Zeilen.
  - `frontend/nginx/`: SPA-Fallback auf `index.html`, `index.html` mit `no-cache`, `/assets/` ein Jahr `immutable`,
    Sicherheits-Header (`X-Content-Type-Options`, `Referrer-Policy`, `X-Frame-Options`) und eine
    **Content-Security-Policy nur für die eigene Origin** (`'self'`; App, API, Keycloak und WebSocket laufen alle unter
    `andy.internal`). Neue externe Quellen erfordern eine Anpassung der CSP. `/healthz` für den Healthcheck.
- **Texte:** Keine fest codierten UI-Texte; alle Texte über react-i18next. Neue Schlüssel immer in
  **Deutsch und Englisch** anlegen.
- **Barrel-Dateien:** Jeder Ordner unter `src/` hat ein `index.ts`, das alle Dateien und Unterordner exportiert.
  Von außen wird ein Ordner **nur über sein `index.ts`** importiert (z. B. `from '../ui'`); innerhalb eines Ordners
  importieren sich Dateien **direkt** (z. B. `from './Sidebar'`), damit keine zirkulären Importe entstehen.
  ESLint (`no-restricted-imports`) verbietet Importe an einem `index.ts` vorbei; ausgenommen sind Stylesheets.
- **Anmeldung (OIDC):** `oidc-client-ts` + `react-oidc-context` gegen den Keycloak-Client `andy-frontend`.
  - Die ganze App ist geschützt: Ohne Anmeldung leitet `AuthGate` sofort zu Keycloak weiter und kehrt danach zur
    angeforderten Seite zurück (Pfad im OIDC-`state`). Abmelden beendet auch die Keycloak-Sitzung.
  - Tokens im **sessionStorage**, Erneuerung automatisch per Refresh-Token.
  - Konfiguration über `VITE_OIDC_AUTHORITY` und `VITE_OIDC_CLIENT_ID` in **`.env.development`**,
    **`.env.production`** und **`.env.e2e`** (Modus der E2E-Tests, Image-Build mit `--build-arg MODE=e2e`). Diese beiden Dateien sind **eingecheckt** und enthalten **nur öffentliche Werte** – eine
    bewusste Ausnahme von der Regel „keine `.env`-Dateien committen“; Secrets gehören nie hinein.
  - Router und Stores entstehen erst nach der Anmeldung (`App`), damit der Router die wiederhergestellte Adresse liest.
  - In Tests ersetzt `fakeAuth()` (`src/test`) den `AuthContext`; `react-oidc-context` wird nicht gemockt.
- **Mandanten (Version 1):** Jede Seite liegt unter **`/t/<uuid>/…`**; der Router läuft mit `basename: /t/<uuid>`, die Routen in
  `navigation.ts` bleiben also mandantenfrei. `TenantGate` (`src/tenants/`) lädt nach der Anmeldung `GET /tenants` (`TenantStore`),
  startet die App für den Mandanten der Adresse und leitet sonst auf den zuletzt genutzten (`localStorage`, `STORAGE_KEYS.lastTenant`),
  sonst den ersten Mandanten weiter (ein Pfad ohne Mandant bleibt dabei erhalten). Der Wechsler im Header (`TenantSwitch`) lädt die
  Seite für den anderen Mandanten neu: **jeder Tab hat seinen Mandanten**, alle Stores entstehen neu. Die Basis-URL von `andy` ist
  `VITE_ANDY_URL`; Pfade im generierten Wrapper `src/api/andy/` beginnen mit `/t/{tenantId}` (der mandantenbezogene Client setzt sie
  ein, siehe oben); Push: `tenantTopic`/`userTopic` aus `src/api/andy/push.ts`.
- **Routen** sind englisch (`/`, `/projects`, `/tasks`, `/notes`, `/calendar`, `/shopping`, `/finance`, `/graph`;
  Details unter `/<bereich>/:id`) und stehen in
  `src/navigation.ts`. Finanzen: ein Bereich mit den Reitern Verträge und Rechnungen (`/finance` leitet auf `/finance/contracts`;
  Details `/finance/contracts/:id` und `/finance/invoices/:id`, neu unter `…/new`; `…/invoices/new?contract=<id>` wählt den Vertrag vor).
- **Meldungen** (`/notifications`): die Glocke im Header (`NotificationBell`) zählt die eigenen offenen Meldungen (`notificationListStore`, vom Layout geladen
  und per Signal auf dem Mandanten-Topic `notifications` neu geladen; das Benutzerziel `userTopic` nutzt das Backend noch nicht). Jede Art führt zu ihrer Behebung (`TARGETS` in `NotificationsPage`).
- **Gefundene Elemente** (Eingabeliste der Schnelleingabe): `InputElements` zeigt je Element der Analyse ein Symbol, das auf dessen Seite führt (Tooltip: Typ und Titel; Einkauf führt zur Liste).
- **Web Push** (bei geschlossenem Browser): `WebPushStore` (Browser-Zugriff über `services/webPush.ts`, Service Worker `public/sw.js`, Manifest und Icons in
  `public/`); der Schalter im Benutzermenü erscheint nur, wenn `GET /web-push/key` einen Schlüssel liefert. Der Service Worker ist nicht Teil der
  Testabdeckung (kein TypeScript, nicht in `src/`).
- **Ziele** (`/settings/targets`, je Mitglied, eines je Art): Formular wie bei Quellen; Art und Übertragenes sind nach dem Anlegen fest (`targetKinds(type)`),
  Google-Ziele haben keine Zugangsdaten und werden per „Verbinden“ freigegeben, „pausiert“ hält die Übertragung an. Die Meldung `TARGET_RECONNECT` führt hierher.
- **Quellen** (`/settings/sources`, je Mitglied): ein Formular für alle Typen, die Felder bestimmt `sourceFields(type)`; Typ und Starttag sind nach dem Anlegen fest,
  das Passwort wird nie geladen (leer lassen behält es). Quellen mit Zustimmung (Gmail, Microsoft, Google-Kalender) werden mit „Verbinden“ angelegt
  (`POST …/connect` liefert die Adresse des Anbieters, `redirectTo` in `services/location.ts` öffnet sie).
- **Fragen** (`/ask`, `AskPage`, `AskStore`): Unterhaltungen links, die offene rechts; die Antwort kommt als Server-Sent Events (`POST …/messages` mit
  `parseAs: 'stream'`, gelesen von `readServerEvents` in `services/`) und erscheint Teil für Teil; nach der Antwort lädt der Store Liste und Unterhaltung neu
  (gespeicherte Titel und Quellen). `409` heißt: keine KI-Einstellung (Hinweis mit Link zu den Einstellungen).
- **Einstellungen** (`/settings`, Reiter Quellen, Ziele, KI und Element-Typen): KI und Element-Typen nur für Owner, das Frontend fragt die Rolle nicht ab, sondern
  zeigt bei `403` den Hinweis (`AiSettingStore`, `ElementTypeStore`). Der API-Key der KI wird nie geladen: leer lassen behält ihn.
- **Listen, die als Ganzes geladen werden** (Verträge, Rechnungen): `LiveListStore` lädt bei jedem Push-Signal neu; gefiltert
  wird im Browser (Status der Rechnungen, Rechnungen eines Vertrags). **Dokumente** (`DocumentStore`, `DocumentCard`) gehören zu
  einem Vertrag oder einer Rechnung: Liste, Herunterladen (`saveBlob`), Löschen und Hochladen per Dateiauswahl (multipart,
  `bodySerializer`). Alle Bereiche sind gebaut; es gibt keine Platzhalterseiten mehr.
- **Sprache:** Start auf Deutsch; die Wahl im DE/EN-Umschalter wird im `localStorage` gemerkt.
- **Tests** folgen denselben Konventionen wie im Backend: Namen `that … should result into …`, Abschnitte
  `// given`, `// when`, `// then`.

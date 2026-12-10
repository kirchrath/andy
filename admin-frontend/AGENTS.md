# Admin-Frontend (`admin-frontend/`)

Frontend des Betreibers für `andy-admin` (Version 1, siehe [V1.md](../V1.md)). Es folgt **denselben Regeln wie
[frontend/AGENTS.md](../frontend/AGENTS.md)** (React, Vite, TypeScript strict, Bulma, MobX-Stores mit privaten `_`-Feldern,
react-i18next Deutsch/Englisch, Vitest mit 100 % Abdeckung, ESLint und Prettier, gleiche Versionen, Barrel-Dateien, nginx-Image).
Hier steht nur, was abweicht oder dazukommt.

| Thema      | Entscheidung                                                                                                                                                                         |
| ---------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Backend    | nur `andy-admin`; Wrapper in `src/api/andy-admin/` aus `andy-admin/openapi.yaml` (`npm run generate:api`)                                                                            |
| Anmeldung  | Realm **`andy-admin`**, Client **`admin-frontend`** ([`swarm/keycloak/andy-admin-realm.json`](../swarm/keycloak/andy-admin-realm.json)); die API verlangt die Realm-Rolle `operator` |
| Dev-Server | Port **5174** (`strictPort`); `andy-admin` erlaubt lokal CORS dafür                                                                                                                  |
| Produktion | alles unter **`https://admin.andy.internal`**: App, API (`/api/andy-admin`) und Keycloak (`/auth`); CSP daher nur `'self'`                                                           |
| Kein Push  | keine WebSocket-Verbindung; Details lädt man per „Neu laden“                                                                                                                         |
| Image      | **`andy-admin-frontend:<version>`**, gebaut wie das Frontend (`./build.sh admin-frontend`), ohne `MODE`                                                                              |

- **Seiten:** Liste der Mandanten (`/`, seitenweise nach Name), Anlegen (`/tenants/new`) und Details (`/tenants/:id`) mit
  Bearbeiten (Name, Größengrenze, Notiz; `409` → „Neu laden“) und den Aktionen des Status.
- **Aktionen je Status** stehen in `src/stores/tenantActions.ts` und müssen zu den Zuständen in
  [andy-admin/AGENTS.md](../andy-admin/AGENTS.md) passen; ändert sich dort etwas, im selben Commit hier anpassen.
  „Löschung beantragen“ und „Sofort löschen“ fragen vorher nach.
- **Größengrenze** wird in Bytes eingegeben (wie die API sie nimmt); darunter steht die Größe in binären Einheiten.
  Leer beim Anlegen heißt: Standard von `andy-admin`.

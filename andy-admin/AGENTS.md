# AGENTS.md – andy-admin

Datenmodell und Besonderheiten von `andy-admin`. Zweck, Konfiguration und API: [README.md](README.md); gemeinsame Regeln:
[AGENTS.md](../AGENTS.md), [docs/java-conventions.md](../docs/java-conventions.md); Entwurf: [V1.md](../V1.md).

## Mandant (`Tenant`, Tabelle `tenant`)

| Feld | Bedeutung |
|---|---|
| `id` | Mandanten-ID (UUID), von `andy-admin` erzeugt; bestimmt später Header `andy-tenant` und Schema in `andy` |
| `name` | Name, höchstens 100 Zeichen, änderbar |
| `ollamaAllowed` | Schalter des Betreibers (Standard aus): erlaubt dem Mandanten Ollama mit frei eingetragener Adresse, auch im privaten Netz (`andy`: `ServerBaseUrlPolicy`; bekanntes SSRF-Risiko, TASK-55, vor fremden Mandanten neu bewerten, TASK-15); Teil des Ereignisses an `andy` |
| `maxFileSizeBytes` | Größengrenze je Datei in Bytes, änderbar; ohne Angabe beim Anlegen `app.tenant.default-max-file-size-bytes` (10 MiB) |
| `ownerEmail` | E-Mail des ersten Owners, nur beim Anlegen |
| `note` | Notiz des Betreibers, höchstens 2000 Zeichen, optional |
| `status` | siehe unten |
| `deleteAfter` | Ende der Löschfrist (`app.tenant.deletion-delay`, 30 Tage), gesetzt beim Löschantrag |
| Audit, `version` | wie in allen Services, dazu `createdBy`/`lastModifiedBy` (`sub` oder `system`); `PUT` mit Optimistic Locking (`409`) |

## Zustände

| Aktion | von | nach |
|---|---|---|
| anlegen (`POST /tenants`) | – | `PROVISIONING` |
| Rückmeldung `READY` / `FAILED` von `andy` | `PROVISIONING` | `ACTIVE` / `FAILED` |
| Rückmeldung `FAILED` von `andy` | `ACTIVE` | `FAILED` |
| `retry` | `FAILED` | `PROVISIONING` |
| `lock` | `ACTIVE` | `LOCKED` |
| `unlock` (nimmt auch einen Löschantrag zurück, `deleteAfter` entfällt) | `LOCKED`, `DELETION_REQUESTED` | `ACTIVE` |
| `request-deletion` (setzt `deleteAfter`) | `ACTIVE`, `LOCKED`, `FAILED` | `DELETION_REQUESTED` |
| Rückmeldung `DELETION_REQUESTED` von `andy` (Löschantrag eines Owners, setzt `deleteAfter`) | `ACTIVE` | `DELETION_REQUESTED` |
| `delete-now`, Ablauf der Frist (`TenantDeletionScheduler`) | `DELETION_REQUESTED` | `DELETING` |
| Rückmeldung `DELETED` von `andy` | `DELETING` | `DELETED` (bleibt als Protokoll) |

Bei `READY` macht `andy-admin` zuerst die E-Mail `ownerEmail` zum Owner in Keycloak (`TenantMemberships`); gelingt das
nicht, wird der Mandant `FAILED` statt `ACTIVE` (`retry` versucht es erneut). Bei `DELETED` entfernt es den Mandanten aus
`andy_tenants` aller Konten; ein Fehler wiederholt die Rückmeldung (Retry-Topic, dann `andy_admin_dlt`).

Eine Rückmeldung von `andy`, die nicht zum Zustand passt (z. B. eine wiederholte), wird nur protokolliert; ebenso eine zu
einem unbekannten Mandanten. `FAILED` wirkt auch aus `ACTIVE` (ein Schema ließ sich beim Start oder Entsperren nicht migrieren).

Jede andere Aktion im jeweiligen Zustand ergibt `409` (`TenantTransitionException`). Bearbeiten (`PUT`) geht in allen
Zuständen außer `DELETING` und `DELETED`. Zugriff nur mit der Realm-Rolle **`operator`** (`realm_access.roles`), sonst `403`.

## Keycloak

- Admin-API nur über den Service-Account-Client `andy-admin` im Realm `andy` (`view-users`, `manage-users`). Das Token
  braucht den eingebauten Client-Scope **`kc-admin-api`** (Audience `<server-url>/admin/realms/andy`), sonst antwortet die
  Admin-API `401` („Expected audience not available“). Die Audience entsteht aus der URL der Token-Anfrage: Token und
  Admin-API daher immer über dieselbe `app.keycloak.server-url`.
- Die Tests (`TestKeycloak`) importieren **`swarm/keycloak/andy-realm.json`** beim Start (`testResources` in der
  `pom.xml`) und nutzen GreenMail als SMTP des Realms. Den Realm nicht per REST anlegen: dann entsteht ein zweites
  Service-Konto ohne Rollen.

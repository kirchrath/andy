# AGENTS.md – andy-admin

Datenmodell und Besonderheiten von `andy-admin`. Zweck, Konfiguration und API: [README.md](README.md); gemeinsame Regeln:
[AGENTS.md](../AGENTS.md), [docs/java-conventions.md](../docs/java-conventions.md); Entwurf: [V1.md](../V1.md).

## Mandant (`Tenant`, Tabelle `tenant`)

| Feld | Bedeutung |
|---|---|
| `id` | Mandanten-ID (UUID), von `andy-admin` erzeugt; bestimmt später Header `andy-tenant` und Schema in `andy` |
| `name` | Name, höchstens 100 Zeichen, änderbar |
| `maxFileSizeBytes` | Größengrenze je Datei in Bytes, änderbar; ohne Angabe beim Anlegen `app.tenant.default-max-file-size-bytes` (10 MiB) |
| `ownerEmail` | E-Mail des ersten Owners, nur beim Anlegen |
| `note` | Notiz des Betreibers, höchstens 2000 Zeichen, optional |
| `status` | siehe unten |
| `deleteAfter` | Ende der Löschfrist (`app.tenant.deletion-delay`, 30 Tage), gesetzt beim Löschantrag |
| Audit, `version` | wie in allen Services; `PUT` mit Optimistic Locking (`409`) |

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
| `delete-now`, später auch Ablauf der Frist (Teilschritt h) | `DELETION_REQUESTED` | `DELETING` |
| Rückmeldung `DELETED` von `andy` | `DELETING` | `DELETED` (bleibt als Protokoll) |

Eine Rückmeldung von `andy`, die nicht zum Zustand passt (z. B. eine wiederholte), wird nur protokolliert; ebenso eine zu
einem unbekannten Mandanten. `FAILED` wirkt auch aus `ACTIVE` (ein Schema ließ sich beim Start oder Entsperren nicht migrieren).

Jede andere Aktion im jeweiligen Zustand ergibt `409` (`TenantTransitionException`). Bearbeiten (`PUT`) geht in allen
Zuständen außer `DELETING` und `DELETED`. Zugriff nur mit der Realm-Rolle **`operator`** (`realm_access.roles`), sonst `403`.

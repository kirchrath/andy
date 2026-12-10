# andy-admin

Verwaltung der Mandanten von **Version 1** durch den Betreiber (siehe [V1.md](../V1.md)). **Im Aufbau** (Schritt 2, TASK-25).
Läuft nur in der Server-Ausgabe; die lokale Ausgabe legt Mandanten in `andy` selbst an.

## Aufbau

- Ein Service nach [docs/java-conventions.md](../docs/java-conventions.md), Paket `de.kirchrath.andy.admin`; der
  `ArchitectureTest` prüft die Schichten (leere Regeln sind erlaubt, solange eine Schicht noch fehlt).
- **Kein `platform`:** Ereignisbus ist Spring Kafka direkt (`KafkaTemplate`, `@KafkaListener`), die Sicherheit steht in
  `SecurityConfig` (Resource-Server des Betreiber-Realms **`andy-admin`**; ohne Token nur Health und API-Doku).
- Eigenes Schema `andy_admin` (Flyway) in der Andy-Datenbank.
- Datenmodell und Zustände der Mandanten: [AGENTS.md](AGENTS.md).
- **Stand für `andy`:** Nach dem Anlegen und jeder Änderung (auch durch eine Rückmeldung) veröffentlicht
  `TenantEventPublisher` nach dem Commit `TenantEventDto(id, audit, data)` mit Name, Größengrenze und Status auf
  `andy_admin_tenant` (Key = ID); die Notiz und die E-Mail des Owners bleiben in `andy-admin`. Beschrieben in
  [kafka-api.yaml](kafka-api.yaml), Kopie nach `andy/src/main/resources/kafka-api/andy-admin.yaml` (`GenerateOpenApiTest`).
- **Mitgliedschaften in Keycloak:** `TenantMemberships` pflegt das Benutzerattribut `andy_tenants` (`[{id, role}]`) im
  Realm `andy` über die Admin-API (`keycloak-admin-client`, Service-Account-Client `andy-admin`). Nach `READY` wird das
  Konto zur E-Mail des ersten Owners gesucht oder angelegt (neues Konto: Keycloak schickt die Mail zum Passwortsetzen) und
  bekommt `{id, OWNER}`; schlägt das fehl, wird der Mandant `FAILED`. Nach `DELETED` verschwindet der Mandant aus dem
  Attribut aller Konten; schlägt das fehl, wird die Rückmeldung wiederholt.
- **Benutzer im Audit:** `Tenant` hat `createdBy` und `lastModifiedBy` (`CurrentUser`: `sub` des Betreibers, ohne Benutzer
  `system`), beide auch in `AuditDto`. `TenantEventPublisher` schreibt den Benutzer in den Header **`andy-user`**
  (`app.kafka.headers.user`); `TenantStatusEventHandler` übernimmt den Header der Rückmeldung für seine Änderungen.
- **Löschfrist:** `TenantDeletionScheduler` löscht alle `app.tenant.deletion-check-interval` (Standard `1h`) die Mandanten,
  deren Frist (`deleteAfter`) abgelaufen ist (`DELETION_REQUESTED` → `DELETING`, Benutzer `system`).
- **Rückmeldung von `andy`:** `TenantStatusEventHandler` liest `andy_tenant_status` (`app.kafka.topics.tenant-status`);
  die DTOs entstehen beim Build aus der Kopie `src/main/resources/kafka-api/andy.yaml` (Package `dto.andy`). Fehler gehen
  nach `app.kafka.retry` (Standard 10 × 10 s) über `andy_admin_tenant_status_retry` in `andy_admin_dlt` (`KafkaConfig`).

## API

Spezifikation: [openapi.yaml](openapi.yaml) (`./mvnw -pl andy-admin -am verify -Popenapi`). Alle Endpunkte brauchen die
Realm-Rolle `operator`.

| Endpunkt | Zweck |
|---|---|
| `GET /tenants` | Mandanten nach Name (seitenweise) |
| `POST /tenants` | Mandant anlegen (`PROVISIONING`), Antwort `201` mit `id` |
| `GET /tenants/{id}` | Details |
| `PUT /tenants/{id}` | Name, Größengrenze, Notiz ändern (`version`, `409` bei Konflikt) |
| `POST /tenants/{id}/lock`, `/unlock` | sperren, entsperren |
| `POST /tenants/{id}/request-deletion`, `/delete-now` | Löschung mit Frist beantragen, sofort löschen |
| `POST /tenants/{id}/retry` | fehlgeschlagenes Anlegen wiederholen |

## Konfiguration

| Thema | Wert |
|---|---|
| Port | 7092, Pfad `/api/andy-admin` |
| Realm | `andy-admin` aus [`swarm/keycloak/andy-admin-realm.json`](../swarm/keycloak/andy-admin-realm.json) (lokal `http://localhost:7080/auth/realms/andy-admin`); Konten des Betreibers mit der Realm-Rolle `operator` legt `setup.sh` auf Wunsch an, sonst die Admin-Konsole |
| Größengrenze je Datei | `app.tenant.default-max-file-size-bytes`, Standard 10485760 (10 MiB) |
| Löschfrist | `app.tenant.deletion-delay`, Standard `30d`; geprüft alle `app.tenant.deletion-check-interval`, Standard `1h` |
| Keycloak der Mandanten | `app.keycloak.server-url` (lokal `http://localhost:7080/auth`, im Stack `http://keycloak:8080/auth`), `realm` (`andy`), `client-id` (`andy-admin`), `client-secret` (Secret des Clients; im Stack das Docker-Secret `keycloak_andy_admin_client_secret`, das `swarm/keycloak/configure.sh` auch in Keycloak setzt) |
| CORS | `app.cors.allowed-origins`; lokal `http://localhost:5174` (Vite-Dev-Server von `admin-frontend/`) |
| Issuer in Produktion | `https://admin.andy.internal/auth/realms/andy-admin` (Attribut `frontendUrl` des Realms); Schlüssel intern über `jwk-set-uri` |

## Betrieb

```bash
./mvnw -pl andy-admin -am verify                 # bauen, testen, Coverage
./mvnw -pl andy-admin -am package jib:dockerBuild # Image andy-admin:<version> und :latest
```

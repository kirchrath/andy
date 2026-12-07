# andy

Service von **Version 1** (siehe [V1.md](../V1.md)): ein modularer Monolith mit Mandanten, der die Services von Version 0
ablöst. **Im Aufbau** (Schritt 1, TASK-24); Version 0 läuft unverändert weiter.

## Aufbau

- Hauptpaket `de.kirchrath.andy` mit nur `Application`; jedes **Modul** ist ein Paket direkt darunter
  (`de.kirchrath.andy.<modul>`) mit einem Unterpaket **`api`** für das, was andere Module nutzen dürfen.
- Unter jedem Modul gelten die Schichten aus [docs/java-conventions.md](../docs/java-conventions.md) (`config`, `inbound`,
  `data`, `dto`, `services`, `outbound` …); der `ArchitectureTest` prüft sie für alle Module, Events im `api`-Paket zählen dabei
  als DTOs. `platform.api` ist ausgenommen: dort liegen gemeinsame Bausteine, keine DTOs.
- **Modulgrenzen** prüft der `ArchitectureTest` (`ModuleRules`): ein Modul greift auf andere Module nur über deren `api`-Paket
  zu, und die Module hängen nicht im Kreis voneinander ab. `ModuleRulesTest` zeigt an Beispielklassen (`fixture`), dass die
  Regeln Verstöße finden.

## Modul `platform`

Aus `andy-platform` kopiert (ohne Secrets; `andy-platform` bleibt für Version 0 unverändert), Beschreibung siehe
[andy-platform/README.md](../andy-platform/README.md):

- `platform.api`: was alle Module nutzen: `EventPublisher`, `@EventHandler`, `TimeProvider`, `UuidProvider` und
  `EntityWithId`.
- `platform.config`: Modus (`andy.mode`, `server` oder `local`), `JdbcConfig` (Auditing mit dem `TimeProvider`) und
  `EntityIdCallback` (ID vor dem ersten Speichern).
- `platform.events`: Ereignisbus der Server-Ausgabe (Kafka), `platform.events.local`: Ereignisbus im Prozess.
- `platform.security`: Authentifizierung (Keycloak-JWT bzw. Token der lokalen Ausgabe).

Die Auto-Konfigurationen stehen wie bisher in `META-INF/spring/…AutoConfiguration.imports`. Testkonfigurationen mit
`@EnableAutoConfiguration` tragen `@TestComponent` bzw. `@TestConfiguration`, sonst nimmt der Komponenten-Scan von `Application`
sie mit auf und übernimmt ihre Ausschlüsse.

## Modul `tenant`

Register der Mandanten und ihre Schemas.

- **Register:** Tabelle `tenant` im globalen Schema `andy` (Flyway von Spring Boot, `db/migration/global`; die Verbindung hat
  `currentSchema=andy`): ID (von `andy-admin`), Name, Status (`ACTIVE`, `LOCKED`) und Schema `t_<uuid ohne Bindestriche>`.
- **Schemas der Mandanten:** `TenantSchemas` legt sie mit Flyway an und migriert sie (`app.tenant.migration-location`,
  `db/migration/tenant`) bzw. löscht sie.
- **Abläufe** (`TenantApplicationService`): anlegen (ein wiederholtes Anlegen meldet einen aktiven Mandanten nur erneut als
  bereit), sperren, entsperren (migriert und aktiviert), löschen (Schema und Eintrag), beim Start alle aktiven migrieren
  (`TenantStartupMigration`). Schlägt eine Migration fehl, wird **nur dieser Mandant gesperrt**. Unbekannte Mandanten werden
  mit einer Warnung übergangen.
- **Rückmeldung:** nach dem Commit `TenantStatusEventDto(id, status)` auf `andy_tenant_status`
  (`app.kafka.topics.tenant-status`): `READY` nach erfolgreicher Migration, `FAILED` nach fehlgeschlagener, `DELETED` nach dem
  Löschen; Key ist die ID des Mandanten.
- **Noch offen:** Der Handler für `andy_admin_tenant` kommt mit `andy-admin` (Schritt 2, TASK-25); die `kafka-api.yaml` mit
  dem Status-Event ebenso.

## Betrieb

- Port **7091**, Pfad in Produktion `/api/andy`; Image per Jib (`andy:<version>`, `andy:latest`).

```bash
./mvnw -pl andy -am verify                  # Tests, Abdeckung von 100 % prüfen
./mvnw -pl andy -am package jib:dockerBuild # Image lokal bauen
```

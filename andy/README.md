# andy

Service von **Version 1** (siehe [V1.md](../V1.md)): ein modularer Monolith mit Mandanten, der die Services von Version 0
ablöst. **Im Aufbau** (Schritt 1, TASK-24); Version 0 läuft unverändert weiter.

## Aufbau

- Hauptpaket `de.kirchrath.andy` mit nur `Application`; jedes **Modul** ist ein Paket direkt darunter
  (`de.kirchrath.andy.<modul>`) mit einem Unterpaket **`api`** für das, was andere Module nutzen dürfen.
- **Modulgrenzen** prüft der `ArchitectureTest` (`ModuleRules`): ein Modul greift auf andere Module nur über deren `api`-Paket
  zu, und die Module hängen nicht im Kreis voneinander ab. `ModuleRulesTest` zeigt an Beispielklassen (`fixture`), dass die
  Regeln Verstöße finden.

## Modul `platform`

Aus `andy-platform` kopiert (ohne Secrets; `andy-platform` bleibt für Version 0 unverändert), Beschreibung siehe
[andy-platform/README.md](../andy-platform/README.md):

- `platform.api`: was alle Module nutzen: `EventPublisher` und `@EventHandler`.
- `platform.config`: Modus (`andy.mode`, `server` oder `local`).
- `platform.events`: Ereignisbus der Server-Ausgabe (Kafka), `platform.events.local`: Ereignisbus im Prozess.
- `platform.security`: Authentifizierung (Keycloak-JWT bzw. Token der lokalen Ausgabe).

Die Auto-Konfigurationen stehen wie bisher in `META-INF/spring/…AutoConfiguration.imports`.

## Betrieb

- Port **7091**, Pfad in Produktion `/api/andy`; Image per Jib (`andy:<version>`, `andy:latest`).

```bash
./mvnw -pl andy -am verify                  # Tests, Abdeckung von 100 % prüfen
./mvnw -pl andy -am package jib:dockerBuild # Image lokal bauen
```

# AGENTS.md

Leitfaden für KI-Agenten (Claude Code, Codex, Copilot u. a.), die an **Andy** arbeiten.
Diese Datei ist die zentrale Quelle für Arbeitsweise, Konventionen und die gemeinsame Architektur.
Sie wird gepflegt, sobald sich am Projekt etwas Wesentliches ändert. Was nur einen Teil betrifft, steht dort (siehe [Weitere Dokumente](#weitere-dokumente)).

> [!IMPORTANT]
> **Oberste Regel: Niemals Annahmen treffen.**
> Bei jeder Unklarheit – egal wie klein – **nachfragen** und **konkrete Vorschläge zur Auswahl** machen.
> Die Entscheidung trifft der Mensch; erst danach umsetzen. Details siehe [Grundprinzip 3](#grundprinzipien).

## Projektstatus

Andy ist eine **zentrale Anwendung zur Verwaltung des Alltags** für **mehrere Mandanten** (ein Mandant ist eine Gruppe von
Benutzern, z. B. Familie, Team, Firma). Der Betreiber verwaltet die Mandanten.

Bereiche: Aufgaben, Termine, Notizen, Einkauf, Verträge, Rechnungen, Projekte, Tags und Graph; Eingaben analysiert eine KI
(Spring AI), Quellen (E-Mail, Kalender, Markdown in Git) füllen sie, Ziele übertragen Elemente in externe Dienste.

**Phase: Version 1 ist umgesetzt** (Schritte 1–9 aus [V1.md](V1.md), Stand und Reihenfolge in **[ROADMAP.md](ROADMAP.md)**); die
Services der Version 0 (`andy-core`, `andy-task` usw.) sind entfernt, ihre Geschichte steht in Git. Es existieren: der Service
**`andy`** (modularer Monolith, alle Fachbereiche), **`andy-admin`** (Mandantenverwaltung des Betreibers), die Frontends
`frontend/` und `admin-frontend/`, die lokale Ausgabe (`andy-local`, `desktop/`), die Infrastruktur (`swarm/`) und die E2E-Tests
(`e2e/`). Offene Aufgaben: **[Backlog](#aufgaben-backlogmd)** (`backlog/`). Neue Fachfunktionen nur mit ausdrücklichem Auftrag;
bei offenen Punkten keine Entscheidungen eigenmächtig treffen, sondern Vorschläge zur Auswahl vorlegen (Grundprinzip 3).

Betrieb: siehe Abschnitt [Betrieb](#betrieb) (Heimnetz, Docker Stack, optional über Cloudflare Tunnel im Internet).

## Weitere Dokumente

Jedes Thema steht an genau **einer** Stelle; hier wird nur verwiesen.

| Datei | Inhalt |
|---|---|
| [ROADMAP.md](ROADMAP.md) | Reihenfolge, Stand und erledigte Schritte |
| `backlog/` | Offene Aufgaben (Backlog.md, siehe [Aufgaben](#aufgaben-backlogmd)) |
| [docs/java-conventions.md](docs/java-conventions.md) | Regeln für alle Java-Services (Pakete, Entities, Schichten, DTOs, Tests) |
| [andy/README.md](andy/README.md) | Der Service `andy`: Module, Mandanten, Ereignisbus, Datenmodell und API je Modul |
| [andy-admin/README.md](andy-admin/README.md), [andy-admin/AGENTS.md](andy-admin/AGENTS.md) | Mandantenverwaltung: Zweck, API, Datenmodell und Zustände |
| [frontend/AGENTS.md](frontend/AGENTS.md) | Regeln für das Frontend (React, Stores, i18n, Tests) |
| [admin-frontend/AGENTS.md](admin-frontend/AGENTS.md) | Abweichungen des Frontends des Betreibers |
| [e2e/AGENTS.md](e2e/AGENTS.md) | Regeln für die E2E-Tests |
| [swarm/AGENTS.md](swarm/AGENTS.md) | Betrieb im Detail: Stack-Dateien, Secrets, Kafka-Sicherheit, Keycloak, Zertifikate |
| [docs/vorbereitung.md](docs/vorbereitung.md) | Checkliste: was vor dem ersten Deployment fertig sein muss (Domain, Images, Sicherung, KI, Netz, Geräte) |
| [docs/usb-stick.md](docs/usb-stick.md) | Geräte mit dem USB-Stick installieren und verbinden (`swarm/usb/`) |
| [docs/router.md](docs/router.md) | Eigener Router für das Andy-Netz auf einem Raspberry Pi 3 (`swarm/router/`) |
| [docs/online-betrieb.md](docs/online-betrieb.md) | Checkliste für das erste Deployment im Internet (Cloudflare, Sicherung, Überwachung, Anbindungen) |
| [docs/dns-umzug.md](docs/dns-umzug.md) | Checkliste für den DNS-Umzug der Domain von deSEC zu Cloudflare |
| [docs/google-oauth.md](docs/google-oauth.md) | Google-App einrichten (APIs, Zustimmungsbildschirm, Rückruf-Adresse) |
| [V1.md](V1.md) | Entscheidungen zu Version 1 (Mandanten, ein Service mit Ereignisbus, Quellen und Ziele je Benutzer); **nur bei Fragen dazu lesen** |
| [LOCAL.md](LOCAL.md) | Entwurf zur lokalen Ausgabe (Andy als Desktop-Paket ohne Server); **nur bei Fragen dazu lesen** |
| [TENANCY.md](TENANCY.md) | Frühere Überlegungen zur Mandantenfähigkeit (durch V1.md ersetzt, Schlüssel, Jobs und Betrieb gelten weiter); **nur bei Fragen dazu lesen** |
| [ASK.md](ASK.md) | Entwurf und Stand „Fragen an Andy“ (Modul `ask`: KI beantwortet Fragen mit den vorhandenen Daten); **nur bei Fragen dazu lesen** |

### Services und ihr Zweck

| Service | Zweck | Details |
|---|---|---|
| `andy` | **Der Service:** Analyse der Eingaben per **Spring AI**, Element-Typen (Aufgaben, Termine, Notizen, Einkauf, Verträge, Rechnungen), Projekte, Tags, Graph, Quellen, Ziele, Dokumente, Benachrichtigungen, Mandanten und Mitglieder. Die Module sind Pakete und sprechen nur über Ereignisbus und `api`-Pakete miteinander; Daten je Mandant im eigenen Schema. | [andy/README.md](andy/README.md) |
| `andy-admin` | **Betreiber:** Mandanten anlegen, sperren, löschen; eigener Realm `andy-admin`, Spring Kafka direkt (ohne `platform`). | [andy-admin/README.md](andy-admin/README.md) |
| `andy-local` | **Lokale Ausgabe:** startet `andy` mit eingebettetem PostgreSQL und einem Port (Gateway, 7090); kein Image. | [andy-local/README.md](andy-local/README.md) |
| `desktop` | **Hülle der lokalen Ausgabe (Electron), gebaut mit `./build-desktop.sh`:** startet `andy-local`, Fenster mit Token, Tray, Benachrichtigungen, Geheimnisse im Schlüsselbund; kein Backend. | [desktop/README.md](desktop/README.md) |

## Grundprinzipien

1. **Klein und nachvollziehbar.** Lieber mehrere kleine, fokussierte Änderungen als eine große.
2. **Erst verstehen, dann ändern.** Vor Änderungen den bestehenden Code und diese Datei lesen.
3. **Niemals Annahmen treffen.** Diese Regel gilt ausnahmslos – auch für scheinbar kleine Details wie Namen,
   Typen, Pfade, Versionen oder Standardwerte. Bei jeder Unklarheit **nachfragen** und **konkrete Vorschläge zur
   Auswahl** vorlegen (mit kurzer Begründung bzw. Vor- und Nachteilen, ggf. einer Empfehlung). Optionen werden
   **immer anklickbar zur Auswahl** angeboten (z. B. über einen Auswahl-Dialog), nicht als Text, den der Benutzer
   abtippen muss – **auch** bei der Frage, wie es weitergeht (nächster Schritt); freie Eingabe bleibt als zusätzliche
   Möglichkeit offen. Die Entscheidung
   trifft der Mensch; erst danach umsetzen. Was nicht entschieden ist, wird als offen markiert (Aufgabe im
   [Backlog](#aufgaben-backlogmd)), nicht stillschweigend festgelegt.
4. **Einfachheit vor Abstraktion.** Keine spekulativen Erweiterungspunkte, keine unnötigen Abhängigkeiten.
5. **Ehrlich berichten.** Fehlgeschlagene Tests, übersprungene Schritte und offene Punkte klar benennen.
6. **Erst fertig machen, dann Neues anfangen („Stop starting, start finishing“).** Eine begonnene Aufgabe wird
   abgeschlossen (umgesetzt, getestet, dokumentiert, committet und gepusht), bevor eine neue beginnt. Neue Ideen und
   Nebenbefunde kommen als Aufgabe ins [Backlog](#aufgaben-backlogmd), statt sie sofort anzugehen.
7. **Persönliche Ansprache.** Den Benutzer mit seinem Namen ansprechen. Ist der Name nicht bekannt,
   nachfragen und keinen Namen annehmen. Der Name wird **niemals** in `AGENTS.md` oder ähnliche Dateien (Dokumentation,
   Regeln für Agenten, Gedächtnis) eingetragen; er gilt nur im jeweiligen Gespräch.

## Tech-Stack

### Backends (`andy/`, `andy-admin/`, `andy-local/`)

| Thema | Entscheidung |
|---|---|
| Sprache | Java **25** |
| Framework | Spring Boot **4.1.1 oder neuer** |
| Build-Tool | **Maven** (Maven Wrapper `mvnw` im Hauptverzeichnis, ein Reaktor aus `pom.xml` mit allen Modulen) |
| Basispaket / groupId | `de.kirchrath.andy` |
| Datenbank | **PostgreSQL** |
| Persistenz / ORM | **Spring Data JDBC**, Entities sind **Records** |
| Schema-Migration | **Flyway** (versionierte SQL-Migrationen unter `src/main/resources/db/migration`) |
| Authentifizierung | **OIDC** mit **Keycloak** als IdP; Backend ist Spring-Security-**Resource-Server** (JWT) |
| API-Dokumentation | **springdoc-openapi** (Code-first) |
| Container-Image | **Jib** (Maven-Plugin), Basis-Image **`amazoncorretto:25`**, nur **`linux/amd64`** |
| Tests | **JUnit 5**, **Spring Boot Test**, **Testcontainers** (PostgreSQL, Keycloak, Kafka, GreenMail `greenmail/standalone:2.1.15` für IMAP/SMTP) |
| Service-Kommunikation | **Kafka** zwischen `andy` und `andy-admin`; innerhalb von `andy` der **Ereignisbus** (Kafka im Servermodus, im Prozess lokal) |
| KI / Eingabe-Analyse | **Spring AI 2.1.0** (Modul `analysis` in `andy`); **ein Anbieter je Mandant** (Ollama, Anthropic Claude, OpenAI-kompatibel), eingestellt in den Einstellungen; die Modelle baut `andy` selbst (`ChatModelFactory`), die Auto-Konfiguration ist für alle Modellarten mit `none` abgeschaltet |
| Mapping | **MapStruct 1.6.3** (Mapper in `converter`); nicht gemappte Ziele brechen den Build ab (`-Amapstruct.unmappedTargetPolicy=ERROR` im `maven-compiler-plugin`), außer sie sind per `@Mapping(target = …, ignore = true)` ausdrücklich ausgenommen – z. B. `withId` aus `EntityWithId`, das MapStruct für einen Fluent-Setter hält |
| E-Mail | **Jakarta Mail** (`spring-boot-starter-mail`, Version von Spring Boot) und **jsoup 1.24.1** (HTML → Text) im Modul `source` |
| Lombok | Version von Spring Boot verwaltet; **nur** `@Slf4j`, `@Builder(toBuilder = true)` und `@With` |
| Architekturtests | **ArchUnit 1.5.1** (`archunit-junit5`) |
| Testabdeckung | **JaCoCo**, **100 % in allen Zählern** (Instruction, Line, Branch, Complexity, Method, Class), Build bricht bei Unterschreitung ab |

- Backends werden primär in Java mit Spring Boot geschrieben. Abweichungen nur nach Rücksprache.
- **Backends:** `andy` (der Service), `andy-admin` (Betreiber) und `andy-local` (lokale Ausgabe, startet `andy`).
  - Jedes Backend liegt in einem **eigenen Ordner auf oberster Ebene**; `artifactId` = Ordnername, Java-Paket =
    `de.kirchrath.andy.` + Name ohne `andy-` (bei `andy` selbst `de.kirchrath.andy`, Module als Unterpakete).
  - Jedes Backend ist ein **Maven-Modul mit eigener `pom.xml`** (Parent ist Spring Boot, keine gemeinsame Parent-POM). Die
    `pom.xml` im Hauptverzeichnis fasst alle Module zu einem **Reaktor** zusammen; gebaut wird mit dem **einen** `mvnw` im
    Hauptverzeichnis (`./mvnw -pl andy -am verify`). Backends haben keinen eigenen `mvnw`.
  - Jedes Backend bekommt einen **eigenen festen Port** (siehe [Services & Ports](#services--ports)).
  - Neue Backends in der Port-Tabelle, der Repository-Struktur und im Stack eintragen.
  - Was die Server- und die lokale Ausgabe unterscheidet (`andy.mode=server|local`), steht **hinter einer Schnittstelle** mit
    einer Umsetzung je Ausgabe (Ereignisbus, Authentifizierung, KI-Anbieter, Quellen) und gehört nicht in die Fachlogik
    (siehe [LOCAL.md](LOCAL.md)).
- **Module in `andy`:** Fachbereiche sind Pakete (`task`, `appointment`, `note`, `shopping`, `contract`, `invoice`, `project`, `tag`,
  `graph`, `ask`, `source`, `target`, `document`, `notification`, `webpush`, `member`, `tenant`, `oauthapp`, `analysis`, `platform`). Module nutzen
  einander nur über deren `api`-Paket und den Ereignisbus; ArchUnit (`ArchitectureTest`, `ModuleRules`) erzwingt das. Daten liegen je Mandant im eigenen Schema
  `t_<uuid>`, der Zugriff läuft über `TenantContext`. Details: [andy/README.md](andy/README.md).
- **Ereignisbus:** Module senden mit `EventPublisher.publish(topic, key, event)` und empfangen mit `@EventHandler(topics = …)`;
  sie nutzen weder `KafkaTemplate` noch `@KafkaListener` direkt. Topic-Namen: `andy_<erzeuger>_<inhalt>`, Englisch, klein;
  Retry: `andy_<konsument>_<inhalt>_retry`, Dead-Letter: `andy_<konsument>_dlt`. **Topic-Namen kommen immer aus der
  `application.yml`** (`app.kafka.topics.<inhalt>`), nie aus dem Code. Der Kafka-Key ist die ID des Events.
- **Kafka-API:** Veröffentlichte Events sind DTOs mit `@Schema(requiredMode = …)` an jedem Feld; `GenerateOpenApiTest` (Profil
  `openapi`) schreibt `<backend>/kafka-api.yaml` (eingecheckt). Konsumenten (`andy-admin`) generieren ihre DTOs beim Build per
  **openapi-generator-maven-plugin** aus der Kopie `<konsument>/src/main/resources/kafka-api/<erzeuger>.yaml`; **nie von Hand
  schreiben**. Ändert sich ein Event, im selben Commit Spec und Kopien erneuern.
- **Push an das Frontend:** Backends melden Änderungen per **STOMP über WebSocket** (Spring
  `@EnableWebSocketMessageBroker`, einfacher Broker, Endpunkt `/ws`, Topics unter `/topic/…`; Pfade aus der
  `application.yml`). Nachrichten sind **Signale** (DTO mit ID), die Daten lädt der Client per REST.
  Gesendet wird erst **nach dem Commit** (Spring-Ereignis + `@TransactionalEventListener(AFTER_COMMIT)`).
  Das JWT wird nur am WebSocket-Endpunkt auch als Query-Parameter `access_token` akzeptiert.
- **OpenAPI (Code-first):** Die Spezifikation wird mit springdoc aus den Controllern erzeugt.
  Controller und DTOs sauber annotieren, damit die Spec vollständig und präzise ist
  (Operation-IDs, Schemas, Response-Codes, `requiredMode`) – sie ist der Vertrag für den Frontend-Wrapper.
  **Keine Beschreibungstexte:** kein `description` in `@Schema`, `@Parameter` und `@Tag`, kein `summary` in
  `@Operation`, kein `description` in `@ApiResponse` (springdoc setzt dort den Standardtext des Status-Codes).
  **Enums sind eigene, wiederverwendbare Typen:** jeder `*Dto`-Enum trägt `@Schema(enumAsRef = true)` und erscheint in
  `openapi.yaml` und `kafka-api.yaml` nur als `$ref` auf `components/schemas`, nie eingebettet (auch nicht in
  Query-Parametern). Konsumenten von Kafka-Events nehmen die Enums in `modelsToGenerate` auf (Package `dto.<erzeuger>`,
  z. B. `de.kirchrath.andy.core.dto.mail.LifeAreaDto`; beim Mapping vollqualifiziert, da der eigene Enum gleich heißt);
  im Frontend zeigen die Typ-Aliase auf `Schemas['<Enum>Dto']`.
  **Optionale Felder** fehlen in REST-Antworten, statt `null` zu sein (`spring.jackson.default-property-inclusion:
  non_null`), so wie die Spec sie beschreibt; sonst wird im Frontend z. B. aus `dueDate: null` der 01.01.1970.
  Umgesetzt in allen Backends; Controller-Tests prüfen das mit `content().string(not(containsString(":null")))`
  (`jsonPath(…).doesNotExist()` ist auch bei `null` erfüllt).
- **Docker-Image:** `andy` und `andy-admin` stellen **immer** ein Image bereit, gebaut mit Jib.
  - Kein eigenes `Dockerfile` für Backends; die Image-Konfiguration liegt in der `pom.xml`.
  - Images werden **lokal** in den Docker-Daemon gebaut (`jib:dockerBuild`), nur für `linux/amd64`.
    Keine Registry in der `pom.xml` konfigurieren; der Release-Workflow übergibt das Ziel per `-Djib.to.image` (siehe [Betrieb](#betrieb)).
- **Datenbank:** Eine Andy-Datenbank. `andy` hat ein Schema für Globales und je Mandant ein Schema `t_<uuid>`, `andy-admin` ein eigenes.
  Schemaänderungen ausschließlich über neue Flyway-Migrationen; bestehende Migrationen nie ändern.
- **CORS:** Lokal ruft das Frontend die Backends direkt auf; sie erlauben daher lokal CORS für `http://localhost:5173`.
  In Produktion ist kein CORS nötig (gleiche Origin über Traefik); dafür werten die Backends die `X-Forwarded-*`-Header aus
  (`server.forward-headers-strategy: framework`). Den **WebSocket-Handshake** leitet Traefik mit `X-Forwarded-Proto: wss`
  weiter; deshalb erlaubt das Profil `prod` die eigene Origin ausdrücklich (`app.cors.allowed-origins`). Controller- und
  Benachrichtigungstests sichern einen so weitergeleiteten Request bzw. Handshake ab.

### Regeln für Java-Services

Pakete, Entities, Converter und Architekturregeln, Service-Schichten, Fehlerbehandlung, DTOs, OpenAPI, Konfiguration und
Tests der Java-Services stehen in **[docs/java-conventions.md](docs/java-conventions.md)**.

### Frontend (`frontend/`) <a id="frontend-frontend"></a>

Regeln für das React-Frontend: **[frontend/AGENTS.md](frontend/AGENTS.md)**.

### Ende-zu-Ende

Regeln für die E2E-Tests: **[e2e/AGENTS.md](e2e/AGENTS.md)**.

## Services & Ports

Jeder Service hat einen festen lokalen Port, damit alle gleichzeitig gestartet werden können.
Ports für Backends werden **ab 7080 fortlaufend** vergeben (7080 ist durch Keycloak belegt; 7081–7089 waren Version 0 und bleiben frei).

| Service | Port lokal | Pfad-Präfix (Produktion) |
|---|---|---|
| Frontend (Vite-Dev-Server) | 5173 | `/` |
| `admin-frontend` (Vite-Dev-Server) | 5174 | `/` auf `admin.andy.internal` |
| PostgreSQL | 7432 | – |
| Kafka | 7094 | – |
| Keycloak | 7080 | `/auth` (Keycloak mit relativem Pfad `/auth` konfiguriert, **ohne** StripPrefix) |
| `andy-local` (Gateway der lokalen Ausgabe) | 7090 | `/api/andy` |
| `andy` (siehe [V1.md](V1.md)) | 7091 | `/api/andy` |
| `andy-admin` | 7092 | `/api/andy-admin` |
| _nächstes Backend_ | 7093 | `/api/<backend-name>` |

## Betrieb

Andy läuft im **Heimnetz** als **Docker Stack** (Docker Swarm, `docker stack deploy`) auf **einem oder drei Knoten**. Stack-Dateien,
Secrets, Kafka-Sicherheit, Keycloak und Zertifikate im Detail: **[swarm/AGENTS.md](swarm/AGENTS.md)**.

| Thema | Entscheidung |
|---|---|
| Orchestrierung | Docker Stack (Swarm), **ein Knoten** oder **drei**, von denen einer ausfallen darf ([swarm/AGENTS.md](swarm/AGENTS.md#drei-knoten)) |
| Architektur | nur **`linux/amd64`** |
| Container-Registry | Standard: **keine**, Images werden lokal auf dem Knoten gebaut. Optional **ghcr.io**: `.github/workflows/release.yml` baut sie bei Release-Tags, `ANDY_REGISTRY` in `setup.sh` zieht sie (siehe [swarm/AGENTS.md](swarm/AGENTS.md)) |
| Reverse Proxy | **Traefik** im Stack (Routing über Service-Labels; `/api/andy` und `/api/andy-admin` an das jeweilige Backend **mit StripPrefix**, alles andere ans Frontend) |
| Domain | Variable `ANDY_DOMAIN`, Standard **`andy.internal`** (nur im Heimnetz); öffentlich über einen **Cloudflare Tunnel** (`swarm/tunnel.yml`), `admin.<Domain>` nur im Heimnetz |
| Namensauflösung | vorerst über die **hosts-Datei** der einzelnen Geräte |
| HTTPS | eigene CA mit **step-ca** im Stack; Traefik bezieht und erneuert Zertifikate per **ACME** von step-ca (auf drei Knoten ein Zertifikat für ein Jahr) |
| Identity Provider | **Keycloak** läuft im Andy-Stack |
| Datenbank | **eine PostgreSQL-Instanz** (auf drei Knoten eine aktive mit zwei Kopien); getrennte Datenbanken für Andy und Keycloak; in der Andy-Datenbank **ein Schema je Mandant** |

## Repository-Struktur

Monorepo mit Backends (je ein Top-Level-Ordner), zwei Frontends und der Infrastruktur:

```
.
├── AGENTS.md        # Diese Datei – Regeln für Agenten (weitere AGENTS.md in swarm/, frontend/, admin-frontend/, e2e/, andy-admin/)
├── ROADMAP.md       # Reihenfolge, Stand und erledigte Schritte
├── backlog/         # Offene Aufgaben (Backlog.md, eine Markdown-Datei je Aufgabe)
├── docs/            # java-conventions.md – Regeln für die Java-Services
├── README.md        # Projektbeschreibung für Menschen
├── LICENSE          # MIT-Lizenz
├── V1.md, LOCAL.md, TENANCY.md, ASK.md  # Entscheidungen und Entwürfe (nur bei Fragen dazu lesen)
├── swarm/           # Docker-Stack-Dateien (infrastructure.yml, postgres.yml, kafka.yml, andy.yml, andy-admin.yml, …) und Configs/Skripte
├── andy/            # Der Service: modularer Monolith mit Mandanten (Spring Boot, Maven, Jib), Port 7091
├── andy-admin/      # Verwaltung der Mandanten durch den Betreiber, Port 7092
├── andy-local/      # Lokale Ausgabe: startet andy mit eingebettetem PostgreSQL, ein Port (7090)
├── desktop/         # Hülle der lokalen Ausgabe (Electron), startet andy-local
├── e2e/             # E2E-Tests (Playwright) mit eigener Test-Umgebung (Docker Compose)
├── admin-frontend/  # Frontend des Betreibers für andy-admin (wie frontend/), Port 5174
└── frontend/        # React-Frontend (Vite, npm, nginx-Image: Dockerfile, nginx/)
    ├── docs/        # Visuelle Planung: Wireframes (SVG) und Festlegungen zum Aufbau der Anwendung
    └── src/
        ├── api/     # Generierte Wrapper (eingecheckt, nicht manuell bearbeiten)
        └── ui/      # Wiederverwendbare, fachneutrale UI-Komponenten auf Basis von Bulma
```

Bei neuen Top-Level-Verzeichnissen diese Übersicht aktualisieren.

## Aufgaben (Backlog.md)

Offene Aufgaben liegen **nur** in `backlog/`, verwaltet mit [Backlog.md](https://backlog.md) (npm-Paket `backlog.md`, CLI
`backlog`, eingerichtet mit Version 1.57.4, Node 24). Je Aufgabe eine Markdown-Datei unter `backlog/tasks/`; die Dateien
werden nur über die CLI angelegt und geändert, nicht von Hand.

```bash
backlog task list --plain                        # offene Aufgaben
backlog task <id> --plain                        # Aufgabe lesen
backlog task create "Titel" -d "Beschreibung"    # neue Aufgabe
backlog task edit <id> -s "In Progress"          # Status: To Do, In Progress, Done
```

- Eine Aufgabe anlegen heißt **nicht**, sie umzusetzen: Umsetzung weiter nur mit ausdrücklichem Auftrag (Grundprinzip 3).
- Aufgaben auf **Deutsch**; Verweise auf Entwürfe (z. B. `V1.md`) in der Beschreibung.
- Labels: `v1` (Version 1) bzw. `v0` (Bestand), dazu `klärung` (offene Entscheidung) oder `idee`. Offene Punkte in Dokumenten
  verweisen auf die Aufgabe (`TASK-<n>`) statt `_TODO_` zu tragen.

## Entwicklungsablauf

### Setup, Build, Test

Setup des Stacks auf dem Server (erster und jeder weitere Start): `./setup.sh` (Wurzelverzeichnis, siehe README).

Alle Projekte und ihre Images auf einmal: `./build.sh [--skip-tests] [projekt …]` (Wurzelverzeichnis; neue Backends
dort in `BACKENDS` eintragen).

Backends (Beispiel `andy`, benötigt Java 25 oder neuer und Docker für Testcontainers):

```bash
# im Hauptverzeichnis des Repositorys

# Bauen, testen, Coverage prüfen (Service und die Module, die er braucht)
./mvnw -pl andy -am verify

# OpenAPI-Spezifikation neu erzeugen (schreibt andy/openapi.yaml, openapi-local.yaml und kafka-api.yaml)
./mvnw -pl andy -am verify -Popenapi

# Docker-Image lokal bauen (Jib) -> andy:<version> und andy:latest
./mvnw -pl andy -am package jib:dockerBuild
```

Lokal starten: Profil `local` ist Standard; das DB-Passwort kommt aus der Umgebungsvariable
`SPRING_DATASOURCE_PASSWORD` (Spring-Standardnamen, keine Platzhalter in den yml-Dateien).

Frontend (benötigt Node 24, siehe `frontend/.nvmrc`):

```bash
cd frontend
npm ci && npm run lint && npm run coverage && npm run build
npm run dev   # http://localhost:5173
```

API-Wrapper aller Backends aus `<backend>/openapi.yaml` neu generieren (schreibt
`frontend/src/api/<backend>/schema.d.ts`; einzeln per `npm run generate:api:<backend>`):

```bash
cd frontend && npm run generate:api
```

E2E-Tests (benötigen Docker, Java 25 oder neuer und Node 24; Details in `e2e/README.md`):

```bash
cd e2e && npm ci && npx playwright install chromium && npm test
```

Vor jedem Commit müssen Build, Tests und Linter (sofern vorhanden) grün sein.

### Tests

- Neue Funktionalität bekommt Tests; Bugfixes einen Regressionstest.
- Integrationstests gegen echte Abhängigkeiten über Testcontainers statt Mocks, wo sinnvoll.
- Tests niemals deaktivieren oder überspringen, nur um eine Pipeline grün zu bekommen.

## Code-Konventionen

- **Sprache im Code:** **Englisch**. Kommentare sind Teil des Codes und daher **immer Englisch** – das gilt für
  alle Kommentare (auch Javadoc, TODO-Kommentare und die `given`/`when`/`then`-Kommentare in Tests) sowie für
  Bezeichner und Commit-Messages.
- **Sprache der Dokumentation:** Deutsch oder Englisch – innerhalb eines Dokuments konsistent bleiben.
- Formatierung und Stil folgen dem jeweiligen Standard-Formatter/Linter des Stacks.
- **Code muss für Menschen gut lesbar sein.** Kommentare veralten schnell und werden daher **nur** gesetzt, wenn der
  Code selbst wirklich zu kompliziert ist, um ohne Erklärung verstanden zu werden. Dann erklären sie das *Warum*.
  Ausnahme: die `given`/`when`/`then`-Kommentare in Tests.
- Keine toten Code-Pfade, auskommentierten Blöcke oder Debug-Ausgaben committen.

## Git & Commits

- Nicht direkt auf `main` arbeiten; Feature-Branches verwenden.
- **Nach dem Merge eines PRs immer einen neuen Branch erstellen.** Auf dem Branch eines gemergten PRs wird nicht
  weitergearbeitet, und er wird auch nicht neu aufgesetzt. Neue Arbeit beginnt immer auf einem **neuen Branch vom
  aktuellen `main`**. Grund: Beim Merge können neue Commit-IDs entstehen (z. B. „Rebase and merge“); weitere
  Commits auf dem alten Branch führen dann zu Merge-Konflikten mit inhaltlich bereits übernommenen Änderungen,
  und das Neu-Aufsetzen erfordert einen Force-Push.
- Commit-Messages **immer** nach [Conventional Commits](https://www.conventionalcommits.org/):
  `<type>(<optional scope>): <description>`, Beschreibung im Imperativ, Englisch, kleingeschrieben.
  - Typen: `feat`, `fix`, `docs`, `style`, `refactor`, `perf`, `test`, `build`, `ci`, `chore`, `revert`
  - Scopes: Name des Backends (z. B. `andy`), `frontend`, `api`, `ui`, `e2e` (bei Bedarf erweitern)
  - Breaking Changes mit `!` nach dem Typ/Scope und/oder `BREAKING CHANGE:` im Footer kennzeichnen.
  - Beispiele: `feat(frontend): add login page`, `fix(andy): handle empty response`, `docs: update AGENTS.md`
- Ein Commit = eine logische Änderung.
- Keine History von fremden Branches umschreiben; kein Force-Push ohne ausdrückliche Freigabe.
- Pull Requests nur auf ausdrücklichen Wunsch erstellen.

## Sicherheit

- Keine Secrets (API-Keys, Tokens, Passwörter, Client-Secrets, `.env`-Dateien) committen.
  Ausnahme: `frontend/.env.development`, `frontend/.env.production` und `frontend/.env.e2e` mit ausschließlich
  öffentlichen Werten; Testwerte der E2E-Umgebung (`e2e/`) sind keine Secrets.
- Neue Abhängigkeiten nur mit Begründung hinzufügen und auf Pflege/Lizenz prüfen.
- Externe Eingaben immer validieren.

## Pflege dieser Datei

Wenn ein Agent etwas lernt, das zukünftigen Agenten hilft (Build-Befehle, Fallstricke, Konventionen),
soll er die Dokumentation entsprechend ergänzen – knapp und konkret. Jedes Thema steht an **genau einer** Stelle:

- **Gilt für alle Services oder das ganze Projekt** (Arbeitsregeln, gemeinsame Architektur, Git, Sicherheit): in dieser Datei.
- **Gilt für alle Java-Services:** [docs/java-conventions.md](docs/java-conventions.md).
- **Gilt nur für das Frontend, die E2E-Tests oder den Betrieb:** `frontend/AGENTS.md`, `e2e/AGENTS.md`, `swarm/AGENTS.md`.
- **Gilt nur für einen Service** (Datenmodell, Besonderheiten): `<service>/AGENTS.md`; Zweck, Konfiguration und API in dessen `README.md`.
- **Reihenfolge, Stand und erledigte Schritte:** [ROADMAP.md](ROADMAP.md).
- **Offene Aufgaben:** `backlog/` (Backlog.md, siehe [Aufgaben](#aufgaben-backlogmd)).

Wird eine Datei verschoben oder umbenannt, die Verweise darauf (auch Anker wie `AGENTS.md#projekte`) im selben Commit anpassen.

# AGENTS.md

Leitfaden für KI-Agenten (Claude Code, Codex, Copilot u. a.), die an **Andy** arbeiten.
Diese Datei ist die zentrale Quelle für Arbeitsweise, Konventionen und die gemeinsame Architektur.
Sie wird gepflegt, sobald sich am Projekt etwas Wesentliches ändert. Was nur einen Teil betrifft, steht dort (siehe [Weitere Dokumente](#weitere-dokumente)).

> [!IMPORTANT]
> **Oberste Regel: Niemals Annahmen treffen.**
> Bei jeder Unklarheit – egal wie klein – **nachfragen** und **konkrete Vorschläge zur Auswahl** machen.
> Die Entscheidung trifft der Mensch; erst danach umsetzen. Details siehe [Grundprinzip 3](#grundprinzipien).

## Projektstatus

Andy ist eine **zentrale Anwendung zur Verwaltung des Alltags** – für **einen einzelnen Benutzer**.

Geplante Bereiche:

- Aufgaben & To-dos
- Termine & Kalender
- Einkauf & Haushalt
- Finanzen & Verträge

**Phase: Konzeption.** Das erste Feature ist festgelegt (siehe unten). Keine Fachfunktionen implementieren,
solange sie nicht ausdrücklich beauftragt sind.

Bisher existieren die Dokumentation, die Infrastruktur (`swarm/`), `andy-core` (manuelle Eingabe, Analyse per
Spring AI, Veröffentlichung der Elemente auf Kafka, Liste der letzten Eingaben mit Push-Signal), die Element-Services
`andy-task`, `andy-alert`, `andy-note` und `andy-appointment` (Verarbeitung der Core-Events, REST-Endpunkte),
`andy-mail` (E-Mail als zweite Quelle), `andy-kafka` (fremde Kafka-Cluster als Quelle), `andy-project` (Projekte), das
Frontend (Layout, Anmeldung, Schnelleingabe, Projekte, Aufgaben, Notizen, Warnungen, Termine; weitere Bereiche als Platzhalter) und die E2E-Tests (`e2e/`).

Reihenfolge und Stand (Schritte 1–15): **[ROADMAP.md](ROADMAP.md)**; offene Aufgaben: **[Backlog](#aufgaben-backlogmd)** (`backlog/`). Keiner dieser Schritte ist
ohne ausdrücklichen Auftrag umzusetzen; bei offenen Punkten keine Entscheidungen eigenmächtig treffen, sondern
Vorschläge zur Auswahl vorlegen (siehe Grundprinzip 3).

Betrieb: siehe Abschnitt [Betrieb](#betrieb) (Heimnetz, Docker Stack).

## Weitere Dokumente

Jedes Thema steht an genau **einer** Stelle; hier wird nur verwiesen.

| Datei | Inhalt |
|---|---|
| [ROADMAP.md](ROADMAP.md) | Reihenfolge, Stand und erledigte Schritte |
| `backlog/` | Offene Aufgaben (Backlog.md, siehe [Aufgaben](#aufgaben-backlogmd)) |
| [docs/java-conventions.md](docs/java-conventions.md) | Regeln für alle Java-Services (Pakete, Entities, Schichten, DTOs, Tests) |
| [frontend/AGENTS.md](frontend/AGENTS.md) | Regeln für das Frontend (React, Stores, i18n, Tests) |
| [admin-frontend/AGENTS.md](admin-frontend/AGENTS.md) | Abweichungen des Frontends des Betreibers (Version 1) |
| [e2e/AGENTS.md](e2e/AGENTS.md) | Regeln für die E2E-Tests |
| [swarm/AGENTS.md](swarm/AGENTS.md) | Betrieb im Detail: Stack-Dateien, Secrets, Kafka-Sicherheit, Keycloak, Zertifikate |
| `andy-task`, `andy-alert`, `andy-note`, `andy-appointment`, `andy-project`, `andy-admin` (`<service>/AGENTS.md`) | Datenmodell und Besonderheiten des jeweiligen Services |
| `<service>/README.md` | Zweck, Konfiguration, API und Betrieb des Services |
| [TENANCY.md](TENANCY.md) | Entwurf zu Mandantenfähigkeit (Andy als Service für Dritte); **nur bei Fragen dazu lesen** |
| [ASK.md](ASK.md) | Entwurf „Fragen an Andy“ (neuer Service `andy-ask`, KI beantwortet Fragen mit den vorhandenen Daten); **nur bei Fragen dazu lesen** |
| [V1.md](V1.md) | Entwurf zu Version 1 (Mandanten als Gruppen, ein Service `andy` mit Ereignisbus, Quellen und Ziele je Benutzer); **nur bei Fragen dazu lesen** |
| [LOCAL.md](LOCAL.md) | Entwurf zur lokalen Ausgabe (Andy als Desktop-Paket ohne Server); **nur bei Fragen dazu lesen** |

### Backends und ihr Zweck

| Backend | Zweck | Details |
|---|---|---|
| `andy-core` | **Event-Analyse:** empfängt Events aus unterschiedlichen Quellen, analysiert sie per **Spring AI** und entscheidet, welche neuen Elemente (z. B. Aufgabe, Alert) bzw. Events daraus entstehen. | [andy-core/README.md](andy-core/README.md) |
| `andy-task` | **Aufgaben:** verarbeitet die Aufgaben-Events von `andy-core` (`andy_core_task`), speichert sie als eigene Aufgaben, bietet List-, Detail- und Update-Endpunkte und veröffentlicht jede Änderung auf `andy_task_task`. | [andy-task/README.md](andy-task/README.md) |
| `andy-alert` | **Warnungen:** verarbeitet die Alert-Events von `andy-core` (`andy_core_alert`); Status offen/bestätigt/behoben, Inhalte nicht bearbeitbar; veröffentlicht jede Änderung auf `andy_alert_alert`. | [andy-alert/README.md](andy-alert/README.md) |
| `andy-note` | **Notizen:** verarbeitet die Notiz-Events von `andy-core` (`andy_core_note`); bearbeiten, archivieren, wiederherstellen; veröffentlicht jede Änderung auf `andy_note_note`. | [andy-note/README.md](andy-note/README.md) |
| `andy-appointment` | **Termine:** verarbeitet die Termin-Events von `andy-core` (`andy_core_appointment`); bearbeiten, absagen, wiederherstellen; Listen nach Zeitraum und Monat; veröffentlicht jede Änderung auf `andy_appointment_appointment`. | [andy-appointment/README.md](andy-appointment/README.md) |
| `andy-project` | **Projekte:** Sammler je Lebensbereich (Status vorgeschlagen/aktiv/archiviert/abgelehnt); legt Projekte manuell an, bestätigt oder lehnt Vorschläge der KI ab und veröffentlicht jede Änderung auf `andy_project_project`; liest Vorschläge von `andy_core_project`. | [andy-project/README.md](andy-project/README.md) |
| `andy-kafka` | **Quelle Kafka:** liest die `dlt`-Topics fremder Kafka-Cluster (mehrere, je Cluster ein Lebensbereich, im Frontend ein-/ausschaltbar) und veröffentlicht jede Nachricht auf `andy_kafka_alert`; `andy-alert` legt daraus **direkt** (ohne `andy-core`) Warnungen an. | [andy-kafka/README.md](andy-kafka/README.md) |
| `andy-graph` | **Graph:** liest die Events der Element-Services und von `andy-project` und hält daraus einen Graphen (Knoten: Aufgaben, Notizen, Termine, Warnungen, Projekte, Tags und Tage je Lebensbereich; Kanten: Projekt, Tag, Tag des Datums); `GET /graph` mit Filtern und Knotenlimit; veröffentlicht nichts. | [andy-graph/README.md](andy-graph/README.md) |
| `desktop` | **Hülle der lokalen Ausgabe (Electron), gebaut mit `./build-desktop.sh`:** startet `andy-local`, Fenster mit Token, Tray, Benachrichtigungen, Geheimnisse im Schlüsselbund; kein Backend. | [desktop/README.md](desktop/README.md) |
| `andy-local` | **Lokale Ausgabe:** startet alle Services in einem Prozess (je Service ein Class Loader) mit eingebettetem PostgreSQL und einem Port (Gateway, 7090); kein Image. | [andy-local/README.md](andy-local/README.md) |
| `andy-platform` | **Bibliothek, kein Service:** gemeinsame Bausteine von Server- und lokaler Ausgabe (Modus, Ereignisbus, Authentifizierung); kein Port, kein Image. | [andy-platform/README.md](andy-platform/README.md) |
| `andy-admin` | **Version 1, Betreiber:** Mandanten anlegen, sperren, löschen (im Aufbau, siehe [V1.md](V1.md)); eigener Realm `andy-admin`, Spring Kafka direkt statt `platform`. | [andy-admin/README.md](andy-admin/README.md) |
| `andy-mail` | **Quelle E-Mail:** holt neue E-Mails der konfigurierten IMAP-Konten (TLS, nur lesend) und veröffentlicht sie auf `andy_mail_email`; keine REST-Endpunkte. | [andy-mail/README.md](andy-mail/README.md) |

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

### Backends (`andy-core/` und weitere)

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
| Service-Kommunikation | **Kafka** – Kommunikation zwischen Services **ausschließlich** über Kafka |
| KI / Event-Analyse | **Spring AI 2.1.0** (in `andy-core`); **ein Anbieter je Lebensbereich** (Ollama, Anthropic Claude, OpenAI-kompatibel) über `app.ai.providers.<name>` (`type`, `base-url`, `model`, `api-key`) und `app.ai.areas.<BEREICH>`, kein Standard; die Modelle baut `andy-core` selbst (`ChatModelFactory`), die Auto-Konfiguration ist für alle Modellarten mit `none` abgeschaltet |
| Mapping | **MapStruct 1.6.3** (Mapper in `converter`); nicht gemappte Ziele brechen den Build ab (`-Amapstruct.unmappedTargetPolicy=ERROR` im `maven-compiler-plugin`), außer sie sind per `@Mapping(target = …, ignore = true)` ausdrücklich ausgenommen – z. B. `withId` aus `EntityWithId`, das MapStruct für einen Fluent-Setter hält |
| E-Mail | **Jakarta Mail** (`spring-boot-starter-mail`, Version von Spring Boot) und **jsoup 1.24.1** (HTML → Text) in `andy-mail` |
| Lombok | Version von Spring Boot verwaltet; **nur** `@Slf4j`, `@Builder(toBuilder = true)` und `@With` |
| Architekturtests | **ArchUnit 1.5.1** (`archunit-junit5`) |
| Testabdeckung | **JaCoCo**, **100 % in allen Zählern** (Instruction, Line, Branch, Complexity, Method, Class), Build bricht bei Unterschreitung ab |

- Backends werden primär in Java mit Spring Boot geschrieben. Abweichungen nur nach Rücksprache.
- **Mehrere Backends:** Andy besteht aus mehreren Backends. Das erste ist **`andy-core`**.
  - Jedes Backend liegt in einem **eigenen Ordner auf oberster Ebene**, benannt nach dem Service (z. B. `andy-core/`).
  - **Benennung:** `artifactId` = Ordnername (z. B. `andy-core`), Java-Paket = `de.kirchrath.andy.` + Service-Name
    ohne `andy-` (z. B. `de.kirchrath.andy.core`).
  - Jedes Backend ist ein **Maven-Modul mit eigener `pom.xml`** (Parent ist Spring Boot, keine gemeinsame Parent-POM). Die
    `pom.xml` im Hauptverzeichnis fasst alle Module zu einem **Reaktor** zusammen; gebaut wird mit dem **einen** `mvnw` im
    Hauptverzeichnis: `./mvnw -pl andy-task -am verify` baut den Service und die Module, die er braucht (z. B. `andy-platform`,
    das, was Server- und lokale Ausgabe gemeinsam haben, siehe [LOCAL.md](LOCAL.md)). Services haben keinen eigenen `mvnw`.
  - Jedes Backend bekommt einen **eigenen festen Port** (siehe [Services & Ports](#services--ports)),
    damit alle Services lokal gleichzeitig laufen können.
  - Neue Backends in der Port-Tabelle, der Repository-Struktur und im Stack eintragen.
  - **Services bleiben eigenständig, Gemeinsames liegt in `andy-platform`:** Jeder Service hat weiterhin eigene `Application`,
    eigene Konfiguration, eigenes Schema, eigenen Port und eigenes Image und hängt **nur von `andy-platform`**, nie von einem anderen
    Service ab (Kommunikation weiter ausschließlich über Events, siehe unten). Was die Server- und die lokale Ausgabe
    unterscheidet, steht **hinter einer Schnittstelle** mit einer Umsetzung je Ausgabe und gehört nicht in die Fachlogik: Ereignisbus
    (`EventPublisher`, `@EventHandler`) und Authentifizierung (`AndySecurityAutoConfiguration`) liefert `andy-platform`; die
    Anbieter der KI (`AiProviders`, `andy-core`) und die Mail-Konten (`MailSources`, `andy-mail`) liegen im jeweiligen Service.
    Services schreiben **keine eigene `SecurityConfig`**, es sei denn, sie brauchen Besonderes. Neue Bausteine, die beide Ausgaben
    brauchen, kommen mit Tests gegen beide Umsetzungen nach `andy-platform`.
- **Kommunikation zwischen Services:** Backends kommunizieren untereinander **immer und ausschließlich
  über Kafka**. Keine direkten REST- oder sonstigen synchronen Aufrufe zwischen Backends.
  Das Frontend ruft die Backends weiterhin über den generierten REST-Wrapper auf (siehe [Frontend](frontend/AGENTS.md)).
  - **Topic-Namen:** `andy_<erzeuger>_<inhalt>` – `<erzeuger>` ist der Service, der in das Topic schreibt
    (Service-Name ohne `andy-`), `<inhalt>` der Inhalt; beides **Englisch**, kleingeschrieben.
    Beispiele: `andy_mail_email` (ein Mail-Service liefert E-Mails), `andy_core_task` (`andy-core` erzeugt Aufgaben).
    Retry-Topics: `andy_<konsument>_<inhalt>_retry` (z. B. `andy_core_email_retry`), Dead-Letter-Topic je Service:
    `andy_<konsument>_dlt` (z. B. `andy_core_dlt`).
  - **Topic-Namen kommen immer aus der `application.yml`** (z. B. `app.kafka.topics.<inhalt>`), nie aus dem Code.
  - **Über den Ereignisbus von `andy-platform`:** Services senden mit `EventPublisher.publish(topic, key, event)` und
    empfangen mit `@EventHandler(topics = …)`; sie nutzen weder `KafkaTemplate` noch `@KafkaListener` direkt. Die Server-Ausgabe
    setzt das auf Kafka um (`@EventHandler` ist ein `@KafkaListener`, Retry- und Dead-Letter-Topics bleiben je Service in
    `KafkaConfig`), die lokale Ausgabe (siehe [LOCAL.md](LOCAL.md)) auf einen Ereignisbus im Prozess.
  - **Typisiert senden:** Kafka-Key ist die ID, Value-Serializer JSON
    (ohne Typ-Header; der Typ ergibt sich aus dem Topic und der Property `type`). Alle veröffentlichten Events implementieren ein
    **sealed Interface** (z. B. `ElementEventDto`) mit `UUID id()`; der Kafka-Key ist immer `id()` des Events.
    Das Interface trägt den Discriminator **`type`** (Werte = Namen des zugehörigen DTO-Enums, als Konstanten in
    `<Enum>.Constants`) per `@JsonTypeInfo`/`@JsonSubTypes` sowie `@Schema(oneOf, discriminatorProperty,
    discriminatorMapping)`, damit Typ und Untertypen in `kafka-api.yaml` veröffentlicht werden.
    **Ausnahme:** Veröffentlicht ein Service nur **eine Event-Art je Topic** (z. B. `andy-task` mit `TaskEventDto` auf
    `andy_task_task`), entfallen sealed Interface und `type`; gesendet wird dann das `<Event>Dto` selbst.
  - **Kafka-API:** Jeder Service, der per Kafka veröffentlicht, erzeugt im `GenerateOpenApiTest` zusätzlich
    **`<backend>/kafka-api.yaml`** (OpenAPI) mit allen veröffentlichten DTOs und dem Topic je Event (eingecheckt).
    Jedes Feld dieser DTOs trägt `@Schema(requiredMode = …)` (`REQUIRED` bzw. `NOT_REQUIRED`).
  - **Events anderer Services konsumieren:** Die DTOs werden **nicht von Hand geschrieben**, sondern aus der
    `kafka-api.yaml` des erzeugenden Services generiert. Dessen `GenerateOpenApiTest` kopiert die Datei zusätzlich
    nach **`<konsument>/src/main/resources/kafka-api/<erzeuger>.yaml`** (eingecheckt; Liste der Kopien im Test).
    Der Konsument generiert daraus beim Build per **openapi-generator-maven-plugin** (Generator `spring`, nur Modelle,
    nur die benötigten per `modelsToGenerate`) Klassen im Package **`dto.<erzeuger ohne andy->`**
    (z. B. `de.kirchrath.andy.task.dto.core`). Ändert sich ein Event, im selben Commit Spec und Kopien erneuern.
- **Element-Services** (je Element-Art ein Service, z. B. `andy-task`): <a id="element-services"></a>
  - **Projection:** Jedes eingehende Event von `andy-core` landet zuerst in einer Projection-Entität
    `Core<Element>Projection(id, core<Element>Id, version)`, z. B. `CoreTaskProjection(id, coreTaskId, version)`.
    `version` ist hier die **Version des Core-Events** (`audit.version`) – bewusste Ausnahme von der
    Entitäten-Regel: die Projection hat **kein eigenes Optimistic Locking** und **keine Audit-Felder**
    (`createdDate`, `lastModifiedDate`), da sie nur doppelte oder veraltete Verarbeitung verhindert. Nur Events mit
    **neuerer Version** als der gespeicherten werden weiterverarbeitet, ältere und gleiche werden verworfen.
  - **Eigene Entität:** Danach entsteht bzw. ändert sich die Entität des Services mit Herkunft, z. B.
    `Task(id, source = CORE, sourceId = coreTaskId, …)`.
  - **Bearbeitet-Kennzeichen:** Die Entität hat ein Feld **`edited`**, das ein Update-Endpunkt auf `true` setzt.
    Eine neuere Core-Version **überschreibt nur unbearbeitete** Entitäten; bei bearbeiteten wird sie nur in der
    Projection vermerkt.
  - **Eigene Events:** Nach dem Anlegen und **jeder Änderung** veröffentlicht der Service den vollständigen Stand
    (`<Element>EventDto(id, audit, data)`, Key = eigene ID, nach dem Commit) auf `andy_<service>_<inhalt>`,
    z. B. `andy_task_task`.
  - **REST:** List-Endpunkt, Detail-Endpunkt und Update-Endpunkte (für `andy-task`: `PUT /tasks/{id}` mit
    Optimistic Locking über `version` → `409` bei Konflikt, `POST /tasks/{id}/complete` und `/reopen`).
- **Datenmodell der Element-Services:** je Service in dessen `AGENTS.md` ([`andy-task`](andy-task/AGENTS.md),
  [`andy-alert`](andy-alert/AGENTS.md), [`andy-note`](andy-note/AGENTS.md),
  [`andy-appointment`](andy-appointment/AGENTS.md)).
- **Lebensbereiche:** <a id="lebensbereiche"></a> Jede Eingabe und jedes daraus entstandene Element gehört zu genau
  einem Lebensbereich: Enum `LifeArea` (Entität) bzw. `LifeAreaDto` mit `PERSONAL` und `WORK`, Feld/Spalte `area`, in
  **jedem** Service als eigener Enum (neue Werte in allen Services im selben Commit). Bestimmt wird er bei der Eingabe
  (manuell Pflichtfeld, E-Mail-Konten Pflichtangabe `area` im Secret) und ist danach **unveränderlich**: Element-
  Services setzen ihn nur beim Anlegen aus dem Core-Event, weder Update-Endpunkte noch neuere Core-Versionen ändern ihn.
  `andy-core` veröffentlicht ihn als `area` im Element-Event (nicht in `…EventDataDto`, das ist auch das KI-Schema),
  Element-Services in `data`. Alle List-Endpunkte filtern optional nach einem oder mehreren Bereichen
  (`?area=A&area=B`; Repository-Methoden mit `…AreaIn(Collection<LifeArea>)`; ohne Filter alle Werte). Bestand vor der
  Einführung: `WORK`. `andy-core` analysiert jede Eingabe nur mit dem KI-Anbieter ihres Bereichs (`AreaChatClients`).
- **Tags:** <a id="tags"></a> Aufgaben, Notizen, Termine und Warnungen tragen `tags` (Liste kurzer, kleingeschriebener Texte,
  höchstens 30 Zeichen, ohne Duplikate). `andy-core` bekommt höchstens 5 vorgeschlagene Tags im Analyse-Aufruf (Feld `tags` der
  `…EventDataDto`, normalisiert in `ElementTags`; die bekannten Tags des Bereichs stehen im Prompt, Tabelle `core_tag`) und
  veröffentlicht sie in `data.tags`. Die Element-Services speichern sie in einer eigenen Tabelle `<element>_tag` (Klasse
  `<Element>Tags`, `@Transient`-Liste an der Entität), ersetzen sie bei einer neueren Core-Version nur bei unbearbeiteten
  Elementen (Warnungen immer), ändern sie über `PUT` (Aufgaben, Notizen, Termine: Feld `tags`, zählt als Bearbeitung;
  Warnungen: `PUT /alerts/{id}/tags`) und filtern ihre Listen per `?tag=` (dynamische Abfrage mit Spring Data Criteria, keine
  eigene `@Query`); `GET /<elemente>/tags` liefert die benutzten Tags des Bereichs. `andy-core` konsumiert die Events der vier Element-Services
  (`andy_task_task`, `andy_note_note`, `andy_appointment_appointment`, `andy_alert_alert`, Handler `ElementEventHandler`) und lernt daraus alle
  Tags je Lebensbereich, auch die eigenen des Benutzers (je ein Retry-Topic: `andy_core_task_changes_retry`, `andy_core_note_changes_retry`, `andy_core_appointment_changes_retry`, `andy_core_alert_changes_retry`).
- **Projekte:** <a id="projekte"></a> Sammler je Lebensbereich (`PROPOSED`, `ACTIVE`, `ARCHIVED`, `REJECTED`), ein Element hat höchstens ein
  Projekt seines Bereichs; Regeln und Ablauf in [`andy-project/AGENTS.md`](andy-project/AGENTS.md).
- **Herkunft der Elemente:** `andy-core` veröffentlicht im Element-Event `origin` (`ElementOriginDto`: `source` =
  `MANUAL` oder `MAIL`, bei E-Mails `from` und `subject`; aus `OutboundEvent.origin_*`, gesetzt aus der Eingabe). Die
  Element-Services speichern es beim Anlegen (`origin_source`, `origin_from`, `origin_subject`), ändern es nie und liefern
  es in `data.origin`; das Frontend zeigt es in der Karte „Herkunft“ der Details (`ElementOrigin`).
- **Quell-Services** (z. B. `andy-mail`): liefern Rohdaten an `andy-core` (`andy_<quelle>_<inhalt>`); `andy-core`
  speichert sie als `InboundEvent` mit `source` und `source_id` (ID des Quell-Events, doppelte werden ignoriert) und
  analysiert sie wie manuelle Eingaben. Die Analyse-Eingabe je Quelle baut `InboundEventReader`.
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
- **Docker-Image:** Jedes Backend stellt **immer** ein Docker-Image bereit, gebaut mit Jib.
  - Kein eigenes `Dockerfile` für Backends; die Image-Konfiguration liegt in der `pom.xml`.
  - Images werden **lokal** in den Docker-Daemon gebaut (`jib:dockerBuild`), nur für `linux/amd64`.
    Keine Registry konfigurieren (siehe [Betrieb](#betrieb)).
- **Datenbank:** Alle Backends nutzen dieselbe Andy-Datenbank, aber jedes Backend hat ein **eigenes Schema**.
  Schemaänderungen ausschließlich über neue Flyway-Migrationen; bestehende Migrationen nie ändern.
- **CORS:** Lokal ruft das Frontend die Backends direkt auf; die Backends erlauben daher lokal CORS für
  `http://localhost:5173`. In Produktion ist kein CORS nötig (gleiche Origin über Traefik).
  Damit Spring die gleiche Origin hinter Traefik erkennt, werten alle Backends die `X-Forwarded-*`-Header aus
  (`server.forward-headers-strategy: framework`); sonst gilt jedes POST/PUT und der WebSocket-Handshake von
  `https://andy.internal` als fremde Origin (`403`). Jeder Controller-Test sichert das mit einem weitergeleiteten
  Request ab (`thatARequestForwardedByTraefikFromTheOwnHttpsOriginShouldResultIntoNoCorsRejection`).
  Den **WebSocket-Handshake** leitet Traefik mit `X-Forwarded-Proto: wss` weiter; die errechnete URL (`wss://…`) passt
  dann nie zur Origin `https://andy.internal`. Deshalb erlaubt das Profil `prod` die eigene Origin ausdrücklich
  (`app.cors.allowed-origins: https://andy.internal`), die E2E-Umgebung `http://localhost:7180`. Die
  `*NotificationIntegrationTest`s prüfen einen so weitergeleiteten Handshake.


### Regeln für Java-Services

Pakete, Entities, Converter und Architekturregeln, Service-Schichten, Fehlerbehandlung, DTOs, OpenAPI, Konfiguration und
Tests der Java-Services stehen in **[docs/java-conventions.md](docs/java-conventions.md)**.

### Frontend (`frontend/`) <a id="frontend-frontend"></a>

Regeln für das React-Frontend: **[frontend/AGENTS.md](frontend/AGENTS.md)**.

### Ende-zu-Ende

Regeln für die E2E-Tests: **[e2e/AGENTS.md](e2e/AGENTS.md)**.

## Services & Ports

Jeder Service hat einen festen lokalen Port, damit alle gleichzeitig gestartet werden können.
Ports für Backends werden **ab 7080 fortlaufend** vergeben (7080 ist durch Keycloak belegt).

| Service | Port lokal | Pfad-Präfix (Produktion) |
|---|---|---|
| Frontend (Vite-Dev-Server) | 5173 | `/` |
| `admin-frontend` (Vite-Dev-Server, Version 1) | 5174 | `/` auf `admin.andy.internal` |
| PostgreSQL | 7432 | – |
| Kafka | 7094 | – |
| Keycloak | 7080 | `/auth` (Keycloak mit relativem Pfad `/auth` konfiguriert, **ohne** StripPrefix) |
| `andy-core` | 7081 | `/api/andy-core` |
| `andy-task` | 7082 | `/api/andy-task` |
| `andy-alert` | 7083 | `/api/andy-alert` |
| `andy-note` | 7084 | `/api/andy-note` |
| `andy-appointment` | 7085 | `/api/andy-appointment` |
| `andy-mail` | 7086 | `/api/andy-mail` |
| `andy-project` | 7087 | `/api/andy-project` |
| `andy-kafka` | 7088 | `/api/andy-kafka` |
| `andy-graph` | 7089 | `/api/andy-graph` |
| `andy-local` (Gateway der lokalen Ausgabe) | 7090 | `/api/andy-<service>` (ein Port für alle Services) |
| `andy` (Version 1, siehe [V1.md](V1.md)) | 7091 | `/api/andy` |
| `andy-admin` (Version 1, im Aufbau) | 7092 | `/api/andy-admin` |
| _nächstes Backend_ | 7093 | `/api/<backend-name>` |

## Betrieb

Andy läuft im **Heimnetz** als **Docker Stack** (Docker Swarm, `docker stack deploy`) auf **einem Knoten**. Stack-Dateien,
Secrets, Kafka-Sicherheit, Keycloak und Zertifikate im Detail: **[swarm/AGENTS.md](swarm/AGENTS.md)**.

| Thema | Entscheidung |
|---|---|
| Orchestrierung | Docker Stack (Swarm), **ein Knoten** |
| Architektur | nur **`linux/amd64`** |
| Container-Registry | **keine** – Images werden lokal auf dem Knoten gebaut |
| Reverse Proxy | **Traefik** im Stack (Routing über Service-Labels; `/api/<backend-name>` an das jeweilige Backend **mit StripPrefix**, alles andere ans Frontend) |
| Domain | **`andy.internal`** (nur im Heimnetz) |
| Namensauflösung | vorerst über die **hosts-Datei** der einzelnen Geräte |
| HTTPS | eigene CA mit **step-ca** im Stack; Traefik bezieht und erneuert Zertifikate per **ACME** von step-ca |
| Identity Provider | **Keycloak** läuft im Andy-Stack |
| Datenbank | **eine PostgreSQL-Instanz**; getrennte Datenbanken für Andy und Keycloak; in der Andy-Datenbank **ein Schema pro Backend** |

## Repository-Struktur

Monorepo mit mehreren Backends (je ein Top-Level-Ordner) und einem Frontend:

```
.
├── AGENTS.md        # Diese Datei – Regeln für Agenten (weitere AGENTS.md in swarm/, frontend/, e2e/ und einigen Services)
├── ROADMAP.md       # Reihenfolge, Stand und erledigte Schritte
├── backlog/         # Offene Aufgaben (Backlog.md, eine Markdown-Datei je Aufgabe)
├── docs/            # java-conventions.md – Regeln für die Java-Services
├── README.md        # Projektbeschreibung für Menschen
├── LICENSE          # MIT-Lizenz
├── V1.md            # Entwurf zu Version 1 (nur bei Fragen dazu lesen)
├── swarm/           # Docker-Stack-Dateien (infrastructure.yml, kafka.yml, <backend>.yml) und Configs/Skripte
├── andy-core/       # Erstes Backend: Event-Analyse (Spring Boot, Maven, Jib), Port 7081
├── andy-task/       # Aufgaben: verarbeitet Aufgaben-Events von andy-core, Port 7082
├── andy-alert/      # Warnungen: verarbeitet Alert-Events von andy-core, Port 7083
├── andy-note/       # Notizen: verarbeitet Notiz-Events von andy-core, Port 7084
├── andy-appointment/ # Termine: verarbeitet Termin-Events von andy-core, Port 7085
├── andy-project/    # Projekte: REST, Vorschläge von andy-core, Port 7087
├── andy-mail/       # Quelle E-Mail: holt neue E-Mails per IMAP, Port 7086
├── andy-kafka/      # Quelle Kafka: liest dlt-Topics fremder Cluster, Port 7088
├── andy-graph/      # Graph: Elemente, Projekte, Tags und Tage als Knoten, aus den Events der Services, Port 7089
├── desktop/         # Hülle der lokalen Ausgabe (Electron), startet andy-local
├── andy-local/      # Lokale Ausgabe: alle Services in einem Prozess, eingebettetes PostgreSQL, ein Port (7090)
├── andy-platform/   # Bibliothek (kein Service): Modus und Schnittstellen, die Server- und lokale Ausgabe gemeinsam haben
├── andy/            # Version 1: ein Service (modularer Monolith) mit Mandanten, Port 7091 (im Aufbau, siehe V1.md)
├── andy-admin/      # Version 1: Verwaltung der Mandanten durch den Betreiber, Port 7092 (im Aufbau)
├── <backend-name>/  # Weitere Backends nach demselben Muster
├── e2e/             # E2E-Tests (Playwright) mit eigener Test-Umgebung (Docker Compose)
├── admin-frontend/  # Version 1: Frontend des Betreibers für andy-admin (wie frontend/), Port 5174
└── frontend/        # React-Frontend (Vite, npm, nginx-Image: Dockerfile, nginx/)
    ├── docs/        # Visuelle Planung: Wireframes (SVG) und Festlegungen zum Aufbau der Anwendung
    └── src/
        ├── api/     # Generierte Wrapper, ein Unterordner pro Backend (eingecheckt, nicht manuell bearbeiten)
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

Backends (Beispiel `andy-core`, benötigt Java 25 oder neuer und Docker für Testcontainers):

```bash
# im Hauptverzeichnis des Repositorys

# Bauen, testen, Coverage prüfen (Service und die Module, die er braucht)
./mvnw -pl andy-core -am verify

# OpenAPI-Spezifikation neu erzeugen (schreibt andy-core/openapi.yaml)
./mvnw -pl andy-core -am verify -Popenapi

# Docker-Image lokal bauen (Jib) -> andy-core:<version> und andy-core:latest
./mvnw -pl andy-core -am package jib:dockerBuild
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
  - Scopes: Name des Backends (z. B. `andy-core`), `frontend`, `api`, `ui`, `e2e` (bei Bedarf erweitern)
  - Breaking Changes mit `!` nach dem Typ/Scope und/oder `BREAKING CHANGE:` im Footer kennzeichnen.
  - Beispiele: `feat(frontend): add login page`, `fix(andy-core): handle empty response`, `docs: update AGENTS.md`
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

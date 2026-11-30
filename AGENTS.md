# AGENTS.md

Leitfaden für KI-Agenten (Claude Code, Codex, Copilot u. a.), die an **Andy** arbeiten.
Diese Datei ist die zentrale Quelle für Arbeitsweise, Konventionen und Projektkontext.
Sie wird gepflegt, sobald sich am Projekt etwas Wesentliches ändert.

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
- Monitoring: Heimnetz & Server, Smart Home & Energie, Gesundheit & Gewohnheiten sowie Andy selbst
  (Logs, Metriken, Health-Checks)

**Phase: Konzeption.** Das erste Feature ist festgelegt (siehe unten). Keine Fachfunktionen implementieren,
solange sie nicht ausdrücklich beauftragt sind.

Bisher existieren die Dokumentation, die Infrastruktur (`swarm/`), `andy-core` (manuelle Eingabe, Analyse per
Spring AI, Veröffentlichung der Elemente auf Kafka, Liste der letzten Eingaben mit Push-Signal), die Element-Services
`andy-task`, `andy-alert`, `andy-note` und `andy-appointment` (Verarbeitung der Core-Events, REST-Endpunkte),
`andy-mail` (E-Mail als zweite Quelle), `andy-kafka` (fremde Kafka-Cluster als Quelle), `andy-project` (Projekte), das
Frontend (Layout, Anmeldung, Schnelleingabe, Projekte, Aufgaben, Notizen, Warnungen, Termine; weitere Bereiche als Platzhalter) und die E2E-Tests (`e2e/`).

Noch offen (bitte hier eintragen, sobald entschieden):

- **Reihenfolge / erstes Feature:** **Verarbeitung in `andy-core`** mit der manuellen Eingabe als erster Quelle,
  in kleinen, einzeln beauftragten Schritten:
  1. Kafka im Stack (`swarm/kafka.yml`) mit TLS, SASL/SCRAM und ACLs (erledigt)
  2. Eingang: REST-Endpunkt für die manuelle Eingabe; eingehendes Event speichern (erledigt)
  3. Analyse per Spring AI (Entscheidung über den Element-Typ) (erledigt)
  4. Ausgang: erzeugte Elemente qualifizieren, speichern und auf `andy_core_<typ>` publizieren; `andy-core` im Stack (erledigt)
  5. Backend: List-Endpunkt in `andy-core` für die letzten Eingaben (Status und daraus entstandene Elemente) (erledigt)
  6. Frontend: Seite für die manuelle Eingabe (visuelle Planung in [frontend/docs](frontend/docs/README.md)),
     in Teilschritten:
     - 6a Grundgerüst mit Layout, Navigation und Platzhaltern (erledigt)
     - 6b Anmeldung: Realm `andy` per Realm-Import im Stack, Client fürs Frontend, OIDC mit
       `oidc-client-ts` + `react-oidc-context` (erledigt)
     - 6c Schnelleingabe mit Liste der letzten Eingaben, aufgeteilt in:
       - 6c-1 Push-Signal in `andy-core` per STOMP/WebSocket bei Statuswechsel einer Eingabe (erledigt)
       - 6c-2 Frontend: generierter API-Wrapper, MobX-Store, Seite und STOMP-Abonnement (erledigt)
     - 6d nginx-Image und `swarm/frontend.yml` (erledigt)
     - 6e E2E-Tests mit Playwright (erledigt)
  7. **Element-Services:** je Element-Art ein eigener Service, der die Events von `andy-core` verarbeitet
     (erste Verarbeitung: Speichern, siehe [Element-Services](#element-services)). Je Service ein eigener Schritt:
     - 7a `andy-task` (Vorlage für die weiteren), aufgeteilt in:
       - 7a-1 Service selbst: Consumer mit Retry/DLT, Projection, Aufgabe, Kafka-Event, Push, REST (erledigt)
       - 7a-2 Stack-Datei, Kafka-Benutzer und ACLs, Secrets, Betriebs-README, E2E-Umgebung (erledigt)
       - 7a-3 Frontend: Seiten „Aufgaben“ (Liste) und Details/Bearbeiten, fachliche E2E-Tests (erledigt;
         Planung in [frontend/docs](frontend/docs/README.md#aufgaben-schritt-7a-3))
     - 7b `andy-alert` und `andy-note` mit Stack, Frontend-Bereichen „Warnungen“ und „Notizen“ und E2E-Tests
       (erledigt; Planung in [frontend/docs](frontend/docs/README.md#warnungen-und-notizen-schritt-7b))
     - 7c `andy-appointment` mit Stack, Frontend-Bereich „Termine“ (Liste und Monat) und E2E-Tests (erledigt;
       Planung in [frontend/docs](frontend/docs/README.md#termine-schritt-7c))
  8. Weitere Quellen; `andy-core` ordnet nur ein und verteilt weiter:
     - 8a **E-Mail per IMAP** (erledigt): ein Service `andy-mail` für alle Anbieter (Adapter je Zugriffsart statt eines
       Services je Anbieter); Konten mit App-Passwort im Secret `mail_accounts_v<n>`, Host/Port je Konto (Standard
       Gmail); Abruf jede Minute, nur neue E-Mails im Posteingang (kein Nachholen); Kopf, Text und Anhangsnamen;
       `andy-core` liest `andy_mail_email`, „Letzte Eingaben“ zeigt alle Quellen (`GET /inbound-events`).
     - 8b **Outlook (Microsoft-365-Arbeitskonto)** (erledigt): IMAP mit Passwort geht nicht mehr und OAuth braucht eine
       App-Registrierung der IT. Stattdessen schreibt das Chrome-Plugin [outlook-plugin](outlook-plugin/README.md)
       („An Andy“ im geöffneten Outlook im Web, liest nur die Anzeige, nutzt nie die Anmeldung) die E-Mail als
       Textdatei in ein Verzeichnis dieses Rechners; `andy-mail` nimmt sie dort ab (Verzeichnis-Adapter, Format in
       [andy-mail/README.md](andy-mail/README.md#verzeichnis-outlook-plugin)), veröffentlicht sie wie jede E-Mail und
       löscht die Datei.
  9. **Zurückgestellt bis zum Schluss:** `andy-invoice` und `andy-contract` nach demselben Muster
     (Namen, Felder und Endpunkte je Service vor der Umsetzung klären).
  10. **Lebensbereiche** (siehe [Lebensbereiche](#lebensbereiche)):
      - 10a Bereich an Eingabe und allen Elementen, Weitergabe über Kafka, Anzeige und globaler Filter (erledigt)
      - 10b KI-Anbieter je Bereich (`app.ai.providers` + `app.ai.areas`, im Stack `personal`/`work`) (erledigt)
      - 10c Bereiche je Gerät ausblenden (Benutzermenü, nur im Browser gespeichert, kein Zugriffsschutz) (erledigt)
      - _TODO_ Priorisierung/Benachrichtigungen je Bereich: zurückgestellt, bis es ein Konzept für Benachrichtigungen
        gibt (Kanal: Browser-Push, E-Mail, Handy-App?).
      - _TODO_ weitere Bereiche (z. B. Familie, Hochprivat, Beruflich-Vertraulich, Beruflich-Privat).
  11. **Projekte** (erledigt, siehe [Projekte](#projekte); Entscheidungen im Gespräch festgelegt, Umsetzung als **ein PR**):
      - **Projekt:** einfacher Sammler mit Name, optionaler Beschreibung, Status (`VORGESCHLAGEN`, `AKTIV`,
        `ARCHIVIERT`, `ABGELEHNT`) und genau einem Lebensbereich; keine Unterprojekte, **nie löschen** (nur
        archivieren/ablehnen). Name nur innerhalb eines Bereichs eindeutig (ohne Beachtung der Schreibweise);
        Umbenennen nur solange nicht archiviert; archivierte Projekte lassen sich wieder aktivieren.
      - **Zuordnung:** ein Element hat höchstens ein Projekt aus **seinem eigenen Bereich**. Bestimmt wird es (1) bei
        der Schnelleingabe (optionales Feld, Vorrang), (2) durch die KI und (3) am Element; die Änderung zählt als
        Bearbeitung (`edited`; bei Warnungen eigener Endpunkt) und wird von neueren Analyse-Ergebnissen nicht
        überschrieben. Das Projekt lässt sich auch wieder entfernen.
      - **Neuer Service `andy-project` (Port 7087):** Projekte per REST (**manuell anlegen** – sofort `AKTIV`, mit Name,
        optionaler Beschreibung und Bereich –, bearbeiten, archivieren, Vorschläge bestätigen/ablehnen), veröffentlicht jede Änderung auf `andy_project_project`, liest Vorschläge von
        `andy_core_project` (Status `VORGESCHLAGEN`).
      - **andy-core:** hält eine Kopie der Projekte; die KI bekommt die aktiven und vorgeschlagenen Projekte des
        Bereichs der Eingabe (Name, Beschreibung) und wählt keins oder eins oder **schlägt ein neues vor**; Projektnamen
        gehen nur an den KI-Anbieter desselben Bereichs. Die Eingabe bekommt ein optionales `projectId`; Element-Events
        tragen es neben `area`.
      - **Element-Services:** speichern `projectId`, filtern Listen per `?project=` und halten eine kleine Kopie der
        Projekte (ID, Bereich, Status), um ein unbekanntes oder fremdes Projekt mit `400` abzulehnen; wird ein
        Vorschlag abgelehnt, entfernen sie die Zuordnung (archivierte Projekte behalten sie).
      - **Frontend:** Navigationspunkt „Projekte“ (Liste, Details, Vorschläge bestätigen/umbenennen/ablehnen),
        Formular „Neues Projekt“, Projektfeld in Schnelleingabe und Details, Filter und Projektmarke in allen Listen; Wireframes in
        [frontend/docs](frontend/docs/README.md) vor der Umsetzung, E2E-Tests.
  12. **Aufgaben mit Fälligkeit in „Termine“** (erledigt): Die Termine-Ansicht (Liste und Monat) zeigt Aufgaben mit
      Fälligkeit zusätzlich an, als Aufgabe markiert (Marke „Aufgabe“, Symbol, Link zur Aufgabe; erledigte
      durchgestrichen als „Aufgabe erledigt“). Es entstehen keine neuen Daten und kein neues Element;
      `andy-appointment` bleibt unverändert. `andy-task` bekommt dafür `GET /tasks/due` (Bereich, Projekt), das
      Frontend lädt die Aufgaben mit einem eigenen `DueTaskStore` (live über das Push-Signal von `andy-task`).
      Die Liste zeigt Aufgaben der nächsten 365 Tage (Kommend), der letzten 365 Tage inkl. überfälliger
      (Vergangen) oder beides (Alle); sie hängen nicht am Paging der Termine. Die Filter für Bereich und Projekt
      gelten auch für Aufgaben. Eine Fälligkeit um 00:00 Uhr zeigt „fällig“ statt einer Uhrzeit.
  13. _TODO_ **Ideen für später** (jeweils vor der Umsetzung klären und planen):
      - 13a **Wissensdatenbank:** alles, was im System ist, wird einer Wissensdatenbank für eine KI bereitgestellt
        (Bereichsgrenzen beachten: Daten eines Bereichs gehen nur an den KI-Anbieter desselben Bereichs).
      - 13b **Externer Kafka als Eingangskanal** (erledigt als Schritt 14).
      - 13c **Link in der Schnelleingabe:** besteht die Eingabe nur aus einem Link, wird die Seite gelesen und ihr Inhalt
        analysiert.
      - 13d **Tags:** alle Elemente können Tags haben; `andy-core` ermittelt sie per KI (höchstens 5), im jeweiligen
        Element-Service sind sie erweiterbar.
      - 13e **Graph:** ein System, das alle Daten als Graph darstellt; Beziehungen entstehen über Projekte, Daten
        (Datum) und Tags.
  14. **Kafka-Quellen** (erledigt; Entscheidungen im Gespräch festgelegt): Neuer Service **`andy-kafka`** (Port 7088) liest
      die Topics fremder Kafka-Cluster, die auf `dlt` enden, und macht aus jeder Nachricht eine **Warnung**.
      - **Cluster:** mehrere, im Secret `kafka_sources_v<n>` (`bootstrap-servers`, `area` Pflicht, `topic-pattern` optional,
        Standard `.*dlt$`, Kafka-Client-`properties` für Anmeldung/TLS); ein Cluster ist **im Frontend ein- und
        ausschaltbar** (Seite „Kafka-Quellen“, Zustand in der Datenbank von `andy-kafka`). Ein abgeschalteter Cluster
        wird nicht gelesen und macht beim Einschalten nach der letzten Bestätigung weiter.
      - **Lesen:** ein Consumer je Cluster (nur lesend, eigene Gruppe `andy-kafka`, neue Gruppe beginnt am Ende der
        Topics, neue passende Topics werden nach höchstens 30 s gefunden); Bestätigung erst nach dem Veröffentlichen.
      - **Event:** `andy_kafka_alert` (Cluster, Bereich, Topic, Partition, Offset, Schlüssel, Inhalt gekürzt, Fehler aus den
        DLT-Kopfzeilen von Spring); die ID ist aus Cluster/Topic/Partition/Offset fest, doppelte Nachrichten ergeben eine Warnung.
      - **andy-alert** liest `andy_kafka_alert` **direkt** (ohne `andy-core`, bewusste Abweichung vom Grundsatz „alles läuft
        über `andy-core`“) und legt je Nachricht eine Warnung an: Titel = Topic, Meldung = Fehler + Inhalt, betroffenes System
        = Cluster, Schwere `WARNING`, Herkunft `KAFKA` (Cluster und Topic); Quelle `KAFKA`.
  15. **Benachrichtigungen bei neuen Warnungen** (erledigt): Das Frontend zeigt für jede **neue** Warnung in einem sichtbaren
      Lebensbereich eine Benachrichtigung des Betriebssystems (Browser-Benachrichtigung, solange Andy geöffnet ist; auch im
      Vordergrund). Schalter im Benutzermenü je Gerät, die Freigabe fragt der Browser per Klick ab. Details in
      [frontend/docs](frontend/docs/README.md#benachrichtigungen-bei-neuen-warnungen). Web Push bei geschlossenem
      Browser ist nicht umgesetzt (_TODO_, braucht Service Worker, Push-Dienst und Schlüssel auf dem Server).

  Keiner dieser Schritte ist ohne ausdrücklichen Auftrag umzusetzen.

Betrieb: siehe Abschnitt [Betrieb](#betrieb) (Heimnetz, Docker Stack).

Weitere offene Punkte (_TODO_, nicht ohne Auftrag umsetzen):

- **Firefox meldet „Nicht sicher“** für `https://andy.internal`, obwohl das Root-Zertifikat importiert ist und die
  Kette mit `openssl s_client` als `0 (ok)` geprüft wird. Ursache noch unklar.

Bei offenen Punkten keine Entscheidungen eigenmächtig treffen, sondern Vorschläge zur Auswahl vorlegen (siehe Grundprinzip 3).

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
| `andy-mail` | **Quelle E-Mail:** holt neue E-Mails der konfigurierten IMAP-Konten (TLS, nur lesend) und veröffentlicht sie auf `andy_mail_email`; keine REST-Endpunkte. | [andy-mail/README.md](andy-mail/README.md) |

## Grundprinzipien

1. **Klein und nachvollziehbar.** Lieber mehrere kleine, fokussierte Änderungen als eine große.
2. **Erst verstehen, dann ändern.** Vor Änderungen den bestehenden Code und diese Datei lesen.
3. **Niemals Annahmen treffen.** Diese Regel gilt ausnahmslos – auch für scheinbar kleine Details wie Namen,
   Typen, Pfade, Versionen oder Standardwerte. Bei jeder Unklarheit **nachfragen** und **konkrete Vorschläge zur
   Auswahl** vorlegen (mit kurzer Begründung bzw. Vor- und Nachteilen, ggf. einer Empfehlung). Optionen werden
   **immer anklickbar zur Auswahl** angeboten (z. B. über einen Auswahl-Dialog), nicht als Text, den der Benutzer
   abtippen muss; freie Eingabe bleibt als zusätzliche Möglichkeit offen. Die Entscheidung
   trifft der Mensch; erst danach umsetzen. Was nicht entschieden ist, wird als offen (_TODO_) markiert,
   nicht stillschweigend festgelegt.
4. **Einfachheit vor Abstraktion.** Keine spekulativen Erweiterungspunkte, keine unnötigen Abhängigkeiten.
5. **Ehrlich berichten.** Fehlgeschlagene Tests, übersprungene Schritte und offene Punkte klar benennen.
6. **Persönliche Ansprache.** Den Benutzer mit seinem Namen ansprechen. Ist der Name nicht bekannt,
   nachfragen und keinen Namen annehmen.

## Tech-Stack

### Backends (`andy-core/` und weitere)

| Thema | Entscheidung |
|---|---|
| Sprache | Java **25** |
| Framework | Spring Boot **4.1.1 oder neuer** |
| Build-Tool | **Maven** (mit Maven Wrapper `mvnw`) |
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
  - Jedes Backend ist ein **unabhängiges Maven-Projekt** mit eigener `pom.xml` und eigenem `mvnw`
    (keine Parent-POM, keine Multi-Modul-Struktur).
  - Jedes Backend bekommt einen **eigenen festen Port** (siehe [Services & Ports](#services--ports)),
    damit alle Services lokal gleichzeitig laufen können.
  - Neue Backends in der Port-Tabelle, der Repository-Struktur und im Stack eintragen.
- **Kommunikation zwischen Services:** Backends kommunizieren untereinander **immer und ausschließlich
  über Kafka**. Keine direkten REST- oder sonstigen synchronen Aufrufe zwischen Backends.
  Das Frontend ruft die Backends weiterhin über den generierten REST-Wrapper auf (siehe [Frontend](#frontend-frontend)).
  - **Topic-Namen:** `andy_<erzeuger>_<inhalt>` – `<erzeuger>` ist der Service, der in das Topic schreibt
    (Service-Name ohne `andy-`), `<inhalt>` der Inhalt; beides **Englisch**, kleingeschrieben.
    Beispiele: `andy_mail_email` (ein Mail-Service liefert E-Mails), `andy_core_task` (`andy-core` erzeugt Aufgaben).
    Retry-Topics: `andy_<konsument>_<inhalt>_retry` (z. B. `andy_core_email_retry`), Dead-Letter-Topic je Service:
    `andy_<konsument>_dlt` (z. B. `andy_core_dlt`).
  - **Topic-Namen kommen immer aus der `application.yml`** (z. B. `app.kafka.topics.<inhalt>`), nie aus dem Code.
  - **Typisiert senden:** `KafkaTemplate<UUID, <Basis-Event>>` mit UUID-Key-Serializer und JSON-Value-Serializer
    (ohne Typ-Header; der Typ ergibt sich aus dem Topic und der Property `type`). Alle veröffentlichten Events implementieren ein
    **sealed Interface** (z. B. `ElementEventDto`) mit `UUID id()`; der Kafka-Key ist immer `id()` des Events.
    Das Interface trägt den Discriminator **`type`** (Werte = Namen des zugehörigen DTO-Enums, als Konstanten in
    `<Enum>.Constants`) per `@JsonTypeInfo`/`@JsonSubTypes` sowie `@Schema(oneOf, discriminatorProperty,
    discriminatorMapping)`, damit Typ und Untertypen in `kafka-api.yaml` veröffentlicht werden.
    **Ausnahme:** Veröffentlicht ein Service nur **eine Event-Art je Topic** (z. B. `andy-task` mit `TaskEventDto` auf
    `andy_task_task`), entfallen sealed Interface und `type`; gesendet wird dann `KafkaTemplate<UUID, <Event>Dto>`.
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
  - **`andy-task`:** `Task` mit `title`, `description`, `dueDate`, `priority` (wie im Core-Event), `status`
    (`OPEN`, `DONE`), `completedDate`, `source`, `sourceId` und `edited`.
  - **`andy-alert`:** `Alert` mit `title`, `message`, `severity`, `affectedSystem`, `status` (`OPEN`, `ACKNOWLEDGED`,
    `RESOLVED`), `acknowledgedDate`, `resolvedDate`, `source`, `sourceId`. **Ausnahme:** Inhalte sind nicht
    bearbeitbar, daher **kein `edited`**; neuere Core-Versionen überschreiben den Inhalt immer, der Status bleibt.
    Sortierung nach Schwere über eine zusätzliche Spalte `severity_rank` (Enums sind als Text gespeichert).
  - **`andy-note`:** `Note` mit `title`, `summary`, `status` (`ACTIVE`, `ARCHIVED`), `archivedDate`, `source`,
    `sourceId` und `edited`.
  - **`andy-appointment`:** `Appointment` mit `title`, `start`, `end` (optional, nicht vor `start`), `allDay`,
    `location`, `description`, `status` (`SCHEDULED`, `CANCELLED`), `cancelledDate`, `source`, `sourceId` und `edited`.
    Ganztägige Termine beginnen um 00:00 Ortszeit, `end` ist der letzte Tag. Eine zusätzliche Spalte `effective_end`
    (Ende, ohne Ende der Beginn, ganztägig das Ende des letzten Tages) trennt kommende von vergangenen Terminen
    (laufende zählen als kommend) und dient der Abfrage eines Zeitraums (`GET /appointments/range`).
- **Lebensbereiche:** <a id="lebensbereiche"></a> Jede Eingabe und jedes daraus entstandene Element gehört zu genau
  einem Lebensbereich: Enum `LifeArea` (Entität) bzw. `LifeAreaDto` mit `PERSONAL` und `WORK`, Feld/Spalte `area`, in
  **jedem** Service als eigener Enum (neue Werte in allen Services im selben Commit). Bestimmt wird er bei der Eingabe
  (manuell Pflichtfeld, E-Mail-Konten Pflichtangabe `area` im Secret) und ist danach **unveränderlich**: Element-
  Services setzen ihn nur beim Anlegen aus dem Core-Event, weder Update-Endpunkte noch neuere Core-Versionen ändern ihn.
  `andy-core` veröffentlicht ihn als `area` im Element-Event (nicht in `…EventDataDto`, das ist auch das KI-Schema),
  Element-Services in `data`. Alle List-Endpunkte filtern optional nach einem oder mehreren Bereichen
  (`?area=A&area=B`; Repository-Methoden mit `…AreaIn(Collection<LifeArea>)`; ohne Filter alle Werte). Bestand vor der
  Einführung: `WORK`. `andy-core` analysiert jede Eingabe nur mit dem KI-Anbieter ihres Bereichs (`AreaChatClients`).
- **Projekte:** <a id="projekte"></a> `andy-project` verwaltet `Project(name, nameKey, description, status, area)` mit Status
  `PROPOSED`, `ACTIVE`, `ARCHIVED`, `REJECTED`; nie gelöscht, Name je Bereich eindeutig (ohne Beachtung der Schreibweise,
  abgelehnte zählen nicht). Ein Element hat höchstens ein Projekt **seines Bereichs** (`projectId` in Event und `data`).
  Gesetzt wird es bei der Schnelleingabe (`ManualInputDataDto.projectId`, Vorrang), durch die KI (`ProjectAssigner` in
  `andy-core`, eine Entscheidung je Eingabe; Projektnamen gehen nur an den KI-Anbieter des Bereichs) oder am Element
  (`PUT` mit `projectId`, zählt als Bearbeitung; bei Warnungen `PUT /alerts/{id}/project`). Neuere Core-Versionen
  überschreiben ein Projekt nur bei unbearbeiteten Elementen (Warnungen: nie). Schlägt die KI ein neues Projekt vor, trägt
  `andy-core` es sofort in seine Kopie ein und veröffentlicht `ProjectProposalEventDto` auf `andy_core_project`
  (die ID gilt auch in `andy-project`); gibt es den Namen schon, wird das bestehende Projekt genommen, sonst speichert
  `andy-project` den Vorschlag als `REJECTED`. `andy-core` und alle Element-Services halten eine Kopie der Projekte
  (`ProjectProjection`, Version aus dem Event); Element-Services lehnen ein unbekanntes, fremdes oder nicht aktives
  Projekt bei Änderungen mit `400` ab (das bereits gesetzte bleibt erlaubt) und entfernen ein abgelehntes Projekt
  von ihren Elementen (ohne `edited`; archivierte bleiben). Die Listen filtern per `?project=`.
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

#### Package-Struktur

Im Haupt-Package (z. B. `de.kirchrath.andy.core`) liegt **nur** `Application.java`. Alle weiteren Klassen liegen
in diesen Sub-Packages:

| Package | Inhalt |
|---|---|
| `config` | Konfigurationen |
| `inbound` | Handler und Controller |
| `data.entity` | Entities (Records) |
| `data.repository` | Spring-Data-JDBC-Repositories |
| `dto` | DTOs (Records) |
| `converter` | Converter (`@Component`, `<X>Converter`) und MapStruct-Mapper (`<X>Mapper`) zwischen `data` und `dto` |
| `exception` | Exceptions |
| `outbound` | Clients zu externen Systemen |
| `services` | **die komplette Logik** des Systems, in `@Component`- oder `@Service`-Klassen |

#### Entities

- ORM ist **Spring Data JDBC**; Entities sind **Records**.
- Jede Entity hat: `id` (**`UUID`**), `createdDate` und `lastModifiedDate` (**`OffsetDateTime`**) sowie
  `version` (**`Long`**).
  Diese Felder werden **per Annotation oder per Lifecycle-Event** gesetzt, nie manuell in der Fachlogik.
  - **ID:** Jede Entity implementiert **`EntityWithId<T>`** (`data.entity`) mit `id()` und `withId(UUID)`
    (liefert eine Kopie mit neuer ID). Der zentrale Listener **`EntityIdCallback`** (`config`,
    `BeforeConvertCallback`) setzt vor dem Speichern per `UuidProvider` eine neue ID, wenn `id()` `null` ist.
  - **Audit-Felder:** `@CreatedDate`, `@LastModifiedDate` (Auditing mit dem `TimeProvider`) und `@Version`.
- **Enums** für Entities und DTOs sind **getrennt** (z. B. `AndyElementType` in `data.entity`,
  `AndyElementTypeDto` in `dto`) und werden über Converter aufeinander abgebildet (siehe unten).
- **Enums** werden in der Datenbank als **String** gespeichert. Die erlaubten Werte werden **nicht** als
  Constraint in der Migration gepflegt.

#### Converter und Architekturregeln

- **`data` und `dto` kennen sich nicht:** Nichts in `data` darf auf `dto` referenzieren und umgekehrt.
- Abbildungen zwischen beiden erledigen **Converter-Komponenten** im Package **`converter`**:
  - `<X>Converter` – `@Component`, wird von `services` genutzt und kann zusätzliche Logik kapseln.
  - `<X>Mapper` – MapStruct-Interface mit `@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)`,
    wird nur vom zugehörigen Converter genutzt.
  - Converter fallen unter die 100-%-Abdeckung; ausgenommen sind nur die von MapStruct generierten
    `*MapperImpl`-Klassen (enthalten bei Enums einen unerreichbaren `default`-Zweig).
- **ArchUnit-Tests in allen Services:** Jeder Service hat einen **`ArchitectureTest`** im Haupt-Testpaket
  (`@AnalyzeClasses` auf das Basispaket, ohne Testklassen). Architekturregeln werden dort als `@ArchTest`-Methoden
  nach dem üblichen Test-Namensschema und mit given/when/then ergänzt.
  Bisherige Regeln: `data` → `dto` verboten, `dto` → `data` verboten sowie die Regeln aus
  [Service-Schichten und Transaktionen](#service-schichten-und-transaktionen).

#### Service-Schichten und Transaktionen

- **`<X>DomainService`** (Package `services`, `@Transactional`) ist die **Transaktionsgrenze**. Er darf nur von
  `<X>ApplicationService`s aufgerufen werden.
- **`<X>ApplicationService`** (Package `services`) **leitet nur weiter** und enthält **keine Logik**; er existiert
  als Schicht für spätere Kompositionen. Je Anwendungsfall (öffentliche Methode) ruft er **genau eine**
  DomainService-Methode auf. Als Felder (per Konstruktor injiziert) hat er **nur DomainServices**. Parameter und
  Rückgabetypen (inkl. generischer Typargumente) sind nur DTO-artige Typen: `dto`, `java.*`, primitive Typen sowie
  Spring Datas `Pageable` und `Page` – **keine Entities**. Scheduler arbeiten daher z. B. mit IDs.
- Die **Logik** liegt im DomainService. Aufrufe externer Systeme (z. B. KI-Anbieter) kapseln Clients im Package
  `outbound`, die der DomainService nutzt (der Aufruf läuft damit innerhalb der Transaktion).
- ApplicationServices werden **nur** von Handlern und Controllern (`inbound`) sowie von Schedulern
  (**`<X>Scheduler`** im Package `services`) aufgerufen.
- **Repositories** dürfen nur von DomainServices und von Komponenten niedrigerer Hierarchie genutzt werden; diese
  Komponenten tragen **`@Transactional(propagation = Propagation.MANDATORY)`**, damit sie nur innerhalb einer
  offenen Transaktion laufen.
- **Keine eigenen Queries** (`@Query`), wenn es mit normalen Repository-Methoden (abgeleitete Methoden, `Limit`,
  `Sort`, `Pageable`) oder per Criteria/`JdbcAggregateTemplate` realisierbar ist.
- Alle Regeln dieses Abschnitts sind im `ArchitectureTest` abgesichert.

#### Fehlerbehandlung

- **Kafka-Handler (Consumer):** Exceptions, die bis zum Handler gelangen, werden über ein **Retry-Topic**
  wiederholt. Anzahl der Wiederholungen je Topic konfigurierbar, **Standard 10**. Danach landet das Event auf einem
  **Dead-Letter-Topic** – je Ursprungstopic konfigurierbar, Standard ist ein gemeinsames DLT je Service
  (Namen siehe Topic-Namen). Umsetzung mit dem ersten Kafka-Consumer eines Services.
  - Umgesetzt über die **nicht blockierenden Retry-Topics** von Spring Kafka (`RetryTopicConfiguration` aus
    `app.kafka.retry.retries` und `app.kafka.retry.delay`, feste Wartezeit, **ein** Retry-Topic). Die Topic-Namen
    kommen per eigener `RetryTopicNamesProviderFactory` aus `app.kafka.topics` statt aus Springs Suffixen
    (Vorlage: `andy-task`, `config/KafkaConfig`).
  - Nicht lesbare Events (`ErrorHandlingDeserializer`) gehen **ohne Wiederholung direkt** ins DLT.
- **Scheduler:** Fehler spiegeln sich im **Status der verarbeiteten Entität** wider (z. B. `attempts`, `FAILED`).
- **REST:** Ist der Client für den Fehler verantwortlich, antwortet der Service mit einem passenden
  **Client-Error (4xx)**; Server-Errors helfen dem Anwender nicht weiter und sind zu vermeiden.

#### Keine „Magic Strings“

- **Interne** Zeichenketten nur als **gut benannte Konstanten**.
- **Externe** Werte (Topics, Prompts/Ressourcen, URLs, Benutzer-/Anwendungsnamen) kommen **ausschließlich aus der
  `application.yml`** (gebunden per `@ConfigurationProperties`, keine `@Value`-Literale im Code). Werte, die bereits
  als Property existieren, werden referenziert (z. B. `${spring.application.name}`) statt wiederholt.
- **Review-Checkliste:**
  - Steht irgendwo ein String-Literal, das kein Log-/Fehlertext und keine benannte Konstante ist?
  - Wird ein Topic, Prompt, Pfad oder Name im Code statt in der `application.yml` festgelegt?
  - Ist ein Wert doppelt gepflegt, obwohl er per Platzhalter referenziert werden könnte?

#### Lombok

- Lombok wird **nur** für diese Annotationen verwendet: **`@Slf4j`** (Logging), **`@Builder(toBuilder = true)`**
  und **`@With`** (z. B. an Record-Komponenten von Entities statt handgeschriebener `with…`-Methoden).
- Alle anderen Lombok-Features (z. B. `@Data`, `@Getter`, `@RequiredArgsConstructor`, `@Value`) werden nicht
  genutzt; Konstruktoren für Dependency Injection werden explizit geschrieben.

#### Keine statischen Methoden

- Statische Methoden dürfen im **Produktionscode** nicht direkt verwendet werden, damit alles testbar bleibt.
  **In Tests sind statische Methodenaufrufe erlaubt** (z. B. `Path.of`, AssertJ, MockMvc-Builder).
- **Erlaubt sind reine Factory-Methoden** ohne Seiteneffekte und ohne Nichtdeterminismus, z. B. `List.of`,
  `Set.of`, `Map.of`, `Optional.of`/`ofNullable`/`empty`. Verboten bleiben Aufrufe, die von Zeit, Zufall oder
  Umgebung abhängen – dafür gibt es Provider (siehe unten).
- **Logging** ausschließlich über Lombok **`@Slf4j`** (kein direkter Aufruf von `LoggerFactory`).
- IDs kommen aus einem **`UuidProvider`** (statt `UUID.randomUUID()`).
- Zeitpunkte kommen aus einem **`TimeProvider`** (statt `OffsetDateTime.now()`, `Instant.now()` o. ä.).
  Er liefert `OffsetDateTime` mit dem Offset der **Zeitzone des Servers**.
  Im Stack übernehmen die Backend-Container die Zeitzone **vom Host**: `/etc/localtime` wird read-only
  eingebunden (siehe [Betrieb](#betrieb)).
- `UuidProvider` und `TimeProvider` liegen im Package **`services`**.
- Für weitere statische Aufrufe ebenso einen injizierbaren Provider anlegen.

#### DTOs

- **Alles, was an Daten das System verlässt, ist ein DTO.** Klassennamen enden **immer auf `Dto`**.
- DTOs sind **Records**. Es gibt drei Arten:

1. **List-Dtos** – Antworten auf List-Anfragen, Name `<Entity>ListDto`:
   - `items`: Liste von `<Entity>ListItemDto`
   - `totalPages`, `totalCount`
   - Ein `<Entity>ListItemDto` enthält die **ID** der Entität und **nur die Daten, die für die Darstellung in
     einer Liste nötig sind**.
2. **Entity-Dtos** – Name `<Entity>Dto`, enthält **nicht** die ID der Entität, sondern:
   - `data`: `<Entity>DataDto` mit den eigentlichen Daten
   - `audit`: `AuditDto` mit `createdDate`, `lastModifiedDate` (`OffsetDateTime`) und `version` (`Long`)
3. **Eingebettete Dtos** – Records, die weder ein List-Dto noch direkt eine Entität repräsentieren
   (Name endet ebenfalls auf `Dto`).

- **Anlegen von Entitäten:** Endpunkte, die eine Entität anlegen, antworten in **allen Services** mit einem
  **`ResourceReferenceDto`**, dessen einzige Property `id` (`UUID`) ist.

Beispiel für eine Entität `Task` (Felder und Typen nur zur Veranschaulichung, keine Festlegung):

```java
record TaskListDto(List<TaskListItemDto> items, int totalPages, long totalCount) {}
record TaskListItemDto(UUID id, String title) {}
record TaskDto(TaskDataDto data, AuditDto audit) {}
record TaskDataDto(String title, String description) {}
```

- **Pagination** von List-Anfragen über die Query-Parameter `page` (**ab 0**) und `size`.
  Der Controller nimmt ein Spring-`Pageable` entgegen (Standard/Obergrenze über `spring.data.web.pageable.*`,
  zu große Werte werden gekappt; `sort` ist in der OpenAPI ausgeblendet) und reicht es über den ApplicationService
  an den DomainService weiter; die Sortierung legt der DomainService fest – **typsicher per Methodenreferenz**
  (`Sort.Order.asc(Task::dueDate)`, Spring Data 4), nicht über Property-Namen als String.

#### API / OpenAPI

- Die API wird per **OpenAPI** veröffentlicht.
- Ein **spezieller Test** erzeugt die Spezifikation und schreibt sie nach **`<backend>/openapi.yaml`**
  (z. B. `andy-core/openapi.yaml`). Die Datei ist eingecheckt; aus ihr wird der Frontend-Wrapper generiert.
  - Der Test heißt **`GenerateOpenApiTest`** und liegt in einem **eigenen Quellverzeichnis `src/openapi/java`**
    (neben `src/main` und `src/test`).
  - Er läuft **nur mit dem Maven-Profil `openapi`** (`./mvnw verify -Popenapi`); normale Testläufe verändern
    `openapi.yaml` nicht. Das Profil bindet `src/openapi/java` per `build-helper-maven-plugin` als Testquelle ein.
  - Titel, Version und Server stehen per `@OpenAPIDefinition` an `Application.java`: Titel z. B. `Andy Core API`,
    Version = Projekt-Version (`spring.application.version: @project.version@` in `application.yml`),
    Server = Pfad-Präfix in Produktion (z. B. `/api/andy-core`).
  - Ohne Token erreichbar sind `/v3/api-docs/**`, `/v3/api-docs.yaml`, die Swagger-UI (`/swagger-ui.html`,
    `/swagger-ui/**`) und `/actuator/health`.

#### Konfiguration

- Es gibt immer `application.yml` sowie die Profile **`application-local.yml`** und **`application-prod.yml`**.
- In `application.yml` sind **alle** verfügbaren Properties definiert. Werte, die durch ein Profil gesetzt werden
  müssen, sind dort bewusst definiert, aber **leer** gelassen.

#### Tests

- **100 % Testabdeckung** in **allen** JaCoCo-Zählern (Instruction, Line, Branch, Complexity, Method, Class),
  per JaCoCo-`check` erzwungen.
  Ausgenommen: `Application.java`, die Packages `config`, `inbound`, `data`, `dto` und `exception` sowie die
  von MapStruct generierten `*MapperImpl`-Klassen.
- Testnamen nach dem Muster **`thatActionShouldResultIntoX`**. Einzige Ausnahme: der Haupt-Test
  `ApplicationTests.contextLoads()` wie in Spring-Initializr-Projekten.
- Tests, die den Spring-Kontext starten, nutzen PostgreSQL über **Testcontainers** (`config/TestcontainersConfig`
  im Test-Quellbaum, `@ServiceConnection`, Image `postgres:18.7`). Der Container setzt wie die echte Konfiguration
  `currentSchema=<schema>` in der JDBC-URL (`withUrlParam`), sonst findet Spring Data JDBC die Tabellen nicht. Kafka-Integrationstests nutzen ebenso
  **Testcontainers** (Image `apache/kafka:4.4.0`, `@ServiceConnection`), kein Embedded Kafka.
- **Fallstricke:** GreenMail hat ein selbstsigniertes Zertifikat ohne passenden Namen; nur in Tests/E2E daher
  `mail.imaps.ssl.trust=*` und `mail.imaps.ssl.checkserveridentity=false` (über `app.mail.session`). Scheduler, die
  Integrationstests stören könnten, starten mit `initialDelay` (z. B. `MailScheduler`). Zeitpunkte aus JSON-Events
  kommen in UTC an; für relative Angaben vorher per `TimeProvider.atServerOffset` in die Server-Zeitzone bringen.
- **Umgebungsvariablen aus der Shell** (z. B. ein früher exportiertes `SPRING_AI_MODEL_CHAT`) gelten auch in Tests
  und überschreiben die `application.yml`. Tests von `andy-core` setzen daher `spring.ai.model.chat=none` in den
  `@SpringBootTest`-Properties (ein `DynamicPropertyRegistrar` greift für Auto-Konfigurationen zu spät). Die
  KI-Anbieter liefert in Tests `ChatModelTestConfig` (ein gemocktes `ChatModel` für alle Bereiche).
- **Zeitzone:** Tests dürfen nicht von der Zeitzone des Rechners abhängen (der Laptop läuft auf Europe/Berlin, CI und
  Container oft auf UTC). Erwartete Zeitpunkte in der Server-Zeitzone berechnen (`ZoneId.systemDefault()`) oder als
  Instant vergleichen; prüfen mit `JAVA_TOOL_OPTIONS=-Duser.timezone=Europe/Berlin ./mvnw verify`.
- Jeder Test folgt den drei Sektionen **given / when / then**, jeweils als Kommentar markiert:

```java
@Test
void thatCreatingATaskShouldResultIntoAPersistedTask() {
    // given
    ...
    // when
    ...
    // then
    ...
}
```

### Frontend (`frontend/`)

| Thema | Entscheidung |
|---|---|
| Framework | **React** |
| Routing | **React Router** |
| Sprache | **TypeScript**, `strict` plus Zusatzprüfungen (u. a. `noUncheckedIndexedAccess`) |
| Build-Tool | **Vite** |
| Paketmanager | **npm** |
| Node.js | aktuelle **LTS (Node 24)**, festgehalten in `.nvmrc` und `engines` |
| CSS | **Bulma 1.x** über **Sass** (Anpassung über Sass-Variablen) |
| UI-Komponenten | **keine UI-Bibliothek** – eigene Komponenten in `src/ui` |
| API-Zugriff | generierter Wrapper in `src/api/<backend>/` (**openapi-typescript** + **openapi-fetch**) |
| State | **MobX** mit **mobx-react-lite**; Stores unter `src/stores/`, ein `RootStore` per React-Context (`StoresProvider`, `useStores()`) |
| i18n | **react-i18next**; Sprachen **Deutsch (Standard/Fallback)** und **Englisch** |
| Tests | **Vitest** + **Testing Library**; E2E mit **Playwright** |
| Testabdeckung | **100 %** (Statements, Branches, Functions, Lines), per Vitest-Coverage (v8) erzwungen; ausgenommen `main.tsx`, Typdefinitionen und der generierte API-Wrapper |
| Codequalität | **ESLint** (typescript-eslint `strictTypeChecked`, React-Hooks) und **Prettier** (`npm run lint`) |
| Icons | **lucide-react**; Logo als eigene Komponente |
| Schriften | **Inter** und **Space Grotesk** (Überschriften), lokal über `@fontsource-variable` |
| Design | Ruhige, graue Oberfläche: Hintergrund **`#f3f4f6`** (Bulma `--bulma-background`), Primärfarbe **`#4a5260`** (Bulma `$primary`); kräftige Farbe nur für Highlights: Petrol **`#1f7a8c`** (Bulma `$link`), für Überfälliges und kritische Warnungen Orange **`#d9822b`** (`$andy-overdue`); dunkler Modus automatisch nach Geräteeinstellung |
| Install-Skripte | npm 11 führt Install-Skripte von Abhängigkeiten nur nach Freigabe aus (`allowScripts` in `package.json`). Jedes neue Skript **prüfen** und bewusst freigeben (`true`) oder ablehnen (`false`); abgelehnt sind `@parcel/watcher` und `fsevents` (bringen fertige Binaries mit, die Skripte würden nur nativ kompilieren) |
| Versionen | in `package.json` **exakt gepinnt** (`.npmrc`: `save-exact`), `package-lock.json` eingecheckt; TypeScript **5.9.x** (neuere Versionen werden von typescript-eslint und openapi-typescript noch nicht unterstützt) |

- **Keine UI-Komponentenbibliothek** (kein MUI, Ant Design, Chakra, shadcn o. ä.).
  Wiederverwendbare Komponenten werden im Projekt erstellt und unter **`src/ui`** abgelegt.
  - Vor dem Bau einer neuen Komponente prüfen, ob in `src/ui` bereits eine passende existiert oder erweitert werden kann.
  - Komponenten in `src/ui` sind fachneutral (keine Geschäftslogik, keine API-Aufrufe) und nutzen Bulma-Klassen.
- **Backend-Zugriff:** Eigene Backends werden **ausschließlich** über den aus der OpenAPI-Spec generierten
  TypeScript-Wrapper unter **`src/api`** aufgerufen.
  - **Ein Unterordner pro Backend** (z. B. `src/api/andy-core/`) mit eigenem Client und eigenen Typen;
    jedes Backend wird separat generiert.
  - Die **Basis-URL jedes Backends ist konfigurierbar** (Vite-Umgebungsvariable pro Backend):
    lokal direkt der Backend-Port (z. B. `http://localhost:7081`), in Produktion das Pfad-Präfix
    (z. B. `/api/andy-core`). Keine URLs fest im Code.
  - Keine direkten `fetch`/`axios`-Aufrufe an eigene Backends außerhalb von `src/api`.
  - **Jede Kommunikation mit einem Backend läuft über MobX-Stores** (ausgenommen die OIDC-Anmeldung).
    Komponenten rufen den API-Wrapper nie direkt auf, sondern lesen Daten und Ladezustand aus Stores
    (`observer`) und lösen Aktionen über Store-Methoden aus. Alle Stores erzeugt der `RootStore`.
  - Reiner UI-Zustand (z. B. Sprache, eingeklappte Navigation) bleibt in React-State bzw. i18next. Ausnahme: der
    globale Lebensbereich und die auf dem Gerät ausgeblendeten Bereiche (`LifeAreaStore`), da sie die Anfragen aller
    Listen-Stores bestimmen; diese laden per MobX-`reaction` neu, solange sie verbunden (sichtbar) sind.
  - MobX läuft mit **`enforceActions: 'always'`**. Zustand eines Stores liegt in **privaten `_`-Feldern** mit
    öffentlichem Getter und **privatem Setter** (`makeAutoObservable` macht Setter zu Actions); Änderungen laufen
    immer über den Setter, auch nach `await`. **`runInAction` wird nie verwendet** (leicht vergessen); ESLint
    verbietet den Import.
  - Stores bekommen ihre Abhängigkeiten (API-Client, Push-Verbindung) im Konstruktor; `createRootStore` baut sie
    aus den Vite-Variablen. In Tests liefert `fakeRootStore()` (`src/test`) gemockte Clients.
  - `src/api/shared/` enthält den gemeinsamen Code aller Backends: `createAuthorizedClient` (`openapi-fetch` mit
    Token-Middleware, Token aus dem gemeinsamen `UserManager`) und `createPushConnector` (`@stomp/stompjs`, ein Topic
    je Verbindung). `src/api/<backend>/` enthält das generierte `schema.d.ts`, dünne Fabriken
    (`createAndyCoreClient`, `createAndyCorePushConnector` …) mit dem Push-Topic des Backends und Typ-Aliase.
    Das `schema.d.ts` wird nicht über `index.ts` exportiert (die Namen `paths`/`components` kollidieren sonst).
    Push-DTOs nimmt der springdoc-`OpenApiCustomizer` des Backends (`config/OpenApiConfig`) als Schemas in die
    OpenAPI-Definition auf, damit auch ihre Typen generiert werden.
  - Basis-URL je Backend in `.env.development`/`.env.production`/`.env.e2e` (`VITE_ANDY_CORE_URL`,
    `VITE_ANDY_TASK_URL`, `VITE_ANDY_ALERT_URL`, `VITE_ANDY_NOTE_URL`, `VITE_ANDY_APPOINTMENT_URL`, `VITE_ANDY_PROJECT_URL`).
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
- **Routen** sind englisch (`/`, `/projects`, `/tasks`, `/notes`, `/calendar`, `/shopping`, `/finance`, `/monitoring`, `/alerts`;
  Details unter `/<bereich>/:id`) und stehen in
  `src/navigation.ts`.
- **Sprache:** Start auf Deutsch; die Wahl im DE/EN-Umschalter wird im `localStorage` gemerkt.
- **Tests** folgen denselben Konventionen wie im Backend: Namen `that … should result into …`, Abschnitte
  `// given`, `// when`, `// then`.

### Ende-zu-Ende

- **Playwright** für E2E-Tests über Frontend und Backend hinweg, im eigenen npm-Projekt **`e2e/`** (Node 24,
  `@playwright/test` exakt gepinnt, ESLint/Prettier, Testnamen und given/when/then wie überall).
- Getestet wird gegen eine **eigene Test-Umgebung** (`e2e/docker-compose.yml`, Projekt `andy-e2e`,
  `http://localhost:7180`): Traefik mit demselben Routing wie im Stack (ohne TLS), Frontend-Image (`MODE=e2e`,
  `frontend/.env.e2e`), die Images von `andy-core`, `andy-task`, `andy-alert`, `andy-note`, `andy-appointment`, `andy-project`, `andy-mail` und `andy-kafka`, Keycloak mit Realm-Import, PostgreSQL, Kafka ohne TLS, ein
  Test-Mailserver (**GreenMail**, Tests senden per SMTP, `andy-mail` liest per IMAP) und ein
  **OpenAI-kompatibler KI-Stub** mit festen Antworten (deterministisch).
- `npm test` baut die Images, startet die Umgebung, bereitet Keycloak vor (Weiterleitung auf Port 7180 und
  Testbenutzer per Admin-API – der Realm im Repo bleibt unverändert), testet und räumt auf.
- Browser: **Chromium Desktop und Smartphone (Pixel 7)**; Unterschiede (Overlay-Navigation) im Test über `isMobile`.
- Push-Signale werden echt geprüft: Die Liste wird nie gepollt, ein Statuswechsel im Test beweist das Signal.

## Services & Ports

Jeder Service hat einen festen lokalen Port, damit alle gleichzeitig gestartet werden können.
Ports für Backends werden **ab 7080 fortlaufend** vergeben (7080 ist durch Keycloak belegt).

| Service | Port lokal | Pfad-Präfix (Produktion) |
|---|---|---|
| Frontend (Vite-Dev-Server) | 5173 | `/` |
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
| _nächstes Backend_ | 7089 | `/api/<backend-name>` |

## Betrieb

Andy läuft im **Heimnetz** als **Docker Stack** (Docker Swarm, `docker stack deploy`) auf **einem Knoten**.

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

Dienste im Stack: Traefik, step-ca, Frontend (nginx), alle Backends (Jib-Images), Keycloak, PostgreSQL, Kafka.

- **Stack-Dateien** liegen unter `swarm/`. Ein Stack `andy`, mehrere Dateien:
  `swarm/infrastructure.yml` (Traefik, step-ca, PostgreSQL, Keycloak), `swarm/kafka.yml` (Kafka und `kafka-init`),
  `swarm/andy-core.yml` (Backend `andy-core`), `swarm/andy-task.yml`, `swarm/andy-alert.yml`, `swarm/andy-note.yml`,
  `swarm/andy-appointment.yml`
  (Element-Services), `swarm/andy-project.yml` (Projekte), `swarm/andy-mail.yml` (E-Mail-Abruf), `swarm/andy-kafka.yml` (Kafka-Quellen), `swarm/frontend.yml` (Frontend), weitere Backends je eine Datei `swarm/<backend>.yml`.
  Deploy gemeinsam: `docker stack deploy -c swarm/infrastructure.yml -c swarm/kafka.yml -c swarm/andy-core.yml -c swarm/andy-task.yml -c swarm/andy-alert.yml -c swarm/andy-note.yml -c swarm/andy-appointment.yml -c swarm/andy-project.yml -c swarm/andy-mail.yml -c swarm/andy-kafka.yml -c swarm/frontend.yml [-c …] andy`
  (Pflichtvariablen siehe README).
  Kafka steht in einer eigenen Datei, weil sein Zertifikat erst erzeugt werden kann, wenn step-ca läuft.
- **Image-Versionen** sind **exakt gepinnt** (aktuell Traefik `v3.7.19`, step-ca `0.30.2`, PostgreSQL `18.7`,
  Keycloak `26.8.2`, Kafka `apache/kafka:4.4.0`). Updates nur bewusst per Commit.
- **Secrets** sind **externe Docker Secrets** (`docker secret create` auf dem Server).
  Backends lesen sie per **`spring.config.import=optional:configtree:/run/secrets/`** (Profil `prod`); das Secret
  wird dazu mit dem **Property-Namen als Ziel** eingebunden (z. B. `target: spring.datasource.password`).
- **Eigene Images** (Backends und Frontend) werden im Stack über eine Versions-Variable referenziert
  (z. B. `andy-core:${ANDY_CORE_VERSION}`, `andy-frontend:${ANDY_FRONTEND_VERSION}`), nie über `latest`.
  Pflichtvariablen als `${VAR:?Meldung}` – die Meldung **ohne Bindestrich**, sonst liest Docker ihn als
  Standardwert-Operator. Mit `docker stack config -c …` prüfen.
- Die Infrastruktur-Datei dient **auch der lokalen Entwicklung**; PostgreSQL (7432) und Keycloak (7080) sind
  daher auch auf dem Server veröffentlicht. Die Keycloak-URL (Issuer) ist über `ANDY_KEYCLOAK_URL` umschaltbar – **nur** für den Vite-Dev-Server auf
  `http://localhost:7080/auth`; mit dem Frontend-Image im Stack (auch lokal unter `andy.internal`) bleibt sie auf dem
  Standard, sonst schlägt die Anmeldung nach dem Login fehl (Issuer passt nicht).
- **Kafka** (`apache/kafka`, KRaft-Modus, ein Knoten) läuft in `swarm/kafka.yml`, ist wie PostgreSQL und
  Keycloak auch auf dem Server unter **7094** veröffentlicht (lokale Entwicklung) und speichert seine Daten im
  Volume `kafka-data`. Backends im Stack nutzen `kafka:9094`; die für externe Clients mitgeteilte Adresse ist über
  `ANDY_KAFKA_HOST` umschaltbar (Standard `localhost:7094`, auf dem Server z. B. `andy.internal:7094`).
- **Kafka-Sicherheit:** **immer TLS** und **SASL/SCRAM-SHA-512** (auch lokal); nur der Controller-Listener lauscht
  ohne TLS auf `localhost` im Container.
  - Zertifikat von step-ca, **1 Jahr** gültig, über einen eigenen Provisioner `kafka`; erzeugt per
    `swarm/kafka/create-certificate.sh <n>` als **versionierte Secrets** `kafka_keystore_v<n>` /
    `kafka_keystore_password_v<n>`, ausgewählt über `ANDY_KAFKA_CERT_VERSION`.
  - **Ein Kafka-Benutzer je Service** (Name = Service-Name, Passwort-Secret `kafka_<service mit _>_password`),
    Superuser `admin` (`kafka_admin_password`).
  - **ACLs je Service:** schreiben (inkl. automatischer Topic-Anlage beim ersten Schreiben) nur auf Topics mit dem
    eigenen Präfix `andy_<service ohne andy->_`; lesen nur **ausdrücklich freigegebene** Topics (inkl. eigenem
    Retry-Topic und DLT, deren Listener ebenfalls lesen); Consumer-Gruppe = Service-Name.
  - Fremde Topics darf ein Leser nicht anlegen. Damit ein Consumer auch vor dem ersten Event des Erzeugers startet,
    legt **`kafka-init` alle lesbaren Topics** an (`--if-not-exists`). Consumer setzen zusätzlich
    `spring.kafka.listener.auth-exception-retry-interval` (z. B. `10s`), damit sie bei fehlenden Rechten oder Topics
    (z. B. während `kafka-init` noch läuft) nicht endgültig stoppen.
  - Benutzer und ACLs pflegt der Init-Service **`kafka-init`** idempotent bei jedem Deploy aus `ANDY_KAFKA_SERVICES`
    in `swarm/kafka.yml`.
  - Kafka-Tests (Testcontainers) laufen **ohne** TLS/SASL.
- **Zeitzone:** **Alle** Container (Infrastruktur und Backends) binden `/etc/localtime:/etc/localtime:ro`
  vom Host ein; Logs und `TimeProvider` nutzen so die Zeitzone des Servers.
- Traefik leitet HTTP auf HTTPS um; **kein Traefik-Dashboard**.
- PostgreSQL legt beim ersten Start per Init-Skript die Datenbanken `keycloak` und `andy` mit je einem Benutzer an.
- Der **Keycloak-Realm** für Andy heißt **`andy`** (Issuer lokal `http://localhost:7080/auth/realms/andy`,
  im Stack `https://andy.internal/auth/realms/andy`). Er wird aus **`swarm/keycloak/andy-realm.json`** per
  `--import-realm` angelegt – **nur wenn er noch nicht existiert**; spätere Änderungen an der Datei zusätzlich in der
  Admin-Konsole nachziehen. Der Import enthält **keine Benutzer und keine Secrets**.
  - Client **`andy-frontend`**: öffentlich, nur Authorization Code mit **PKCE (S256)**, Weiterleitungen nur an
    `https://andy.internal/*` und `http://localhost:5173/*`.
  - Realm: Anmeldeseite Deutsch (Standard) und Englisch, „Angemeldet bleiben“, keine Registrierung.
- **Schema-Namen** in der Andy-Datenbank: Service-Name mit `_` statt `-` (z. B. `andy_core`).
- Traefik entfernt das Pfad-Präfix vor der Weiterleitung; Backends kennen ihr Präfix nicht und haben
  lokal und in Produktion dieselben Pfade.

- Das Root-Zertifikat von step-ca muss auf jedem Gerät installiert werden, das Andy nutzt.
- **Backends → Keycloak:** Im Stack holen Backends die Schlüssel **intern per HTTP**
  (`jwk-set-uri: http://keycloak:8080/auth/realms/andy/protocol/openid-connect/certs`); die `issuer-uri` bleibt
  `https://andy.internal/auth/realms/andy` und wird im Token geprüft. Dafür ist kein Truststore nötig.
- **Backends → Kafka:** TLS mit dem Root-Zertifikat von step-ca, das **zur Laufzeit** aus dem read-only
  eingebundenen step-ca-Volume gelesen wird (`/step/certs/root_ca.crt`, PEM). Kein eingechecktes Zertifikat,
  kein Truststore im Image.
- Innerhalb des Stacks löst `andy.internal` über einen **Netzwerk-Alias am Traefik-Service** auf Traefik auf.
- **Lokale Entwicklung:** Backends erreichen Keycloak direkt unter `http://localhost:7080/auth` (ohne Traefik/TLS).
  Die Keycloak-/Issuer-URL ist daher je Umgebung konfigurierbar und nie fest im Code.
- Secrets (DB-Passwörter, Keycloak-Admin, Kafka-Passwörter und -Keystore, CA-Schlüssel und -Passwort) als **Docker Secrets** bzw. außerhalb des Repos
  bereitstellen – nie im Stack-File oder Repo.
- **Spätere Ausbaustufe (nicht umsetzen, solange nicht beauftragt):** Umstieg auf eine Unterdomain der echten
  Domain (Registrar domainprovider.de, Nameserver bei **deSEC**) mit **Let's Encrypt** per DNS-Challenge.
- Sollte später ein zweiter Knoten oder eine zweite Architektur dazukommen, wird eine Registry nötig –
  dann zuerst Vorschläge vorlegen.

## Repository-Struktur

Monorepo mit mehreren Backends (je ein Top-Level-Ordner) und einem Frontend:

```
.
├── AGENTS.md        # Diese Datei – Regeln für Agenten
├── README.md        # Projektbeschreibung für Menschen
├── LICENSE          # MIT-Lizenz
├── swarm/           # Docker-Stack-Dateien (infrastructure.yml, kafka.yml, <backend>.yml) und Configs/Skripte
├── andy-core/       # Erstes Backend: Event-Analyse (Spring Boot, Maven, Jib), Port 7081
├── andy-task/       # Aufgaben: verarbeitet Aufgaben-Events von andy-core, Port 7082
├── andy-alert/      # Warnungen: verarbeitet Alert-Events von andy-core, Port 7083
├── andy-note/       # Notizen: verarbeitet Notiz-Events von andy-core, Port 7084
├── andy-appointment/ # Termine: verarbeitet Termin-Events von andy-core, Port 7085
├── andy-project/    # Projekte: REST, Vorschläge von andy-core, Port 7087
├── andy-mail/       # Quelle E-Mail: holt neue E-Mails per IMAP, Port 7086
├── andy-kafka/      # Quelle Kafka: liest dlt-Topics fremder Cluster, Port 7088
├── <backend-name>/  # Weitere Backends nach demselben Muster
├── e2e/             # E2E-Tests (Playwright) mit eigener Test-Umgebung (Docker Compose)
└── frontend/        # React-Frontend (Vite, npm, nginx-Image: Dockerfile, nginx/)
    ├── docs/        # Visuelle Planung: Wireframes (SVG) und Festlegungen zum Aufbau der Anwendung
    └── src/
        ├── api/     # Generierte Wrapper, ein Unterordner pro Backend (eingecheckt, nicht manuell bearbeiten)
        └── ui/      # Wiederverwendbare, fachneutrale UI-Komponenten auf Basis von Bulma
```

Bei neuen Top-Level-Verzeichnissen diese Übersicht aktualisieren.

## Entwicklungsablauf

### Setup, Build, Test

Setup des Stacks auf dem Server (erster und jeder weitere Start): `./setup.sh` (Wurzelverzeichnis, siehe README).

Alle Projekte und ihre Images auf einmal: `./build.sh [--skip-tests] [projekt …]` (Wurzelverzeichnis; neue Backends
dort in `BACKENDS` eintragen).

Backends (Beispiel `andy-core`, benötigt Java 25 und Docker für Testcontainers):

```bash
cd andy-core

# Bauen, testen, Coverage prüfen
./mvnw verify

# OpenAPI-Spezifikation neu erzeugen (schreibt andy-core/openapi.yaml)
./mvnw verify -Popenapi

# Docker-Image lokal bauen (Jib) -> andy-core:<version> und andy-core:latest
./mvnw package jib:dockerBuild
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

E2E-Tests (benötigen Docker, Java 25 und Node 24; Details in `e2e/README.md`):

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
soll er diese Datei entsprechend ergänzen – knapp und konkret.

# andy

Service von **Version 1** (siehe [V1.md](../V1.md)): ein modularer Monolith mit Mandanten, der die früheren Services (Version 0) ersetzt
hat; Stand und Reihenfolge in [ROADMAP.md](../ROADMAP.md).

## Aufbau

- Hauptpaket `de.kirchrath.andy` mit nur `Application`; jedes **Modul** ist ein Paket direkt darunter
  (`de.kirchrath.andy.<modul>`) mit einem Unterpaket **`api`** für das, was andere Module nutzen dürfen.
- Unter jedem Modul gelten die Schichten aus [docs/java-conventions.md](../docs/java-conventions.md) (`config`, `inbound`,
  `data`, `dto`, `services`, `outbound` …); der `ArchitectureTest` prüft sie für alle Module, Events im `api`-Paket zählen dabei
  als DTOs. `platform.api` enthält gemeinsame Bausteine und die DTOs, die alle Element-Module teilen (`AuditDto`,
  `ElementOriginDto`; ein Schema in `openapi.yaml` statt gleichnamiger Klassen je Modul).
- **Modulgrenzen** prüft der `ArchitectureTest` (`ModuleRules`): ein Modul greift auf andere Module nur über deren `api`-Paket
  zu, und die Module hängen nicht im Kreis voneinander ab. `ModuleRulesTest` zeigt an Beispielklassen (`fixture`), dass die
  Regeln Verstöße finden.

## Modul `platform`

Gemeinsame Bausteine der Module und der beiden Ausgaben (Server, lokal):

- `platform.api`: was alle Module nutzen: `EventPublisher`, `@EventHandler`, `ElementTypes` (ist der Elementtyp eingeschaltet), `TimeProvider`, `UuidProvider`,
  `EntityWithId` sowie `TenantContext`, `TenantRole`, `TenantMemberships`, `ActiveTenants`, `NoTenantContextException`,
  `CurrentUser` (Benutzer der Anfrage bzw. des Events), `TenantEncryption` und `TenantDataKeys` (siehe
  [Verschlüsselung](#verschlüsselung)), `@ServerEdition` (Bean nur in der Server-Ausgabe) sowie `AuditDto`
  und `ElementOriginDto` der Element-Module.
- `platform.config`: Modus (`andy.mode`, `server` oder `local`), `JdbcConfig` (Auditing mit dem `TimeProvider` und `CurrentUser`) und
  `EntityIdCallback` (ID vor dem ersten Speichern).
- `platform.events`: Ereignisbus der Server-Ausgabe (Kafka), `platform.events.local`: Ereignisbus im Prozess.
- `platform.security`: Authentifizierung (Keycloak-JWT bzw. Token der lokalen Ausgabe).
- `platform.tenancy`: Mandant je Anfrage und Schema je Verbindung (siehe unten).

Die Auto-Konfigurationen stehen wie bisher in `META-INF/spring/…AutoConfiguration.imports`. Testkonfigurationen mit
`@EnableAutoConfiguration` tragen `@TestComponent` bzw. `@TestConfiguration`, sonst nimmt der Komponenten-Scan von `Application`
sie mit auf und übernimmt ihre Ausschlüsse.

## Mandantenkontext

- **Ohne Mandant keine Daten:** `TenantContext` hält je Thread den Mandanten. `TenantSchemaDataSource` (um jede `DataSource`
  gelegt) setzt bei jeder Verbindung `SET search_path` auf dessen Schema `t_<uuid ohne Bindestriche>`; ohne Kontext gibt es
  keine Verbindung (`NoTenantContextException`). Den Kontext **„global“** (Schema `andy`, `andy.tenancy.global-schema`)
  setzen nur das Modul `tenant` (Register, Migrationen) und `platform` (lokaler Ereignisbus); der `ArchitectureTest` prüft das.
- **REST:** Jede Anfrage mit Daten geht an **`/t/{tenantId}/…`**. `TenantFilter` (direkt nach den Security-Filtern) prüft die
  Mitgliedschaft (`TenantMemberships`: Server aus dem Claim `andy_tenants: [{id, role}]` mit `OWNER`/`MEMBER`,
  `andy.tenancy.claim`; lokal ist der eine Benutzer Owner aller Mandanten) und bei jeder Anfrage im Register, ob der Mandant
  aktiv ist (`ActiveTenants`); dann läuft die Anfrage im Kontext des Mandanten. Fehlt etwas davon: **`404`**. Ohne Mandant
  gehen nur die offenen Pfade (Health, API-Doku).
- **Events:** `EventPublisher` schreibt den Mandanten des Kontexts in den Header **`andy-tenant`** (`andy.tenancy.header`;
  aus dem Kontext „global“ ohne Header, ohne Kontext `NoTenantContextException`), lokal in die Spalte `tenant_id` des Logs.
  Jeder Handler (`@EventHandler`) läuft im Kontext des Mandanten seines Events; fehlt der Mandant, ist das ein Fehler
  (`MissingEventTenantException`, also Retry und Dead-Letter). Nur Handler mit `global = true` laufen im Kontext „global“; die
  gibt es nur in `tenant` und `platform` (`ArchitectureTest`). Umgesetzt mit einem Proxy um jede Bean mit Handlern
  (`EventHandlerTenantPostProcessor`) und dem Mandanten des Events je Thread (`EventTenant`, auf dem Server gesetzt von
  `TenantHeaderRecordInterceptor`). **Folge:** Handler-Beans sind CGLIB-Proxys; Handler-Methoden dürfen nicht `final` oder
  `private` sein, und von außen nur über Methoden, nie über Felder lesen.
- **Benutzer im Audit:** Alle Entitäten haben `createdBy` und `lastModifiedBy` (Spring Data Auditing über `CurrentUser`):
  die `sub` des angemeldeten Benutzers (lokal `local`), ohne Benutzer `system`. `EventPublisher` schreibt den Benutzer in den
  Header **`andy-user`** (`andy.tenancy.user-header`; ohne Benutzer kein Header), lokal in die Spalte `user_id` des Logs;
  Handler übernehmen ihn für ihre Änderungen (`TenantHeaderRecordInterceptor` bzw. `LocalEventConsumer`).
- **Gesperrte und gelöschte Mandanten:** Vor jedem Handler fragt `platform` das Register (`ActiveTenants.availability`):
  gesperrt ist ein Fehler (`TenantLockedException`, also Retry und Dead-Letter), unbekannt bzw. gelöscht verwirft das Event
  mit einer Warnung.
- **Retry und Dead-Letter (Server):** Jeder Handler nennt sein Retry-Topic (`@EventHandler(retryTopic = …)`,
  `andy_<modul>_<inhalt>_retry` aus der `application.yml`); danach landet das Event im Dead-Letter-Topic des Service
  **`andy_andy_dlt`** (`app.kafka.topics.dlt`). Beide behalten den Header `andy-tenant`. Wiederholungen und Wartezeit gelten
  für beide Ausgaben: `andy.events.retries` (10) und `andy.events.retry-delay` (10 s). Umgesetzt mit `@RetryableTopic` an
  `@EventHandler` und `RetryTopics` (volle Namen statt Suffixe, eigener Scheduler). Das Dead-Letter-Topic liest **ein
  Leser für den ganzen Service** (`DeadLetterReader`, Gruppe `andy-dead-letters`) und loggt jedes Event einmal mit
  Ursprungs-Topic, Mandant und Fehler; die Handler starten keine eigenen Leser.
- **Consumer-Gruppe je Modul (Server):** `ModuleConsumerGroups` setzt für jeden Handler die Gruppe `andy-<modul>` (Paket unter
  `de.kirchrath.andy`), damit Module, die dasselbe Topic lesen, jeweils alle Events bekommen. Lokal hat ohnehin jeder Handler
  seine eigene Position im Log.
- **Push:** STOMP über WebSocket am Endpunkt `/ws` (`app.websocket.endpoint`, Token im Header oder als `access_token`),
  einfacher Broker. Im Servermodus geht jedes Signal zusätzlich über das Topic `andy_platform_push` an die anderen Instanzen
  (`BroadcastPush`, siehe [Betrieb](#betrieb)). Module senden Signale über `Push` (nach dem Commit): `toTenant(path, signal)`
  an **`/topic/tenants/{tenantId}/{path}`** und `toUser(sub, path, signal)` an das Benutzerziel
  **`/user/queue/tenants/{tenantId}/{path}`**, immer für den Mandanten des Kontexts (ohne Mandant ein Fehler; Präfixe
  `app.websocket.tenant-topics` und `app.websocket.user-queues`). Der Handshake braucht keinen Mandanten im Pfad;
  `TenantSubscriptionInterceptor` erlaubt ein `SUBSCRIBE` nur für Ziele eines aktiven Mandanten, in dem der Benutzer
  Mitglied ist, sonst schließt der Server die Sitzung. Clients senden nichts (`SEND` schließt die Sitzung ebenso).
- **Folgen:** Spring Boots Flyway ist aus (`andy` migriert selbst, siehe `tenant`), der Dialekt von Spring Data JDBC steht fest
  (`spring.data.jdbc.dialect: postgresql`, die Erkennung bräuchte eine Verbindung ohne Kontext), und der Datenbank-Check von
  Health ist durch `TenantRegisterHealthIndicator` ersetzt.

## Verschlüsselung

Zugangsdaten (z. B. API-Keys, Passwörter) verschlüsseln die Module mit **`TenantEncryption`** (`platform.api`,
Entscheidungen in [V1.md](../V1.md), „Schlüssel (Schritt 3b1)“):

- **Envelope-Verschlüsselung** mit AES-256-GCM aus dem JDK: Jeder Mandant hat einen eigenen **Datenschlüssel**, verpackt mit
  dem **Hauptschlüssel** und im Register gespeichert (`data_key`); das Löschen des Mandanten vernichtet ihn. Werte werden mit
  dem Datenschlüssel des Mandanten im Kontext verschlüsselt, zufälliger IV je Wert, die ID des Mandanten als zusätzliche
  Daten (ein Wert ist nur in seinem Mandanten lesbar). Format `<Schlüsselversion>:<Base64 von IV und Chiffrat>`, Version `1`.
- **Hauptschlüssel** `app.crypto.master-key` (Base64 von 32 Bytes, z. B. `head -c32 /dev/urandom | base64`), Umgebungsvariable
  **`APP_CRYPTO_MASTER_KEY`**; ohne ihn startet `andy` nicht (`AndyCryptoAutoConfiguration`). Im Server ein Docker-Secret
  (TASK-35), lokal setzt ihn die Hülle aus dem Schlüsselbund (Schritt 9). Ohne Sicherung des Hauptschlüssels sind alle
  Zugangsdaten verloren.
- **Datenschlüssel lesen:** `TenantDataKeys` (Modul `tenant`, `RegisterTenantDataKeys`) liest ihn in einer **eigenen
  Transaktion**, denn verschlüsselt wird in Transaktionen des Mandanten, deren Verbindung das Schema des Mandanten nutzt.
- **Tests:** Hauptschlüssel nur für Tests in `src/test/resources/config/application.yml`.

## Modul `tenant`

Register der Mandanten und ihre Schemas.

- **Register:** Tabelle `tenant` im globalen Schema `andy` (`db/migration/global`, `app.tenant.global-migration-location`): ID (von `andy-admin`), Name, Status (`ACTIVE`, `LOCKED`), Schema `t_<uuid ohne Bindestriche>` und der verpackte Datenschlüssel (`data_key`, beim Anlegen erzeugt).
- **Schemas der Mandanten:** `TenantSchemas` legt sie mit Flyway an und migriert sie (`app.tenant.migration-location`,
  `db/migration/tenant`) bzw. löscht sie.
- **Abläufe** (`TenantApplicationService`): anlegen (ein wiederholtes Anlegen meldet einen aktiven Mandanten nur erneut als
  bereit), sperren, entsperren (migriert und aktiviert), löschen (Schema und Eintrag), beim Start erst das globale Schema
  und dann alle aktiven migrieren (`TenantStartupMigration`, bevor der Webserver Anfragen annimmt). `RegisterActiveTenants`
  beantwortet für den `TenantFilter`, ob ein Mandant aktiv ist. Schlägt eine Migration fehl, wird **nur dieser Mandant gesperrt**. Unbekannte Mandanten werden
  mit einer Warnung übergangen.
- **Rückmeldung:** nach dem Commit `TenantStatusEventDto(id, status)` auf `andy_tenant_status`
  (`app.kafka.topics.tenant-status`): `READY` nach erfolgreicher Migration, `FAILED` nach fehlgeschlagener, `DELETION_REQUESTED` beim
  Löschantrag eines Owners, `DELETED` nach dem Löschen; Key ist die ID des Mandanten. Beschrieben in [kafka-api.yaml](kafka-api.yaml); `GenerateOpenApiTest` (Profil
  `openapi`) schreibt sie und ihre Kopie `andy-admin/src/main/resources/kafka-api/andy.yaml`, dazu `openapi.yaml` (springdoc).
- **Stand aus `andy-admin`:** `AdminTenantEventHandler` (global, ohne Mandantenkontext) liest `andy_admin_tenant`
  (`app.kafka.topics.admin-tenant`, Retry `andy_andy_tenant_retry`); die DTOs entstehen beim Build aus der Kopie
  `src/main/resources/kafka-api/andy-admin.yaml` (Package `tenant.dto.admin`). `PROVISIONING` legt an bzw. migriert einen
  gesperrten Mandanten erneut (ein aktiver meldet `READY` noch einmal), `ACTIVE` entsperrt, `LOCKED` und
  `DELETION_REQUESTED` sperren, `DELETING` löscht (ein unbekannter Mandant meldet sofort `DELETED`), `FAILED` und `DELETED`
  ändern nur die Daten. Name, Größengrenze (`max_file_size_bytes`) und Version des Events (`admin_version`) stehen im
  Register; ein Event, das nicht neuer ist, wird verworfen.
- **`openapi-local.yaml`:** Die lokale Ausgabe hat Endpunkte, die der Server nicht hat (Verwaltung der Mandanten). `GenerateLocalOpenApiTest`
  (Profil `openapi`) startet `andy` mit `andy.mode=local` und schreibt die vollständige Spec der lokalen Ausgabe; das Frontend erzeugt daraus
  `localSchema.d.ts` (`npm run generate:api:andy-local`) und nutzt es nur für die Mandantenverwaltung (`AndyLocalClient`).
- **Offene Pfade und Fehlerstatus:** `OPEN_PATHS` (ohne Token und Mandant) enthält auch `/error`, damit der Status eines Fehlers (z. B. `404` für einen
  unbekannten Mandanten) nicht als `401` ankommt; `/tenants/*` braucht lokal keinen Mandanten im Pfad (`TenantFilter`).
- **Mandanten der lokalen Ausgabe** (`LocalTenantController`, nur `andy.mode=local`): **`POST /tenants`** `{name}` → `201`
  mit `TenantListItemDto` (neue UUID, Rolle `OWNER`), **`PUT /tenants/{id}`** `{name}` benennt um (`404` bei unbekannter ID),
  **`DELETE /tenants/{id}`** → `204`: löscht Schema und Datenschlüssel **sofort**; der **letzte** Mandant wird nie gelöscht
  (`409`), unbekannt `404`. Der erste Start legt den Mandanten „Persönlich“ an, wenn das Register leer ist
  (`LocalStartTenant`, nach der Migration in `TenantStartupMigration`).
- **Löschantrag eines Owners:** **`POST /t/{tenantId}/deletion-request`** (`TenantController`, nur Server-Ausgabe, lokal
  `404`) antwortet `202` und meldet `DELETION_REQUESTED` an `andy-admin`; der Header `andy-user` nennt den Owner. Nur
  `OWNER`, sonst `403`. `andy` ändert dabei nichts: gesperrt wird erst, wenn `andy-admin` den Antrag angenommen hat
  (`andy_admin_tenant` mit `DELETION_REQUESTED`); gelöscht nach der Frist von `andy-admin` (`DELETING`).

## Modul `task`

Aufgaben des Mandanten (Entscheidungen in [V1.md](../V1.md), „Aufgaben in `andy` (Schritt 3a)“), nach dem Vorbild von
`andy-task`.

- **Tabelle `task`** im Schema des Mandanten: Titel, Beschreibung, Fälligkeit, Priorität (`LOW`, `NORMAL`, `HIGH`,
  `CRITICAL`), Status (`OPEN`, `DONE`), Erledigt-Datum, `edited`, Herkunft (`source`: `MANUAL`, `MAIL` oder `CALENDAR`; `source_id`; `source_revision` bei `CALENDAR`; `origin_from`, `origin_subject` bei E-Mails), Audit mit Benutzer und `version`. Ohne Lebensbereich (den
  ersetzt der Mandant), Projekt: siehe Modul `project` (Tags: siehe unten).
- **Entstehen aus der Analyse** (Handler ab Schritt 3b) **oder aus einem Kalender** (`SourceTaskEventHandler`, Schritt 4b: `source = CALENDAR`,
  `source_id` = ID des Eintrags, `source_revision` = zuletzt angewandte Revision; ältere und gleiche werden verworfen; eine neue Revision
  überschreibt nur **unbearbeitete** Aufgaben samt Status, bei bearbeiteten wird nur die Revision vermerkt; wird der Eintrag gelöscht, ist die
  Aufgabe **erledigt**, auch wenn sie bearbeitet war); manuelles Anlegen gibt es in Version 1 nicht.
- **REST** unter **`/t/{tenantId}/tasks`**: Liste (seitenweise, fällige zuerst, ohne Fälligkeit zuletzt; `?status=`),
  `/due?from=&to=` (fällig in `[from, to)`, eine Seite), Details, `PUT` mit `version` (`409` bei Konflikt; zählt als
  Bearbeitung), `POST …/complete` und `…/reopen` (wiederholt ohne Änderung).
- **Tags (3f):** Tabelle `task_tag` (`TaskTags`, `@Transient`-Liste `tags` an der Aufgabe; Regeln in `platform.api.TagNames`:
  klein, ohne `#`, einfache Leerzeichen, höchstens 30 Zeichen, ohne Duplikate, höchstens 20 je Aufgabe). `tags` stehen in den
  Daten, im Event, in den Listen und im `PUT` (ohne `tags` entfallen alle; zählt als Bearbeitung); Filter `?tag=` und
  `GET …/tasks/tags` (alle benutzten Tags, sortiert). Aus der Analyse kommen bis zu 10 Tags (`AnalysisTaskEventDto.tags`).
- **Nach jeder Änderung** (nach dem Commit): `TaskEventDto(id, audit, data)` auf **`andy_task_task`**
  (`app.kafka.topics.task`, Key = ID; Event-Records im Paket `task.api`) und das Signal `TaskChangedDto(id)` an
  `/topic/tenants/{tenantId}/tasks` (`app.websocket.paths.tasks`).

## Modul `appointment`

Termine des Mandanten (Entscheidungen in [V1.md](../V1.md), „Termine in andy (Schritt 3d)“), nach dem Vorbild von
`andy-appointment` und wie `task` aufgebaut.

- **Tabelle `appointment`**: Titel, Beginn, Ende (optional, nicht vor dem Beginn), `all_day`, Ort, Beschreibung, Status
  (`SCHEDULED`, `CANCELLED`), Absage-Datum, `edited`, Herkunft (`source`: `MANUAL`, `MAIL`, `CALENDAR`, `source_id`, `source_revision`, `origin_from`, `origin_subject`), Audit mit
  Benutzer und `version`. `effective_end` (nur intern) ist der Zeitpunkt, zu dem der Termin vorbei ist (Ende, ohne Ende der Beginn,
  ganztägig das Ende des letzten Tages); ganztägige Termine beginnen um 00:00 Ortszeit, `end` ist der letzte Tag. Tags wie bei Aufgaben (`appointment_tag`, `AppointmentTags`, `GET …/appointments/tags`, `?tag=` zusätzlich zu `period`; 3f2); Projekt: siehe Modul `project`.
- **Entstehen aus der Analyse oder aus einem Kalender** (`SourceAppointmentEventHandler`, Schritt 4b: `source = CALENDAR`, `source_revision`; wie bei
  Aufgaben; wird der Eintrag gelöscht, wird der Termin **abgesagt**, auch wenn er bearbeitet war; eine neue Revision stellt einen
  unbearbeiteten abgesagten Termin wieder her). Aus der Analyse: der Handler `AnalysisAppointmentEventHandler` legt aus `AnalysisAppointmentEventDto`
  (`andy_analysis_appointment`, Retry `andy_appointment_analysis_retry`) einen geplanten Termin an; dieselbe ID zweimal legt nur
  einen an, ein Ende vor dem Beginn entfällt.
- **REST** unter **`/t/{tenantId}/appointments`**: Liste (`period` `UPCOMING` (Standard, früheste zuerst, laufende zählen
  dazu), `PAST` (späteste zuerst) oder `ALL`; seitenweise), `/range?from=&to=` (Überschneidung mit `[from, to)`, eine Seite,
  früheste zuerst), Details, `PUT` mit `version` (`409` bei Konflikt, `400` bei Ende vor Beginn; zählt als Bearbeitung),
  `POST …/cancel` und `…/restore` (wiederholt ohne Änderung).
- **Nach jeder Änderung** (nach dem Commit): `AppointmentEventDto` auf **`andy_appointment_appointment`** (auch in
  `kafka-api.yaml`) und das Signal `AppointmentChangedDto(id)` an `/topic/tenants/{tenantId}/appointments`.

## Modul `note`

Notizen des Mandanten (Entscheidungen in [V1.md](../V1.md), „Notizen in andy (Schritt 3e)“), nach dem Vorbild von `andy-note`
und wie `task` und `appointment` aufgebaut.

- **Tabelle `note`**: Titel, Zusammenfassung, Status (`ACTIVE`, `ARCHIVED`), Archiv-Datum, `edited`, Herkunft (`source`,
  `source_id`, `origin_from`, `origin_subject`), Audit mit Benutzer und `version`. Tags wie bei Aufgaben (`note_tag`, `NoteTags`, `GET …/notes/tags`, `?tag=`; 3f2), Projekt: siehe Modul `project`.
- **Entstehen nur aus der Analyse:** `AnalysisNoteEventHandler` legt aus `AnalysisNoteEventDto` (`andy_analysis_note`, Retry
  `andy_note_analysis_retry`) eine aktive Notiz an; dieselbe ID zweimal legt nur eine an.
- **REST** unter **`/t/{tenantId}/notes`**: Liste (seitenweise, neueste zuerst, `?status=`), Details, `PUT` mit `version`
  (`409` bei Konflikt; zählt als Bearbeitung), `POST …/archive` und `…/restore` (wiederholt ohne Änderung).
- **Nach jeder Änderung** (nach dem Commit): `NoteEventDto` auf **`andy_note_note`** (auch in `kafka-api.yaml`) und das Signal
  `NoteChangedDto(id)` an `/topic/tenants/{tenantId}/notes`.

## Modul `tag`

Lernt, welche Tags der Mandant benutzt. `ElementEventHandler` liest die Änderungen von Aufgaben, Terminen und Notizen
(`andy_task_task`, `andy_appointment_appointment`, `andy_note_note`; Retry `andy_tag_<element>_retry`) und merkt sich jedes Tag
in der Tabelle `tag` (`name` eindeutig, `last_used_at` = Zeit der neuesten Änderung, die es gesetzt hat; eine ältere Änderung
ändert nichts). Entfernte Tags bleiben bekannt. `platform.api.KnownTags.newest()` liefert die **50 zuletzt benutzten** Tags (neueste
zuerst); die Analyse reicht sie der KI als Vorschläge an. Keine REST-Endpunkte.

## Modul `project`

Projekte sammeln Aufgaben, Termine und Notizen zu einem Thema (Umzug, Steuererklärung). Sie werden **nie gelöscht** und haben
keine Unterprojekte; der Lebensbereich entfällt (den ersetzt der Mandant).

- **Daten:** Tabelle `project` (`name`, `name_key` = Name ohne Groß-/Kleinschreibung, `description`, `status`, Audit mit Benutzer und
  `version`). Der Name ist unter den nicht abgelehnten Projekten eindeutig (Index `project_name_key`, nicht beachtet werden
  `REJECTED`).
- **Status:** `PROPOSED` (Vorschlag der KI, ab 3g3), `ACTIVE`, `ARCHIVED`, `REJECTED`. Übergänge: `PROPOSED → ACTIVE` (`confirm`) oder
  `REJECTED` (`reject`), `ACTIVE → ARCHIVED` (`archive`), `ARCHIVED → ACTIVE` (`reactivate`); derselbe Status noch einmal ändert
  nichts, jeder andere Übergang antwortet mit `409`. Umbenennen nur bei `PROPOSED` und `ACTIVE`. Von Hand angelegte Projekte sind sofort
  `ACTIVE`.
- **REST** unter **`/t/{tenantId}/projects`**: Liste (seitenweise, neueste zuerst, `?status=`), `POST` (`201` mit `ResourceReferenceDto`,
  `409` bei doppeltem Namen), Details, `PUT` mit `version` (`409` bei Konflikt oder doppeltem Namen), `POST …/{id}/archive|reactivate|confirm|reject`.
- **Nach jeder Änderung** (nach dem Commit): `ProjectEventDto(id, audit, data)` auf **`andy_project_project`** (Key = ID) und das Signal
  `ProjectChangedDto` an `projects`.
- **Am Element (3g2):** Aufgaben, Termine und Notizen haben ein optionales `projectId` (Spalte `project_id`, in Daten, Event und Listen). Gesetzt wird es
  über `PUT` (ohne `projectId` entfällt es; zählt als Bearbeitung). Die Prüfung läuft über `platform.api.ProjectLookup` (umgesetzt in
  `project.inbound`, wie `KnownTags`, damit es keinen Modulzyklus gibt): ein unbekanntes oder nicht aktives Projekt antwortet mit `400`, ein
  bereits gesetztes darf bleiben. Die Listen filtern per `?project=` (zusammen mit den anderen Filtern). Wird ein Projekt abgelehnt
  (`REJECTED`), entfernt der `<Modul>ProjectEventHandler` (`andy_project_project`, Retry `andy_<modul>_project_retry`) es von den
  **unbearbeiteten** Elementen (bearbeitete behalten es; Veröffentlichung wie bei jeder Änderung).
- **Aus der Analyse (3g3a):** Die Eingabe kann ein `projectId` tragen (`POST …/inputs`, nur ein aktives Projekt, sonst `400`; Spalte
  `input.project_id`); die Analyse gibt es als `projectId` in den `Analysis…EventDto`s an alle gefundenen Elemente weiter. Zuordnung und
  Vorschläge durch die KI: siehe 3g3b.
- **KI ordnet zu (3g3b):** Hat die Eingabe kein `projectId`, stellt die Analyse vor den Typen **eine** Frage an die KI (Prompt
  `prompts/project.st`) mit den aktiven und vorgeschlagenen Projekten (`ProjectLookup.options()`); das Ergebnis gilt für alle Elemente der
  Eingabe. Die KI wählt ein vorhandenes Projekt (eine unbekannte ID wird ignoriert), nennt einen Namen (ein vorhandener Name nimmt das
  bestehende Projekt) oder schlägt ein neues vor: `AnalysisElementPublisher.publishProject` veröffentlicht `AnalysisProjectEventDto` auf
  `andy_analysis_project` (feste ID je Eingabe, doppelte Analysen legen nichts doppelt an; Retry `andy_project_analysis_retry`), der
  `AnalysisProjectEventHandler` legt es als `PROPOSED` an – ist der Name schon vergeben, als `REJECTED` (die Elemente verlieren es dann
  durch das Abräumen). Ein von Hand gesetztes `projectId` hat Vorrang; scheitert die Entscheidung, scheitert die Analyse (mit Wiederholung).

## Modul `analysis`

Analyse der Eingaben (Entscheidungen in [V1.md](../V1.md), „Teilschritte von 3b“); bisher die **KI-Einstellung des Mandanten**
(3b2), die **Eingaben** und ihre **Analyse** (3b3) sowie die **Element-Typen** (3c).

- **Tabelle `ai_setting`** im Schema des Mandanten, höchstens eine Zeile: Anbieter (`OLLAMA`, `ANTHROPIC`, `OPENAI`), Basis-URL
  (leer = Standardadresse des Anbieters), Modell, **API-Key verschlüsselt** mit dem Datenschlüssel des Mandanten
  (`TenantEncryption`), Audit mit Benutzer.
- **REST** unter **`/t/{tenantId}/settings/ai`, alles nur für Owner** (Mitglieder `403`): `GET` (Anbieter, URL, Modell,
  `apiKeySet`; der Key wird nie ausgegeben, `404` ohne Einstellung), `PUT` (mit `apiKey` wird er ersetzt, ohne bleibt der alte)
  und `POST …/test` (fragt den Anbieter etwas Kleines, `ok` und `message` wie in V0; `app.ai-test.prompt`, `timeout`).
- **Basis-URL (`BaseUrlPolicy`):** Server: nur **https**, ohne Benutzerangaben, und der Host darf nicht auf private, Loopback-,
  Link-Local-, Multicast- oder Unique-Local-Adressen zeigen (sonst `400`), damit ein Mandant keine Dienste des Servers erreicht
  (SSRF); ohne Adresse nur für Anthropic und OpenAI. Ollama nur, wenn der Betreiber es für den Mandanten freigeschaltet hat (`ollamaAllowed` aus `andy-admin`, `TenantLimits.ollamaAllowed`); dann ist jede http(s)-Adresse erlaubt, auch private (akzeptiertes SSRF-Risiko, TASK-55). `GET /settings/ai` nennt `ollamaAllowed`. Lokal ist jede Adresse erlaubt.
  Die Prüfung gilt beim Speichern und beim Test.
- **Testschalter `app.allow-private-hosts`** (Standard aus, **nur** für die E2E-Umgebung, `e2e/docker-compose.yml`): mit `true` ersetzen
  `PermissiveBaseUrlPolicy` und `PermissiveHostPolicy` die Adressprüfungen der Server-Ausgabe (KI, Quellen, Ziele), damit KI-Stub
  und Test-Mailserver im privaten Netz erreichbar sind. Nie in Produktion setzen.
- **Spring AI 2.1.0** (Ollama, Anthropic, OpenAI); die Modelle baut `ChatModelFactory` je Aufruf aus der
  Einstellung des Mandanten, die Auto-Konfiguration ist mit `spring.ai.model.*: none` abgeschaltet.

- **Eingaben (3b3 i):** Tabelle `input` (Text bis 10 000 Zeichen, Status `RECEIVED`/`QUEUED`/`ANALYZED`/`FAILED`, `attempts`,
  Audit mit Benutzer). **`POST /t/{tenantId}/inputs`** (jedes Mitglied) antwortet `202` mit `{id}`; **`GET`** listet alle Eingaben
  des Mandanten seitenweise, neueste zuerst (`page`, `size`); **`POST …/{id}/retry`** setzt `FAILED` auf `RECEIVED` zurück
  (`attempts` = 0), sonst `409`, unbekannt `404`. Nach dem Commit geht ein Signal `InputChangedDto(id)` an `/topic/tenants/{id}/inputs`
  (`app.websocket.paths.inputs`). `ResourceReferenceDto` liegt jetzt in `platform.api`. Die Migration `V5` ersetzt den eindeutigen
  Index `task_source` durch einen normalen, da `sourceId` die ID der Eingabe ist.

- **Pfad zur Aufgabe (3b3 ii):** `analysis.api.AnalysisTaskEventDto` (`id` = ID der neuen Aufgabe, `inputId`, Titel,
  Beschreibung, Fälligkeit, Priorität) auf `app.kafka.topics.analysis-task` (`andy_analysis_task`, Retry
  `andy_task_analysis_retry`); der Handler im Modul `task` legt daraus eine offene Aufgabe (`MANUAL`, `sourceId` = Eingabe) an und
  veröffentlicht sie wie jede Änderung; dieselbe Aufgaben-ID zweimal legt nur eine an. Das Event ist intern und steht nicht in
  `kafka-api.yaml`. 

- **Planer und Arbeiter (3b3 iii):** `AnalysisScheduler` läuft alle `app.analysis.plan-interval` (5 s; `app.analysis.planner`
  schaltet ihn ab, in den Tests aus) und geht reihum durch alle aktiven Mandanten (`ActiveTenantIds` aus `platform.api`, vom
  Mandantenregister; der Start rotiert je Lauf). Je Mandant ohne KI-Einstellung: nichts. Sonst nimmt `plan()` Aufträge, deren
  Lease (`lease`, 10 min) abgelaufen ist, als fehlgeschlagenen Versuch zurück und stellt freie Plätze (`max-queued`, 2) mit den
  ältesten fälligen Eingaben (`RECEIVED`, `next_attempt_at` erreicht) auf `QUEUED` und veröffentlicht je einen Auftrag
  `AnalysisJobDto` auf `andy_analysis_job` (nach dem Commit; ein verlorener Auftrag wird mit der Lease wieder eingesammelt). Bei
  mehreren Instanzen schützt `@Version` vor doppeltem Zugriff (der Lauf des Mandanten wird zurückgerollt, nächster Lauf).
- **Arbeiter:** `AnalysisJobHandler` (`@EventHandler`) ruft `begin` (Transaktion: Text, Einstellung, entschlüsselter Key, Prüfung
  der Basis-URL), dann **außerhalb einer Transaktion** `ElementExtractor` (Spring AI, Timeout `timeout`, Antwort als Liste, ungültige Einträge entfallen), veröffentlicht je Aufgabe `AnalysisTaskEventDto` und je Termin
  `AnalysisAppointmentEventDto`, je Notiz `AnalysisNoteEventDto` (feste IDs, daher ohne Duplikate bei Wiederholung) und ruft `complete` (`ANALYZED`) mit den gefundenen Elementen: Tabelle `input_element` (Migration V43: Elementtyp, ID des Elements, Titel, Reihenfolge; eine erneute Analyse ersetzt sie), in der Eingabeliste als `elements` je Eingabe (`InputElementDto`). Das sind die Elemente, **die die KI gefunden hat**; ein Modul, das eines als Dublette oder Duplikat übergeht, meldet das nicht zurück. Ein Fehler ist kein Fehler des
  Handlers, sondern ein Versuch: `fail` zählt `attempts`, trägt `failure` ein (höchstens 500 Zeichen) und setzt
  `next_attempt_at` mit Backoff `backoff-base` (1 min) verdoppelt bis `backoff-max` (60 min); ab `max-attempts` (5) ist die
  Eingabe `FAILED` (dann `…/retry`). **KI nicht erreichbar** (alle Anbieter; `AiReachability` prüft vor der Analyse und nach einem Fehler,
  Verbindungsaufbau höchstens `reach-timeout`, 5 s): kein Versuch, sondern `postpone` – die Eingabe und alle anderen fälligen warten
  (`RECEIVED`, `waitingForAi`) und werden nach `unreachable-interval` (1 min) erneut versucht, ohne Grenze und in der Reihenfolge ihrer Eingabe.
  Findet niemand die Adresse (Tippfehler oder ein ausgeschalteter Rechner mit Namen im Heimnetz), zeigt die Eingabe diesen Grund (`aiAddressUnknown`). Jede Antwort, auch ein Fehler
  des Anbieters, gilt als erreichbar. „Fragen an Andy“ wartet nicht, sondern meldet den Fehler wie bisher. Die KI wird **je Typ einzeln** gefragt (`ElementExtractor`: Aufgaben mit `prompts/task.st` (Werbung, Newsletter und automatische Benachrichtigungen liefern nie eine Aufgabe), Termine mit `prompts/appointment.st`, Notizen mit `prompts/note.st` (liefert nichts, wenn die Eingabe kein dauerhaft nützliches Wissen enthält, z. B. Newsletter oder Bestätigungen); ID der Elemente aus Eingabe, Typ und Position); die Prompts fragen auch nach Tags (höchstens 10) und nennen die bekannten Tags des Mandanten (`{knownTags}`, ohne „(none yet)“; `AnalysisRequestDto.knownTags`, beim `begin` aus `platform.api.KnownTags` (umgesetzt in `tag.inbound`, damit `analysis` nicht von `tag` abhängt: `tag` liest Events von `task`, und `task` kennt `analysis`)).

- **Element-Typen (3c):** Welche Typen (`TASK`, `APPOINTMENT`, `NOTE`) die Analyse sucht, steht je Mandant in der Tabelle
  `disabled_element_type` (**eine Zeile nur für einen ausgeschalteten Typ**, ohne Zeile ist er aktiv; ein neuer Mandant startet
  mit allen aktiv). **Nur Owner** (Mitglieder `403`): `GET /t/{tenantId}/settings/element-types` (alle Typen mit `active`) und
  `PUT …/{type}` mit `{active}` (wiederholt ohne Änderung). Der Arbeiter liest die aktiven Typen beim Start (`begin`) und fragt
  nur diese; ein Mandant ohne aktiven Typ wird vom Planer übersprungen, ein Job, dessen Typen inzwischen alle aus sind, geht ohne
  fehlgeschlagenen Versuch zurück auf `RECEIVED`.

- **Link als Eingabe:** Besteht eine Eingabe nur aus einem http(s)-Link, liest der Worker (`AnalysisJobHandler`, außerhalb jeder
  Transaktion) die Seite (`PageReader`) und analysiert „Link + Titel + Text“; die gespeicherte Eingabe bleibt der Link. Jede Adresse
  (auch nach einer Weiterleitung, höchstens `app.analysis-page.max-redirects`) prüft die `HostPolicy` (Server: nur öffentliche
  Hosts, nur https; keine Zugangsdaten in der Adresse). Nur HTML und Text, höchstens `app.analysis-page.max-bytes` (200 000)
  werden gelesen, `app.analysis-page.timeout` (20 s) je Anfrage. Kann die Seite nicht gelesen werden, ist das ein Analysefehler
  (Grund am Input, später neuer Versuch).

## Modul `source`

Quellen, **je Mitglied** (Schritt 4; bisher E-Mail per IMAP und Kalender per CalDAV). Entscheidungen in [V1.md](../V1.md) („Quellen in andy“).

- **Entität `source`** (Tabelle `source`, Migration V17): `owner` (`sub`), `type` (`MAIL_IMAP`, `CALENDAR_CALDAV`), `name`, `host`, `port` (Standard 993; nur IMAP),
  `url` (nur CalDAV), `username`, `password` (verschlüsselt mit dem Datenschlüssel des Mandanten, nie in Antworten: nur `passwordSet`), `mailbox`
  (Standard `INBOX`; nur IMAP), `since` (Tag, ab dem beim ersten Abruf gelesen wird), Audit mit `version`.
- **REST** `/t/{tenantId}/sources`: `GET` (eigene, nach Name), `POST` (`201` mit ID), `GET/PUT/DELETE /{id}`. `PUT` mit `version`
  (`409` bei Konflikt), ohne neues `password` bleibt das alte; Typ und `since` bleiben. **Nur der Eigentümer** sieht und ändert eine
  Quelle (auch Owner nicht fremde: `404`).
- **Host-Regel** (`SourceHostPolicy`): Server-Ausgabe nur öffentliche Adressen (Schutz gegen SSRF, wie bei der KI; sonst `400`), lokale
  Ausgabe alles. Verbindungen immer mit TLS.
- **Verbindungstest** `POST …/sources/{id}/test` (nur Eigentümer): meldet sich an und öffnet das Postfach; Antwort `{success, message}`.
- **Abruf (4a2):** `SourceScheduler` (`app.source.poller`, `app.source.poll-interval`, Standard jede Minute; je Mandant reihum) ruft
  `SourcePollDomainService` auf: je Quelle ein `ImapMailClient` (nur TLS, nur lesend, Zeitlimit `app.source.timeout`, zusätzliche
  Sitzungseigenschaften `app.source.session`). **Zustand** in `source_cursor` (UIDVALIDITY und letzte UID, getrennt von `source`, damit
  Lesen die `version` der Quelle nicht ändert). Beim ersten Abruf (oder geänderter UIDVALIDITY) werden die Mails **ab `since`** gelesen
  (IMAP-Suche nach Empfangsdatum), danach alle mit größerer UID. **Höchstens `max-per-poll` (50) Mails je Abruf und Quelle**, der Rest
  beim nächsten. Je Mail ein Event `SourceInputEventDto` auf `andy_source_input` (ID aus Quelle, UIDVALIDITY und UID; Retry
  `andy_analysis_source_retry`); die Position rückt erst nach dem Veröffentlichen vor (doppelte Mails ignoriert die Analyse). Eine
  fehlschlagende Quelle hält die anderen nicht auf (Warnung im Log). **Mailtext:** Zeilen `From`, `To`, `Subject`, `Received`,
  `Attachments` (nur Namen), Leerzeile, Text (Klartext bevorzugt, sonst HTML per jsoup, höchstens `max-text-length`). **PDF-Anhänge (TASK-42):** `EmailParser` liest PDF-Anhänge
  (Typ `application/pdf` oder Name `.pdf`, höchstens die Dateigrenze des Mandanten, nicht lesbare werden ausgelassen); `SourceInputPublisher` legt sie über
  `InputAttachments` (Plattform-Schnittstelle, Umsetzung im Modul `document`) mit der Eingabe-ID als Eigentümer ab, das Event trägt keine Dateien. Siehe Modul `document`.
- **Herkunft (4a2):** `analysis` legt aus dem Event eine Eingabe an (`SourceInputEventHandler`; Spalten `source_id`, `external_id`, `origin_from`,
  `origin_subject`; eindeutig je Quelle und `external_id`). Die Analyse trägt `origin` (`ElementOriginDto`: `sourceId`, `from`, `subject`) in die
  Events der Elemente; Aufgabe, Termin und Notiz speichern `source = MAIL` (sonst `MANUAL`) und `origin_source_id`, `origin_from`, `origin_subject`
  (in `data.origin`).
- **Ausschlüsse (TASK-18):** Mail-Quellen haben drei Listen (`excludedSenders`, `excludedSubjects`, `excludedTexts`, je höchstens 50 Texte
  zu 200 Zeichen; Spalten `excluded_*` als `TEXT[]`, bereinigt: gekürzt, ohne Leere und Duplikate, nur bei Mail-Quellen). Enthält Absender,
  Betreff oder Text einer abgeholten Mail (Groß-/Kleinschreibung egal) einen der Texte, wird sie **nicht analysiert**, die UID gilt
  trotzdem als gelesen; `source_cursor.skipped_mails` zählt sie (in `SourceDto.skippedMails`). Es gibt nur Ausschluss-Regeln, keine Einschluss-Regeln.
- **Fehler (4a3):** Ein fehlgeschlagener Abruf zählt in `source_cursor.failures` (zurück auf 0 beim nächsten erfolgreichen Abruf). Lehnt der
  Server die Anmeldung ab, oder schlagen `app.source.failures-until-notification` (5) Abrufe nacheinander fehl, entsteht die Benachrichtigung
  `SOURCE_RECONNECT` für den Eigentümer (`Notifications.raise`); der nächste erfolgreiche Abruf und das Löschen der Quelle nehmen sie zurück
  (`Notifications.resolve`). **Backoff (4c):** Nach jedem fehlgeschlagenen Abruf
  wartet die Quelle `app.source.backoff-base` (1 Minute) × 2^Fehler, höchstens `app.source.backoff-max` (1 Stunde); die Zeit steht in
  `source_cursor.next_attempt` (Migration V22), vorher überspringt der Abruf die Quelle, ein Erfolg setzt sie zurück. Antwortet ein CalDAV-Server
  mit `429`, wartet die Quelle `Retry-After` (mindestens die Basis, höchstens das Maximum; ohne lesbare Angabe die Basis), **ohne** als Fehler
  zu zählen und ohne Benachrichtigung.
- **Gmail und Microsoft per OAuth (4d):** Quellen `MAIL_GMAIL` und `MAIL_MICROSOFT` haben feste Server (`imap.gmail.com`,
  `outlook.office365.com`, Port 993), **kein Passwort**: `username` ist die E-Mail-Adresse. Das Mitglied legt die Quelle an und ruft
  `POST …/sources/{id}/connect` auf (`{url}`, nur Eigentümer, `400` bei anderem Typ oder wenn der Anbieter auf dem Server nicht
  eingerichtet ist); der Browser geht zum Anbieter, dessen Antwort `GET /oauth/callback?code&state` (**ohne Anmeldung**, in `OPEN_PATHS`;
  Antwort als einfacher Text) beendet: `OAuthState` ist signiert (HMAC mit `app.oauth.state-secret`), 10 Minuten gültig und nennt
  Mandant, Quelle und Mitglied; `OAuthClient` tauscht den Code gegen das **Refresh-Token**, das verschlüsselt anstelle des Passworts in
  `source.password` liegt (`passwordSet` zeigt, ob verbunden). Vor dem Verbinden wird die Quelle nicht gelesen. Jeder Abruf holt ein neues
  Access-Token (`ImapAccounts`) und meldet sich per IMAP `XOAUTH2` an; lehnt der Anbieter das Refresh-Token ab (`400`/`401`), gilt das als
  Anmeldefehler (Benachrichtigung `SOURCE_RECONNECT`, erneutes Verbinden löst sie). **Konfiguration:** Jeder Mandant hinterlegt seine **eigene OAuth-App** (Modul `oauthapp`, `GET /t/{tenantId}/settings/oauth`,
  `PUT`/`DELETE …/settings/oauth/{provider}`, nur Owner, derzeit `GOOGLE`): Client-ID und optional Client-Secret (mit dem Datenschlüssel des Mandanten
  verschlüsselt, nie in Antworten); der `OAuthGateway` liest die App über `OAuthApplications` aus dem Mandanten des Kontexts, ohne App gilt der Anbieter als
  nicht eingerichtet. Der Betreiber stellt nur `app.oauth.redirect-url` (öffentliche Adresse des Callbacks, wie beim Anbieter eingetragen) und
  `state-secret`; `app.oauth.providers.google|microsoft.auth-url`/`token-url`/`api-url` (Microsoft: `tenant`, Standard `common`) überschreiben die Adressen des Anbieters.
  Scopes: Google `https://mail.google.com/`, Microsoft `IMAP.AccessAsUser.All offline_access`.
- **PKCE und Desktop-Clients:** Jede Zustimmung läuft mit **PKCE** (`S256`): Der `code_verifier` wird aus dem signierten State abgeleitet
  (`OAuthState.codeVerifier`, HMAC mit `state-secret`, nichts gespeichert, jede Instanz findet ihn wieder), zum Anbieter geht nur die
  `code_challenge`. `client-secret` ist **optional** (Desktop-Clients etwa von Microsoft haben keines; leer wird nicht gesendet).
  **Lokale Ausgabe:** `andy-local` setzt `app.oauth.redirect-url` auf `http://127.0.0.1:<Port des Gateways>/api/andy/oauth/callback` und
  ein zufälliges `state-secret` je Start; der Browser des Systems landet dort (`/oauth/callback` ist offen, das Gateway lässt nur
  Loopback zu). Die OAuth-App (Client-ID) trägt der Benutzer wie auf dem Server in den Einstellungen ein; die Refresh-Tokens liegen wie auf dem Server verschlüsselt in der
  Datenbank, geschützt durch den Datenschlüssel des Mandanten und damit durch den Hauptschlüssel aus dem Schlüsselbund.
- **Ziele, Verwaltung (5a-2a):** Modul `target`, `/t/{tenantId}/targets` (Liste, anlegen, lesen, ändern, `…/test`, löschen). Ein Ziel gehört dem
  Mitglied und hat eine Art (`APPOINTMENT`, `TASK`), eine https-Adresse eines CalDAV-Kalenders (Hostprüfung über `HostPolicy` aus
  `platform.api`, wie bei Quellen), `username` und `password` (verschlüsselt, nie ausgegeben); **höchstens eines je Mitglied und Art**
  (sonst `409`). `paused` hält die Übertragung an. 
- **Ziele, Übertragung (5a-2b):** `target` hört auf `andy_task_task` und `andy_appointment_appointment` (Retry-Topics `andy_target_task_retry`,
  `andy_target_appointment_retry`). Ein Element geht in das Ziel **seiner Art** des Mitglieds, das es ausgelöst hat (`triggeredBy`); ohne Auslöser
  oder Ziel passiert nichts, Bestand vor dem Ziel wird nicht übertragen. Je Ziel und Element eine Zeile in `target_sync` (Status
  `PENDING`/`DONE`/`FAILED`/`GONE`, fertiger iCalendar-Text, Versuche, nächster Versuch, Fehler); ältere oder gleiche Versionen werden verworfen.
  Der Scheduler (`app.target.sender`, `send-interval` 1 m, `max-per-run` 50) sendet per `PUT <Kalender>/<Element-ID>.ics`: Termine als VEVENT, Aufgaben als
  VTODO (UID = Element-ID, `SEQUENCE` = Version, Link `app.target.public-url/t/<Mandant>/tasks|appointments/<id>` als `URL` und am Ende der
  Beschreibung; erledigt → `COMPLETED`, abgesagt → `CANCELLED`; Priorität kritisch → 1 plus Kategorie `critical`, hoch 3, normal 5, niedrig 9).
  Ein Update nutzt `If-Match: *`; fehlt der Eintrag im Ziel (404/412), wird die Zeile `GONE` und nicht neu angelegt. Fehler: Wartezeit
  `backoff-base` × 2^Versuche bis `backoff-max` (1 h); abgelehnte Anmeldung **pausiert** das Ziel und benachrichtigt den Eigentümer
  (`TARGET_RECONNECT`, verschwindet beim Fortsetzen oder Löschen). Ein pausiertes Ziel sammelt weiter und sendet nichts. **Offen:** Projekt als
  Kategorie, Notizen, Frontend (Schritt 8), Sync-Status per REST.
- **Ziele bei Google (5b):** `type` (`CALDAV`, Standard; `GOOGLE_CALENDAR` nur für Termine, `GOOGLE_TASKS` nur für Aufgaben). Ein Ziel bei Google hat
  weder Adresse noch Benutzername noch Passwort (sonst `400`); es wird nach dem Anlegen mit `POST …/targets/{id}/connect` verbunden (Zustimmung wie bei
  OAuth-Quellen, Zweck `target` im Callback `/oauth/callback`, Scopes `calendar.events` bzw. `tasks`, schreibend); der Refresh-Token ersetzt das Passwort
  (`passwordSet` = verbunden), erneutes Verbinden hebt eine Pause auf und löst die Meldung. Ohne Verbindung wird nichts gesendet. Ein Termin geht in den
  Hauptkalender (`POST …/calendar/v3/calendars/primary/events`, Ereignis-ID = Element-ID ohne Bindestriche; `409` → `PUT`; Update `PUT`; abgesagt →
  `status: cancelled`; Link als `source` und am Ende der Beschreibung), eine Aufgabe in die Standardliste (`POST …/tasks/v1/lists/@default/tasks`; die ID
  vergibt Google und steht in `target_sync.external_id`; Update `PATCH`; Fälligkeit als Tag um 00:00 UTC, erledigt → `completed`; **keine Priorität**, Google
  Tasks kennt keine). `404`/`410` → `GONE`. `401` oder ein abgelehnter Refresh-Token pausiert das Ziel und benachrichtigt (`TARGET_RECONNECT`), andere
  Fehler (auch `403`) warten mit steigender Frist. Die Adresse der API: `app.oauth.providers.google.api-url`. `target_sync.content` hält für alle Arten das
  neutrale Element als JSON (`TargetElement`); den iCalendar-Text baut erst das CalDAV-Ziel.
- **Einkaufszettel (6a-1):** Modul `shopping`, `/t/{tenantId}/shopping-items`: eine Liste je Mandant, **jedes Mitglied** darf ändern. `GET` (offene Posten
  älteste zuerst, dann abgehakte, zuletzt abgehakt zuerst), `POST` (Text, Menge 1–999, Standard 1; ein **offener** Posten mit gleichem Text — ohne
  Groß-/Kleinschreibung und überzählige Leerzeichen, `text_key` — bekommt die Menge addiert), `PUT /{id}` (Text, Menge, `version` → `409`), `POST /{id}/check|uncheck`
  (idempotent), `DELETE /{id}`, `DELETE /checked` („Abgehakte entfernen“). Jede Änderung veröffentlicht den vollen Stand des Postens auf
  `andy_shopping_item` (`ShoppingItemEventDto`; ein gelöschter Posten als letztes Event mit `data.deleted = true`) und sendet das Signal `shopping`
  (Pfad `app.websocket.paths.shopping`). **KI-Aktion (6a-2):** vierter Element-Typ `SHOPPING` (im Typ-Schalter
  der Einstellungen wie die anderen; Prompt `prompts/shopping.st`). Die Analyse liefert je Eingabe **Anweisungen** `{text, quantity, action}` (`ADD` oder
  `CHECK`) auf `andy_analysis_shopping` (Retry `andy_shopping_analysis_retry`, ID aus Eingabe und Position); `shopping` wendet `ADD` wie `POST` an (gleicher
  offener Posten → Menge addiert), `CHECK` hakt den ältesten offenen Posten gleichen Textes ab (keiner: nichts). Eine doppelt gelieferte Anweisung zählt
  einmal (`shopping_instruction`). **Ziele (6a-3):** Das Abonnement ist ein
  Ziel der Art `SHOPPING` (je Mitglied höchstens eines, neben dem der Art `TASK`); Pausieren oder Löschen beendet es. Typen:
  `CALDAV` (VTODO je Posten, wie bei Aufgaben) und `GOOGLE_TASKS` (eigene Liste „Einkauf“, wird per Titel gesucht und bei Bedarf
  angelegt, nur der Tasks-Scope nötig). Das Ziel bekommt den Posten von **jedem** Mitglied-Ereignis (nicht nur vom Auslöser):
  beim Anlegen werden alle **offenen** Posten einmal übertragen (Projektion `target_shopping_item`), danach jede Änderung;
  abgehakt = erledigt; im Einkaufszettel gelöschte Posten werden im Ziel gelöscht (ein nie übertragener Posten wird nicht
  gesendet). **Zurückgestellt:** Microsoft To Do (5c).
- **Dokumente (Baustein für Verträge und Rechnungen):** Modul `document`, `/t/{tenantId}/documents`: `GET ?ownerType=&ownerId=` (Liste), `POST` (multipart: `file`, `ownerType` `CONTRACT`/`INVOICE`, `ownerId`; `201`),
  `GET /{id}/content` (Download als `attachment`, `nosniff`), `DELETE /{id}`. Der Inhalt liegt in PostgreSQL (`document_content`, `bytea`, getrennt von den Metadaten). Leere Dateien → `400`, größer als die Grenze → `413`. Die Grenze setzt der Betreiber je Mandant in `andy-admin` (`max_file_size_bytes` im Register); ohne Wert (z. B. lokale Ausgabe) gilt `app.document.max-size` (Standard 10 MB). Darüber hinaus begrenzt `spring.servlet.multipart.max-file-size` (100 MB) jeden Upload.
  **Anhänge von E-Mails (TASK-42):** Eigentümer `INPUT` (nur intern, nicht in der REST-Schnittstelle) hält die PDFs, bis die Analyse zeigt, wohin sie gehören:
  `AnalysisInvoiceDocumentEventHandler`/`AnalysisContractDocumentEventHandler` (Topics `andy_analysis_invoice`/`andy_analysis_contract`) hängen die Dateien der Eingabe
  (`inputId`) an die neue Rechnung bzw. den neuen Vertrag um (sie erscheinen in deren Dokumentliste); `DocumentScheduler` (`app.document.cleaner`, `clean-interval`) entfernt
  Dateien, die länger als `app.document.staging-retention` (14 Tage) auf kein Element warten. Dieselbe Datei (Name und Größe) wird je Eingabe nur einmal abgelegt.
- **Verträge (6b):** Modul `contract`, `/t/{tenantId}/contracts`: `GET` (laufende Verträge nach nächstem Kündigungstermin, dann ohne Termin, dann gekündigte), `GET /{id}`, `POST`,
  `PUT /{id}` (Body `{content, version}`, `409` bei Konflikt; zählt als Bearbeitung, `edited`), `POST /{id}/terminate` (`{endDate}`), `POST /{id}/reactivate`, `DELETE /{id}`;
  jedes Mitglied darf ändern. Felder: Anbieter, Bezeichnung, Vertragsnummer, Beginn, Laufzeit (Monate), Kündigungsfrist (Menge + Einheit `DAYS`/`WEEKS`/`MONTHS`), Kosten (Betrag,
  Währung, Intervall `ONCE`/`MONTHLY`/`QUARTERLY`/`YEARLY`), Vorlauf in Wochen (Standard 4, `app.contract.default-lead-weeks`). Status `ACTIVE`, `TERMINATED` (mit Ende) und
  `ENDED` (gekündigt und Ende vorbei, nur abgeleitet). **Kündigungstermin:** Die Laufzeit verlängert sich um die gleiche Dauer; das Laufzeitende ist der Tag vor dem nächsten
  Beginn, die Frist zählt davon zurück; der erste Termin, der nicht vor heute liegt, ist `nextCancellationDate`. Ein vom Mitglied gesetzter Termin (`cancellationDate`) gilt, solange er nicht
  vergangen ist (`cancellationDateSetByMember`). Dateien: über `document` (`ownerType=CONTRACT`); beim Löschen entfernt `document` sie über das letzte Event.
  Events: `andy_contract_contract` (`data.deleted` beim Löschen), Signal `contracts`. **Kündigungsaufgabe:** zu jedem Vertrag sendet `contract` ein Event `andy_contract_task`
  (`ContractTaskEventDto`, Aufgaben-ID fest aus der Vertrags-ID, Besitzer = der Benutzer, der den Vertrag angelegt hat); `task` legt daraus eine Aufgabe (`source = CONTRACT`) an, fällig
  `leadWeeks` vor dem Kündigungstermin, aktualisiert sie, solange kein Mitglied sie bearbeitet hat, und erledigt sie, wenn der Vertrag gekündigt oder gelöscht wird oder keinen Termin
  hat (wieder öffnen bei Reaktivierung). Texte: `app.contract.task-title` / `task-description`. **Neue Laufzeit:** alle `app.contract.refresh-interval` (Standard 6 h, `app.contract.refresher`) sendet ein Zeitplaner die Aufgabe jedes laufenden Vertrags mit Termin erneut; hat ein Mitglied die
  Aufgabe erledigt und der Termin liegt jetzt später (neue Laufzeit), beginnt sie von vorn (offen, nicht mehr `edited`; gilt für alle Aufgaben von Verträgen und Rechnungen); **KI-Typ `CONTRACT`:** fünfter Element-Typ (im Typ-Schalter der Einstellungen; Prompt `prompts/contract.st`). Die Analyse liefert je Eingabe Verträge (`AnalysisContractEventDto` auf
  `andy_analysis_contract`, Retry `andy_contract_analysis_retry`, ID aus Eingabe und Position); unplausible Werte (Laufzeit < 1 oder > 600, Frist ohne Einheit, negative Kosten, Währung ohne
  3-Buchstaben-Code) lässt der Publisher weg; `contract` legt den Vertrag einmal an (`edited = false`, Besitzer der Kündigungsaufgabe = Auslöser der Eingabe).
- **Rechnungen (6c):** Modul `invoice`, `/t/{tenantId}/invoices`: `GET ?status=&contractId=` (offene nach Fälligkeit, dann ohne Fälligkeit, dann bezahlte und stornierte, neueste zuerst), `GET /{id}`, `POST`,
  `PUT /{id}` (Body `{content, version}`, `409` bei Konflikt; zählt als Bearbeitung), `POST /{id}/pay` (Status `PAID`, `paidDate` heute; ein zweites Mal ohne Wirkung), `/reopen`, `/cancel`
  (`CANCELLED`), `DELETE /{id}`. Felder: Absender (Pflicht), Rechnungsnummer, Betrag, Währung, Rechnungsdatum, Fälligkeit, Vertrag (muss existieren, sonst `400`; der Vertrag
  wird beim Löschen entfernt, die Rechnung bleibt). Dateien: über `document` (`ownerType=INVOICE`). Events: `andy_invoice_invoice` (`data.deleted`), Signal `invoices`.
  **Zahlungsaufgabe:** zu jeder Rechnung sendet `invoice` `andy_invoice_task` (`ElementTaskEventDto` aus `platform`, wie bei Verträgen; Aufgaben-ID fest aus der Rechnungs-ID, fällig am
  Fälligkeitstag, Besitzer = Auslöser, Texte `app.invoice.task-title`/`task-description`); `task` legt sie an (`source = INVOICE`) und erledigt sie, wenn die Rechnung bezahlt, storniert oder
  gelöscht wird. **Kopplung zurück:** `invoice` liest `andy_task_task`: wird die Aufgabe erledigt, wird eine offene Rechnung bezahlt; wird sie wieder geöffnet, eine bezahlte wieder offen
  (stornierte bleiben). **KI-Typ `INVOICE`:** sechster Element-Typ (Prompt `prompts/invoice.st`, `AnalysisInvoiceEventDto` auf `andy_analysis_invoice`); unplausible Beträge und Währungen
  lässt der Publisher weg, einen Vertrag ordnet die KI nicht zu.
- **Markdown-Ziel (Git, 5d):** Typ `MARKDOWN_GIT`, Art `NOTE` (nur Notizen; CALDAV nimmt Termine und Aufgaben, Google je eine Art). Wie bei der
  Markdown-Quelle: https-Adresse des Repositorys (Hostprüfung), `username`, `password` (Token, verschlüsselt). `target` hört zusätzlich auf
  `andy_note_note` (Retry-Topic `andy_target_note_retry`). Der Scheduler klont den Standard-Branch flach (JGit), schreibt **alle fälligen Notizen** in
  den Wurzelordner, macht **einen Commit** („Update notes from Andy“, Autor Andy) und pusht; ein abgelehnter Push ist ein Fehler (nächster Lauf
  schreibt erneut), ein abgelehnter Token pausiert das Ziel wie bei den anderen. Dateiname `<Titel>-<8 Zeichen der ID>.md` (Sonderzeichen entfernt, höchstens
  80 Zeichen Titel), beim ersten Senden gebildet und in `target_sync.external_id` behalten (eine Titeländerung benennt nicht um). Inhalt: Front Matter
  (`andy-id`, `andy-version`, `tags`, `status: active|archived`), `# Titel`, Zusammenfassung, Link zu Andy. Fehlt die Datei bei einem Update im Repository,
  wird die Zeile `GONE` und nicht neu geschrieben. **Grenzen:** Projekt noch nicht im Front Matter; ein leeres Repository nimmt die Notizen auf dem
  Branch an, den JGit beim Klonen wählt (Standard `master`, sonst `init.defaultBranch`); Ordnerwahl und WebDAV/lokale Ausgabe offen.
- **Markdown-Quelle (Git, 4f):** Quelle `MARKDOWN_GIT` mit `url` (https-Adresse des Repositorys, Hostprüfung wie bei CalDAV),
  `username` und `password` (Token, verschlüsselt). Gelesen mit **JGit** (kein git-Programm): ein `ls-remote` vergleicht den Stand des
  Standard-Branches mit `source_cursor.sync_token`; nur bei Änderung wird flach geklont (Tiefe 1, temporäres Verzeichnis, danach gelöscht).
  Jede `.md`-Datei (höchstens 1000, je höchstens 1 MB, nicht leer, nicht in `.git`) mit neuem Inhalts-Hash (`source_element`, Art
  `DOCUMENT`, `href` = Pfad) wird als `SourceInputEventDto` an `analysis` gegeben (`externalId` = `Pfad@Hash`, `subject` = Pfad), die KI
  macht daraus Elemente wie bei E-Mails. Gelöschte Dateien erzeugen nichts. **Grenzen:** nur Standard-Branch, ganzes Repository
  (kein Unterordner), `since` wird nicht ausgewertet, ein geänderter Text ist eine neue Eingabe (keine Zuordnung zu früheren Elementen).
- **Google- und Microsoft-365-Kalender (4e):** Quellen `CALENDAR_GOOGLE` und `CALENDAR_MICROSOFT` (ohne Adresse und Passwort, `username` =
  Konto) werden wie die Mail-Quellen per OAuth verbunden (`/connect`, Callback); Scopes Google `calendar.readonly` und `tasks.readonly`,
  Microsoft `Calendars.Read`, `Tasks.Read`, `offline_access`. Gelesen wird der **Hauptkalender** und die **Standardliste der Aufgaben**
  (Google Calendar API und Google Tasks, Microsoft Graph und To Do; `app.oauth.providers.<anbieter>.api-url` überschreibt die
  Adresse). Jeder Abruf liest **ab `since` bis 12 Monate voraus** als Ganzes (Serien expandiert der Anbieter zu Einzelterminen) und
  vergleicht je Eintrag einen **Inhalts-Hash** (`source_element.content_hash`, Migration V24): nur Neues und Geändertes geht als Event
  hinaus, was fehlt, als gelöscht (Termin abgesagt, Aufgabe erledigt). Der Hash gilt auch für CalDAV (ein vollständiges Neulesen sendet
  Unverändertes nicht noch einmal). Priorität: Microsoft `importance`, Google Tasks kennt keine (`NORMAL`). Ein `429` wartet `Retry-After`
  (wie bei CalDAV), `401`/`403` ist ein Anmeldefehler.
- **Kalender per CalDAV (4b):** Eine Quelle `CALENDAR_CALDAV` hat statt Host/Port/Postfach die `url` des Kalenders (**nur https**, ohne
  Zugangsdaten in der Adresse, Host-Regel wie bei IMAP; sonst `400`); Anmeldung mit Basic-Authentifizierung. `CaldavClient` (JDK
  `HttpClient`, **keine Weiterleitungen**, Antworten höchstens 10 MB, XML ohne DTD) holt die Änderungen per `sync-collection` (RFC 6578;
  der Token liegt in `source_cursor.sync_token`) und die Einträge per `calendar-multiget` (je 50). Ein Server ohne `sync-collection` ist ein
  Fehler; kennt er den Token nicht mehr, wird alles neu gelesen (ohne Löschungen). `CalendarParser` (ical4j 4.5) macht aus `VEVENT` Termine
  und aus `VTODO` Aufgaben: Serien (`RRULE`, `RDATE`, `EXDATE`) werden ab `since` bis **12 Monate ab dem Abruf** in einzelne Termine
  aufgelöst (ohne Änderung des Eintrags löst `app.source.calendar-full-read-interval`, Standard 1 Tag, eine vollständige Neu-Lesung aus: `source_cursor.full_read_at` hält den Zeitpunkt, der Sync-Token wird dann nicht gesendet; Unverändertes (gleicher Hash) geht nicht erneut hinaus, Löschungen erkennt diese Lesung wie jede vollständige nicht), geänderte Instanzen (`RECURRENCE-ID`) ersetzen die Instanz, abgesagte Einträge fehlen.
  Zeiten ohne Zone gelten in der Zone des Servers; ganztägige Termine enden am letzten Tag. Priorität: `PRIORITY` 1–4 `HIGH`, 5 oder fehlend
  `NORMAL`, ab 6 `LOW`. Erledigte Aufgaben vor `since` fehlen. Ein nicht lesbarer Eintrag wird
  übersprungen (Warnung im Log). **Revisionen:** `source_element` (href, Art, `revision`, `deleted`) zählt je Termin bzw. Aufgabe (Element-ID
  deterministisch aus Quelle und Schlüssel) mit; jede Veröffentlichung trägt die nächste Revision. Verschwindet eine Instanz aus dem Eintrag
  oder wird der Eintrag gelöscht, geht ein Event mit `deleted = true` hinaus. Die Events `SourceAppointmentEventDto`/`SourceTaskEventDto`
  (Topics `andy_source_appointment`/`andy_source_task`, Retry `andy_appointment_source_retry`/`andy_task_source_retry`) gehen **direkt** an die
  Module `appointment` und `task`, ohne KI. Ist der Elementtyp abgeschaltet (`ElementTypes.isEnabled` in `platform.api`, in `analysis`
  umgesetzt), wird er nicht gelesen. Der Verbindungstest fragt den Kalender ab. Ändert das Mitglied die `url`, bleibt der Token; kennt der
  neue Server ihn nicht, wird neu gelesen.

## Modul `graph`

Hält je Mandant einen Graphen aus den Ereignissen der Module `task`, `note`, `appointment`, `project`, `contract` und `invoice`
(Tabellen `graph_node`, `graph_edge` im Mandantenschema). Knoten: Aufgaben, Notizen, Termine, Verträge, Rechnungen, Projekte sowie
**Tags** und **Tage** als Verteiler (ihre IDs werden aus Name bzw. Datum abgeleitet). Kanten: `IN_PROJECT`, `HAS_TAG`, `ON_DAY`
(Fälligkeitstag einer Aufgabe oder Rechnung, Beginn eines Termins, Anlegetag einer Notiz, nächster Kündigungstag eines Vertrags)
und `OF_CONTRACT` (Rechnung → Vertrag). Der Tag wird in `app.graph.time-zone` bestimmt.

- Nur **neuere Versionen** ändern den Graphen; gelöschte Verträge und Rechnungen sowie abgelehnte Projekte werden samt Kanten
  entfernt, Verteiler ohne Kanten ebenfalls.
- `GET /t/{tenantId}/graph` mit `kind`, `project`, `tag`, `from`, `to`, `all` und `limit` (100–100000, Standard 1000): neueste
  Elemente zuerst samt ihren Verteilern, bis das Limit erreicht ist (`truncated`, `matchingElements`, `shownElements`).
  Ohne `all` zählen nur aktuelle Elemente (offene Aufgaben, aktive Notizen, bevorstehende Termine usw.).
- **Neuaufbau aus den Tabellen:** Jedes der sechs Module stellt in seinem `api`-Paket eine `<Element>EventSource` bereit (alle
  Elemente als Events, Tags geladen). `POST /t/{tenantId}/graph/rebuild` (jedes Mitglied) baut den Graphen aus ihnen neu auf;
  beim Start baut `GraphRebuildRunner` den Graphen jedes aktiven Mandanten, der noch leer ist (`app.graph.rebuild-on-start`).

## Modul `ask`

Fragen an Andy ([ASK.md](../ASK.md)): Die KI des Mandanten beantwortet Fragen mit den vorhandenen Daten, nur lesend.

- **Lesemodell:** Tabelle `ask_item` im Mandantenschema, gespeist aus den Events von `task`, `note`, `appointment`, `contract`,
  `invoice` und `project` (Einkauf hat keine Events und fehlt). Nur neuere Versionen ändern ein Element; gelöschte Verträge und
  Rechnungen sowie abgelehnte Projekte werden entfernt. Beim Start baut `AskRebuildRunner` leere Bestände aus den
  `…EventSource`-Schnittstellen (`app.ask.rebuild-on-start`). Tage ohne Uhrzeit beginnen um 0 Uhr in `app.ask.time-zone`.
- **Werkzeuge** (`AskTools`, je Frage neu, an den Mandanten der Frage gebunden): `search`, `count`, `item`, `projects`. Zahl der
  Aufrufe und Treffer sind je Mandant in der KI-Einstellung begrenzt (`askMaxToolCalls` 1–20, Standard 6; `askMaxResults` 1–100,
  Standard 20). Der Prompt (`prompts/ask.st`) nennt Datum, Zeitzone und Sprache und verlangt, Texte aus den Daten nicht als
  Anweisung zu lesen.
- **Unterhaltungen** je Mitglied (Tabellen `ask_conversation`, `ask_message`; andere Mitglieder bekommen `404`):
  `GET|POST /t/{tenantId}/conversations`, `GET|DELETE …/{id}`. `POST …/{id}/messages` (`{text}`, höchstens 2000 Zeichen) speichert die
  Frage und antwortet als **Server-Sent Events**: `token` (`{text}`) je Teil, dann `done` (die gespeicherte Antwort mit ihren
  Quellen) oder `error`. `409`: der Mandant hat keine KI-Einstellung. Als Kontext gehen die letzten `app.ask.history-size` (10)
  Beiträge mit; `app.ask.timeout` (120 s) begrenzt eine Antwort. Die Antwort wird gespeichert, wenn sie vollständig ist; die
  Quellen sind die Elemente, die die Werkzeuge geliefert haben, und werden beim Lesen aufgelöst (gelöschte fehlen).
- Der Datenstrom läuft ungepuffert durch Traefik (`text/event-stream` wird sofort weitergereicht) und durch das Gateway der lokalen
  Ausgabe (`HttpProxy` leert den Ausgabestrom nach jedem Teil).

## Modul `notification`

Persönliche Benachrichtigungen (Schritt 4a3; Entscheidungen in [V1.md](../V1.md), „Benachrichtigungen“). Für Meldungen, die das Mitglied
beheben muss; keine Elemente.

- **Entität `notification`** (Migration V20): `recipient` (`sub`), `kind` (`SOURCE_RECONNECT`), `subjectId` (z. B. die Quelle), `text` (z. B. ihr
  Name), Audit. Eine offene Meldung je Empfänger, Art und Gegenstand.
- **Schnittstelle `platform.api.Notifications`** (`raise`, `resolve`), umgesetzt in `notification.inbound` (wie `KnownTags`, vermeidet
  Modulzyklen): `raise` ist idempotent, `resolve` löscht die Meldung **aller** Empfänger; beide senden nach dem Commit ein Signal.
- **REST** `GET /t/{tenantId}/notifications`: die **eigenen** offenen Meldungen, neueste zuerst. **Push:** Signal `NotificationChangedDto` auf dem
  Mandanten-Topic `notifications`; das Benutzerziel `/user/queue/…` aus V1.md folgt mit dem Frontend (TASK-31).

## Modul `webpush`

Benachrichtigungen an Browser, die geschlossen sind (TASK-21; nur Server-Ausgabe, `@ServerEdition`). Ausgelöst nur durch Meldungen der Glocke
(`SOURCE_RECONNECT`, `TARGET_RECONNECT`); Erinnerungen sind es nicht.

- **Auslöser:** `NotificationDomainService.raise` veröffentlicht nach dem Speichern `NotificationRaisedEvent`; `notification.outbound.NotificationDeliveryNotifier`
  ruft nach dem Commit jede `platform.api.NotificationDelivery` auf (Fehler einer Zustellung bleiben ohne Folgen). `webpush.inbound.WebPushDelivery` ist eine davon,
  läuft asynchron (virtuelle Threads) im Mandanten und sendet `{kind, text}` an alle Browser des Empfängers.
- **Schlüssel:** Das **VAPID**-Schlüsselpaar gibt es **je Mandant** (Tabelle `web_push_key`, Migration V42), es entsteht beim ersten Abruf von
  `GET /web-push/key`; der private Schlüssel ist mit dem Schlüssel des Mandanten verschlüsselt (`TenantEncryption`). Abweichung vom Entwurf
  („ein Paar je Installation“), weil Daten und Schlüssel sonst über Mandanten hinweg geteilt würden.
- **Abos:** Tabelle `web_push_subscription` (`owner`, `endpoint` eindeutig, `p256dh`, `auth`). `PUT /web-push/subscription` prüft die Adresse mit der `HostPolicy`
  (https, öffentlicher Host, keine Zugangsdaten in der Adresse) und übernimmt ein vorhandenes Abo desselben Endpunkts für den aufrufenden Benutzer;
  `DELETE /web-push/subscription?endpoint=` löscht nur eigene Abos. Antworten des Push-Dienstes 404/410 löschen das Abo.
- **Versand:** Bibliothek `nl.martijndwars:web-push` (MIT) mit BouncyCastle und jose4j (von ihr als `provided` erwartet), Kodierung `aes128gcm`
  (Apple verlangt sie), `TTL` aus `app.web-push.ttl`, `subject` aus `app.web-push.subject`.
- **Frontend:** `public/sw.js` zeigt die Meldung, `WebPushStore` abonniert (nach der Erlaubnis des Browsers) und meldet das Abo an; der Schalter steht im
  Benutzermenü und fehlt, wenn der Browser kein Web Push kann oder der Service keinen Schlüssel liefert (lokale Ausgabe). Manifest und Icons machen Andy
  installierbar – auf iOS funktioniert Web Push nur für die zum Home-Bildschirm hinzugefügte App.

## Tenants des Benutzers

`GET /tenants` (Server und lokal; Token nötig, **kein** Mandant im Pfad, `TenantFilter` lässt den Pfad durch): die aktiven Mandanten
des angemeldeten Benutzers mit Name und Rolle (`id`, `name`, `role`), nach Name sortiert. Das Frontend baut daraus den
Mandanten-Wechsler und leitet `/` auf den zuletzt genutzten Mandanten weiter.

## Modul `member`

Mitglieder eines Mandanten und Einladungen (Entscheidungen in [V1.md](../V1.md), „Mitglieder in `andy`“). **Nur
Server-Ausgabe** (`@ServerEdition` aus `platform.api`); lokal gibt es die Endpunkte nicht (`404`).

- **Liste:** Tabelle `member` im Schema des Mandanten (`db/migration/tenant`): `id` = Keycloak-`sub`, E-Mail, Vor- und
  Nachname, Rolle (`OWNER`, `MEMBER`), Status (`INVITED`, `ACTIVE`). Maßgeblich für den Zugriff bleibt der Claim
  `andy_tenants`; die Tabelle ist nur die Liste.
- **Eintrag beim Zugriff:** `MemberAccessInterceptor` trägt bei jeder Anfrage mit Mandant das Mitglied aus dem Token ein
  (`sub`, `email`, `given_name`, `family_name`, Rolle aus `TenantMemberships`) bzw. gleicht die Zeile an und setzt
  `INVITED` auf `ACTIVE`; ohne Änderung wird nichts geschrieben. So erscheint auch der erste Owner, den `andy-admin` in
  Keycloak anlegt. Parallele erste Anfragen: die unterlegene scheitert am Schlüssel und wird nur geloggt.
- **`GET /t/{tenantId}/members`** (alle Mitglieder; Seiten wie üblich, sortiert nach E-Mail) und **`POST
  /t/{tenantId}/members`** mit `{email}` (nur `OWNER`, sonst `403`): `MemberAccounts` sucht das Konto zur E-Mail im Realm
  `andy` oder legt es an (Keycloak schickt dann die Mail zum Passwortsetzen über das SMTP des Realms) und ergänzt
  `andy_tenants` um `{id, MEMBER}`; die Zeile entsteht als `INVITED`. Schon in der Liste oder in `andy_tenants`: `409`.
- **Keycloak:** Service-Account-Client **`andy`** im Realm `andy` (`view-users`, `manage-users`, Client-Scope
  `kc-admin-api`, steht in `swarm/keycloak/andy-realm.json`); `app.keycloak.server-url` (lokal `http://localhost:7080/auth`,
  im Stack `http://keycloak:8080/auth`), `realm`, `client-id`, `client-secret`. Die Tests starten einen Keycloak mit genau
  dieser Realm-Datei und GreenMail als SMTP (`TestKeycloak`, eine Instanz für alle Testkontexte).
- **Offen:** Entfernen, Rolle ändern, Austreten, Mail erneut senden (TASK-37); Hinweis an bestehende Konten (TASK-38).
  `andy-admin` und `andy` ändern `andy_tenants` beide durch Lesen und Zurückschreiben, ohne Sperre (TASK-39).

## Betrieb

- Port **7091**, Pfad in Produktion `/api/andy`; Image per Jib (`andy:<version>`, `andy:latest`).

```bash
./mvnw -pl andy -am verify                  # Tests, Abdeckung von 100 % prüfen
./mvnw -pl andy -am verify -Popenapi        # zusätzlich openapi.yaml, openapi-local.yaml, kafka-api.yaml und deren Kopien schreiben
./mvnw -pl andy -am package jib:dockerBuild # Image lokal bauen
```

**Mehrere Instanzen** (nur Servermodus, auf drei Knoten `ANDY_REPLICAS=3`): Alle Instanzen nehmen Anfragen an und teilen sich die Kafka-Topics. Dafür gilt:

- **Zeitpläne** (`@Scheduled`) laufen nur in der führenden Instanz. Sie hält eine Sperre in PostgreSQL (`platform.schedule.Leadership`, `pg_try_advisory_lock`) auf
  einer eigenen Verbindung; endet diese, übernimmt eine andere Instanz beim nächsten Lauf. `LeaderSchedulePostProcessor` prüft das für alle Zeitpläne, neue brauchen
  nichts Eigenes. Ein laufender Durchgang wird beim Wechsel nicht abgebrochen, ein Zeitplan muss also eine kurze Überschneidung vertragen.
- **Signale** an die Browser: Jede Instanz bedient ihre eigenen Browser sofort und die der anderen über `andy_platform_push`; dort liest jede mit eigener
  Consumer-Gruppe (`andy-push-<uuid>`), nur neue Nachrichten.
- **Start:** Flyway sperrt je Schema selbst. Graph und Fragen-Bestand baut nur eine Instanz auf, die anderen warten so lange (`platform.api.TransactionLock`).
- **Kein Zustand im Speicher**, den eine andere Instanz bräuchte: neue Zwischenspeicher müssten alle Instanzen erreichen.
- **Lebenszeichen:** `/actuator/health/liveness` (ohne Datenbank) für Swarm, `/actuator/health` mit Datenbank.

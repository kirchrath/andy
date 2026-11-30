# andy-task

Element-Service für **Aufgaben** (Port 7082, Produktion unter `/api/andy-task`).
Konventionen, Tech-Stack und Betrieb stehen in [AGENTS.md](../AGENTS.md).

## Zweck

`andy-task` verarbeitet die Aufgaben, die `andy-core` aus Eingaben erzeugt, und verwaltet sie als eigene Aufgaben:

> **Aufgaben-Events von `andy-core` kommen rein, werden gespeichert und jede Änderung wird weitergemeldet.**

## Verarbeitung der Core-Events

```
andy_core_task ──► CoreTaskProjection ──► Task ──► andy_task_task (Kafka)
                   (nur neuere Versionen)      └──► /topic/tasks (STOMP-Signal)
```

1. Ein `TaskEventDto` von `andy-core` (Topic `andy_core_task`, Key = Core-ID) wird gelesen.
2. Die **Projection** `CoreTaskProjection(id, coreTaskId, version)` merkt sich je Core-Aufgabe die zuletzt
   verarbeitete Version (`audit.version` des Core-Events). Events mit gleicher oder älterer Version werden verworfen.
3. Beim ersten Event entsteht eine offene **Aufgabe** `Task(source = CORE, sourceId = coreTaskId, …)`.
   Neuere Versionen übernehmen Titel, Beschreibung, Fälligkeit und Priorität – **nur solange die Aufgabe nicht vom
   Benutzer bearbeitet** wurde (`edited = false`). Bei bearbeiteten Aufgaben wird die Version nur in der Projection
   vermerkt.
4. Nach jedem Anlegen und jeder Änderung wird **nach dem Commit** der vollständige Stand als `TaskEventDto`
   (`id`, `audit`, `data`; Key = Task-ID) auf `andy_task_task` veröffentlicht und ein Signal `TaskChangedDto` an
   `/topic/tasks` gesendet.

Fehler bei der Verarbeitung werden über das Retry-Topic `andy_task_task_retry` wiederholt (Standard: 10-mal im
Abstand von 10 s, `app.kafka.retry.*`), danach landet das Event im DLT `andy_task_dlt`. Nicht lesbare Events gehen
ohne Wiederholung direkt ins DLT.

Die Java-Typen der Core-Events werden beim Build aus `src/main/resources/kafka-api/andy-core.yaml` generiert
(Package `de.kirchrath.andy.task.dto.core`). Die Datei ist eine Kopie von `andy-core/kafka-api.yaml` und wird vom
`GenerateOpenApiTest` in `andy-core` geschrieben.

## Aufgabe

| Feld | Typ | Herkunft |
|---|---|---|
| `title` | Text (Pflicht, max. 500) | Core-Event / Benutzer |
| `description` | Text (max. 10.000) | Core-Event / Benutzer |
| `dueDate` | Zeitpunkt | Core-Event / Benutzer |
| `priority` | `LOW`, `NORMAL`, `HIGH` | Core-Event / Benutzer |
| `status` | `OPEN`, `DONE` | neu immer `OPEN` |
| `completedDate` | Zeitpunkt | beim Erledigen |
| `source`, `sourceId` | `CORE` + ID der Core-Aufgabe | Core-Event |
| `area` | `PERSONAL`, `WORK` (Lebensbereich) | Core-Event, danach **unveränderlich** (kein Update-Endpunkt ändert ihn, neuere Core-Versionen auch nicht) |
| `projectId` | Projekt aus `andy-project` (optional, nur aus dem Bereich des Elements) | Core-Event, Eingabe oder Benutzer (zählt als Bearbeitung); neuere Core-Versionen überschreiben es nur bei unbearbeiteten Elementen |
| `origin` | `source` (`MANUAL`, `MAIL`), bei E-Mails `from` und `subject` | Core-Event (`origin`), danach **unveränderlich**; fehlt bei Elementen aus der Zeit davor |
| `tags` | Liste kurzer, kleingeschriebener Texte (höchstens 30 Zeichen) | Core-Event (höchstens 5 von der KI, normalisiert), danach vom Benutzer änderbar (`PUT`, zählt als Bearbeitung); neuere Core-Versionen ersetzen sie nur bei unbearbeiteten Elementen |
| `edited` | ja/nein | `true` nach jeder Änderung durch den Benutzer |

## REST-API

Spezifikation: [openapi.yaml](openapi.yaml). Veröffentlichte Events: [kafka-api.yaml](kafka-api.yaml).

| Methode und Pfad | Zweck |
|---|---|
| `GET /tasks?status=&area=&page=&size=&tag=` | Liste, optional nach Status und Lebensbereich gefiltert; sortiert nach Fälligkeit (ohne Fälligkeit zuletzt), dann Eingang |
| `GET /tasks/tags?area=` | Alle Tags der tasks der Bereiche (sortiert), als Vorschläge für die Tags |
| `GET /tasks/due?from=&to=&area=&project=` | Aufgaben (offen und erledigt) mit Fälligkeit in [`from`, `to`), die früheste zuerst, in einer Seite; für die Ansicht „Termine“ im Frontend |
| `GET /tasks/{id}` | Details (`404`, wenn unbekannt) |
| `PUT /tasks/{id}` | Titel, Beschreibung, Fälligkeit, Priorität ändern; mit `version` (`409` bei Konflikt) |
| `POST /tasks/{id}/complete` | Erledigen (bereits erledigt: unverändert) |
| `POST /tasks/{id}/reopen` | Wieder öffnen (bereits offen: unverändert) |

Optionale Felder (`description`, `dueDate`, `completedDate`, `sourceId`) fehlen in den Antworten, wenn sie leer
sind (`spring.jackson.default-property-inclusion: non_null`).

**Frontend:** Seiten „Aufgaben“ (`/tasks`) und Details/Bearbeiten (`/tasks/:id`), siehe
[frontend/docs](../frontend/docs/README.md#aufgaben-schritt-7a-3).

## Konfiguration

| Property | Bedeutung |
|---|---|
| `app.kafka.topics.core-task` | Eingang `andy_core_task` |
| `app.kafka.topics.core-task-retry` | Retry-Topic `andy_task_task_retry` |
| `app.kafka.topics.dlt` | Dead-Letter-Topic `andy_task_dlt` |
| `app.kafka.topics.task` | Ausgang `andy_task_task` |
| `app.kafka.retry.retries` / `delay` | Wiederholungen (Standard 10) und Abstand (Standard 10 s) |
| `app.websocket.topics.tasks` | STOMP-Topic für Änderungssignale (`/topic/tasks`) |

Datenbank-Schema `andy_task`; Kafka-Benutzer und Consumer-Gruppe `andy-task`.

**Projekte:** Die Listen filtern zusätzlich per `?project=<id>`. Der Service hält eine Kopie der Projekte von
`andy-project` (`project_projection`: ID, Bereich, Status; Topic `andy_project_project`). Eine Änderung per `PUT` mit `projectId` (ohne `projectId` entfällt das Projekt) lehnt ein unbekanntes, fremdes oder nicht aktives Projekt mit `400` ab; das bereits gesetzte bleibt erlaubt.
Wird ein Projekt abgelehnt, verliert jedes Element es (ohne `edited`; archivierte Projekte bleiben) und der Stand wird neu veröffentlicht. Ein Core-Event, das ein bereits abgelehntes Projekt nennt, setzt kein Projekt.

## Betrieb

- **Stack:** [`swarm/andy-task.yml`](../swarm/andy-task.yml), Image `andy-task:${ANDY_TASK_VERSION}`
  (`./mvnw -pl andy-task -am package jib:dockerBuild`), Traefik leitet `/api/andy-task` (ohne Präfix) an Port 7082 weiter.
  Schritte siehe [README](../README.md).
- **Secrets:** `andy_db_password` (`spring.datasource.password`) und `kafka_andy_task_password` (`app.kafka.password`).
- **Kafka:** Benutzer `andy-task`; liest `andy_core_task`, `andy_project_project` (Kopie der Projekte), `andy_task_project_retry`, `andy_task_task_retry` und `andy_task_dlt`, schreibt
  `andy_task_*`. `kafka-init` legt die lesbaren Topics an, falls sie fehlen. Fehlen Rechte oder Topics beim Start,
  versucht der Consumer es alle 10 s erneut (`spring.kafka.listener.auth-exception-retry-interval`).

## Entwicklung

```bash
# aus dem Hauptverzeichnis des Repositorys
./mvnw -pl andy-task -am verify               # bauen, testen, Coverage prüfen
./mvnw -pl andy-task -am verify -Popenapi     # openapi.yaml und kafka-api.yaml neu erzeugen
./mvnw -pl andy-task -am package jib:dockerBuild
```

## Offen (_TODO_)

- Events werden nach dem Commit direkt gesendet: Ist Kafka in diesem Moment nicht erreichbar, geht das Event verloren
  (kein Outbox-Muster).

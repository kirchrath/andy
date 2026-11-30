# andy-appointment

Element-Service für **Termine** (Port 7085, Produktion unter `/api/andy-appointment`).
Konventionen, Tech-Stack und Betrieb stehen in [AGENTS.md](../AGENTS.md).

## Zweck

`andy-appointment` verarbeitet die Termine, die `andy-core` aus Eingaben erzeugt:

```
andy_core_appointment ──► CoreAppointmentProjection ──► Appointment ──► andy_appointment_appointment (Kafka)
                          (nur neuere Versionen)                    └──► /topic/appointments (STOMP-Signal)
```

1. Ein `AppointmentEventDto` von `andy-core` (Topic `andy_core_appointment`) wird gelesen; die **Projection**
   `CoreAppointmentProjection(id, coreAppointmentId, version)` lässt nur neuere Versionen durch.
2. Beim ersten Event entsteht ein geplanter **Termin** `Appointment(source = CORE, sourceId = coreAppointmentId, …)`.
   Neuere Versionen übernehmen alle Inhalte – **nur solange der Termin nicht vom Benutzer bearbeitet** wurde
   (`edited`; Bearbeiten, Absagen und Wiederherstellen setzen es).
3. Nach jedem Anlegen und jeder Änderung wird **nach dem Commit** der vollständige Stand als `AppointmentEventDto`
   auf `andy_appointment_appointment` veröffentlicht und ein Signal `AppointmentChangedDto` an `/topic/appointments`
   gesendet.

Fehler werden über `andy_appointment_appointment_retry` wiederholt (Standard 10-mal, 10 s) und landen danach in
`andy_appointment_dlt`; nicht lesbare Events direkt im DLT. Die Core-DTOs werden aus
`src/main/resources/kafka-api/andy-core.yaml` generiert.

## Termin

| Feld | Typ | Herkunft |
|---|---|---|
| `title` | Text (Pflicht, max. 500) | Core-Event / Benutzer |
| `start` | Zeitpunkt (Pflicht) | Core-Event / Benutzer |
| `end` | Zeitpunkt (optional, nicht vor `start`) | Core-Event / Benutzer |
| `allDay` | ja/nein | Core-Event / Benutzer |
| `location` | Text (max. 500) | Core-Event / Benutzer |
| `description` | Text (max. 10.000) | Core-Event / Benutzer |
| `status` | `SCHEDULED`, `CANCELLED` | neu immer `SCHEDULED` |
| `cancelledDate` | Zeitpunkt | beim Absagen |
| `source`, `sourceId` | `CORE` + ID des Core-Termins | Core-Event |
| `area` | `PERSONAL`, `WORK` (Lebensbereich) | Core-Event, danach **unveränderlich** (kein Update-Endpunkt ändert ihn, neuere Core-Versionen auch nicht) |
| `projectId` | Projekt aus `andy-project` (optional, nur aus dem Bereich des Elements) | Core-Event, Eingabe oder Benutzer (zählt als Bearbeitung); neuere Core-Versionen überschreiben es nur bei unbearbeiteten Elementen |
| `origin` | `source` (`MANUAL`, `MAIL`), bei E-Mails `from` und `subject` | Core-Event (`origin`), danach **unveränderlich**; fehlt bei Elementen aus der Zeit davor |
| `tags` | Liste kurzer, kleingeschriebener Texte (höchstens 30 Zeichen) | Core-Event (höchstens 5 von der KI, normalisiert), danach vom Benutzer änderbar (`PUT`, zählt als Bearbeitung); neuere Core-Versionen ersetzen sie nur bei unbearbeiteten Elementen |
| `edited` | ja/nein | `true` nach jeder Änderung durch den Benutzer |

**Ganztägige Termine** beginnen um 00:00 Ortszeit; `end` ist der letzte Tag (ebenfalls 00:00).

**Effektives Ende** (`effective_end`, nur intern): der Zeitpunkt, zu dem der Termin vorbei ist – `end`, ohne Ende
`start`, bei ganztägigen Terminen das Ende des letzten Tages. Es trennt kommende von vergangenen Terminen
(laufende Termine zählen als kommend) und bestimmt die Überschneidung mit einem Zeitraum.

## REST-API

Spezifikation: [openapi.yaml](openapi.yaml). Veröffentlichte Events: [kafka-api.yaml](kafka-api.yaml).

| Methode und Pfad | Zweck |
|---|---|
| `GET /appointments?period=&area=&page=&size=&tag=` | `UPCOMING` (Standard, früheste zuerst), `PAST` (späteste zuerst) oder `ALL`; optional nach Lebensbereich gefiltert |
| `GET /appointments/tags?area=` | Alle Tags der appointments der Bereiche (sortiert), als Vorschläge für die Tags |
| `GET /appointments/range?from=&to=&area=` | alle Termine, die sich mit dem Zeitraum überschneiden (z. B. ein Monat), früheste zuerst; optional nach Lebensbereich gefiltert |
| `GET /appointments/{id}` | Details (`404`, wenn unbekannt) |
| `PUT /appointments/{id}` | bearbeiten; mit `version` (`409` bei Konflikt, `400` bei Ende vor Beginn) |
| `POST /appointments/{id}/cancel` | absagen (bereits abgesagt: unverändert) |
| `POST /appointments/{id}/restore` | wiederherstellen (bereits geplant: unverändert) |

Optionale Felder fehlen in den Antworten, wenn sie leer sind.

**Frontend:** Bereich „Termine“ (`/calendar`, Details unter `/calendar/:id`), siehe
[frontend/docs](../frontend/docs/README.md#termine-schritt-7c).

**Projekte:** Die Listen filtern zusätzlich per `?project=<id>`. Der Service hält eine Kopie der Projekte von
`andy-project` (`project_projection`: ID, Bereich, Status; Topic `andy_project_project`). Eine Änderung per `PUT` mit `projectId` (ohne `projectId` entfällt das Projekt) lehnt ein unbekanntes, fremdes oder nicht aktives Projekt mit `400` ab; das bereits gesetzte bleibt erlaubt.
Wird ein Projekt abgelehnt, verliert jedes Element es (ohne `edited`; archivierte Projekte bleiben) und der Stand wird neu veröffentlicht. Ein Core-Event, das ein bereits abgelehntes Projekt nennt, setzt kein Projekt.

## Betrieb

- **Stack:** [`swarm/andy-appointment.yml`](../swarm/andy-appointment.yml), Image
  `andy-appointment:${ANDY_APPOINTMENT_VERSION}`.
- **Secrets:** `andy_db_password` (`spring.datasource.password`), `kafka_andy_appointment_password`
  (`app.kafka.password`).
- **Kafka:** Benutzer `andy-appointment`; liest `andy_core_appointment`, `andy_project_project` (Kopie der Projekte), `andy_appointment_project_retry`, `andy_appointment_appointment_retry` und
  `andy_appointment_dlt`, schreibt `andy_appointment_*`.

## Entwicklung

```bash
# aus dem Hauptverzeichnis des Repositorys
./mvnw -pl andy-appointment -am verify               # bauen, testen, Coverage prüfen
./mvnw -pl andy-appointment -am verify -Popenapi     # openapi.yaml und kafka-api.yaml neu erzeugen
./mvnw -pl andy-appointment -am package jib:dockerBuild
```

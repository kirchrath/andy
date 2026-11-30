# andy-note

Element-Service für **Notizen** (Port 7084, Produktion unter `/api/andy-note`).
Konventionen, Tech-Stack und Betrieb stehen in [AGENTS.md](../AGENTS.md).

## Zweck

`andy-note` verarbeitet die Notizen (Zusammenfassungen), die `andy-core` aus Eingaben erzeugt:

```
andy_core_note ──► CoreNoteProjection ──► Note ──► andy_note_note (Kafka)
                   (nur neuere Versionen)      └──► /topic/notes (STOMP-Signal)
```

1. Ein `NoteEventDto` von `andy-core` (Topic `andy_core_note`) wird gelesen; die **Projection**
   `CoreNoteProjection(id, coreNoteId, version)` lässt nur neuere Versionen durch.
2. Beim ersten Event entsteht eine aktive **Notiz** `Note(source = CORE, sourceId = coreNoteId, …)`. Neuere
   Versionen übernehmen Titel und Zusammenfassung – **nur solange die Notiz nicht vom Benutzer bearbeitet** wurde
   (`edited`; Bearbeiten, Archivieren und Wiederherstellen setzen es).
3. Nach jedem Anlegen und jeder Änderung wird **nach dem Commit** der vollständige Stand als `NoteEventDto` auf
   `andy_note_note` veröffentlicht und ein Signal `NoteChangedDto` an `/topic/notes` gesendet.

Fehler werden über `andy_note_note_retry` wiederholt (Standard 10-mal, 10 s) und landen danach in `andy_note_dlt`;
nicht lesbare Events direkt im DLT. Die Core-DTOs werden aus `src/main/resources/kafka-api/andy-core.yaml` generiert.

## Notiz

| Feld | Typ | Herkunft |
|---|---|---|
| `title` | Text (Pflicht, max. 500) | Core-Event / Benutzer |
| `summary` | Text (Pflicht, max. 10.000) | Core-Event / Benutzer |
| `status` | `ACTIVE`, `ARCHIVED` | neu immer `ACTIVE` |
| `archivedDate` | Zeitpunkt | beim Archivieren |
| `source`, `sourceId` | `CORE` + ID der Core-Notiz | Core-Event |
| `area` | `PERSONAL`, `WORK` (Lebensbereich) | Core-Event, danach **unveränderlich** (kein Update-Endpunkt ändert ihn, neuere Core-Versionen auch nicht) |
| `projectId` | Projekt aus `andy-project` (optional, nur aus dem Bereich des Elements) | Core-Event, Eingabe oder Benutzer (zählt als Bearbeitung); neuere Core-Versionen überschreiben es nur bei unbearbeiteten Elementen |
| `origin` | `source` (`MANUAL`, `MAIL`), bei E-Mails `from` und `subject` | Core-Event (`origin`), danach **unveränderlich**; fehlt bei Elementen aus der Zeit davor |
| `tags` | Liste kurzer, kleingeschriebener Texte (höchstens 30 Zeichen) | Core-Event (höchstens 5 von der KI, normalisiert), danach vom Benutzer änderbar (`PUT`, zählt als Bearbeitung); neuere Core-Versionen ersetzen sie nur bei unbearbeiteten Elementen |
| `edited` | ja/nein | `true` nach jeder Änderung durch den Benutzer |

## REST-API

Spezifikation: [openapi.yaml](openapi.yaml). Veröffentlichte Events: [kafka-api.yaml](kafka-api.yaml).

| Methode und Pfad | Zweck |
|---|---|
| `GET /notes?status=&area=&page=&size=&tag=` | Liste, optional nach Status und Lebensbereich gefiltert; neueste zuerst |
| `GET /notes/tags?area=` | Alle Tags der notes der Bereiche (sortiert), als Vorschläge für die Tags |
| `GET /notes/{id}` | Details (`404`, wenn unbekannt) |
| `PUT /notes/{id}` | Titel und Zusammenfassung ändern; mit `version` (`409` bei Konflikt) |
| `POST /notes/{id}/archive` | Archivieren (bereits archiviert: unverändert) |
| `POST /notes/{id}/restore` | Wiederherstellen (bereits aktiv: unverändert) |

Optionale Felder fehlen in den Antworten, wenn sie leer sind.

**Frontend:** Bereich „Notizen“ (`/notes`, Details unter `/notes/:id`), siehe
[frontend/docs](../frontend/docs/README.md#warnungen-und-notizen-schritt-7b).

**Projekte:** Die Listen filtern zusätzlich per `?project=<id>`. Der Service hält eine Kopie der Projekte von
`andy-project` (`project_projection`: ID, Bereich, Status; Topic `andy_project_project`). Eine Änderung per `PUT` mit `projectId` (ohne `projectId` entfällt das Projekt) lehnt ein unbekanntes, fremdes oder nicht aktives Projekt mit `400` ab; das bereits gesetzte bleibt erlaubt.
Wird ein Projekt abgelehnt, verliert jedes Element es (ohne `edited`; archivierte Projekte bleiben) und der Stand wird neu veröffentlicht. Ein Core-Event, das ein bereits abgelehntes Projekt nennt, setzt kein Projekt.

## Betrieb

- **Stack:** [`swarm/andy-note.yml`](../swarm/andy-note.yml), Image `andy-note:${ANDY_NOTE_VERSION}`.
- **Secrets:** `andy_db_password` (`spring.datasource.password`), `kafka_andy_note_password` (`app.kafka.password`).
- **Kafka:** Benutzer `andy-note`; liest `andy_core_note`, `andy_project_project` (Kopie der Projekte), `andy_note_project_retry`, `andy_note_note_retry` und `andy_note_dlt`,
  schreibt `andy_note_*`.

## Entwicklung

```bash
# aus dem Hauptverzeichnis des Repositorys
./mvnw -pl andy-note -am verify               # bauen, testen, Coverage prüfen
./mvnw -pl andy-note -am verify -Popenapi     # openapi.yaml und kafka-api.yaml neu erzeugen
./mvnw -pl andy-note -am package jib:dockerBuild
```

## Offen (_TODO_)

- Events werden nach dem Commit direkt gesendet: Ist Kafka in diesem Moment nicht erreichbar, geht das Event verloren
  (kein Outbox-Muster). Gilt ebenso für `andy-alert` und `andy-task`.

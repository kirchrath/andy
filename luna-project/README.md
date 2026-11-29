# luna-project

Element-Service für **Notizen** (Port 7087, Produktion unter `/api/luna-project`).
Konventionen, Tech-Stack und Betrieb stehen in [AGENTS.md](../AGENTS.md).

## Zweck

`luna-project` verarbeitet die Notizen (Zusammenfassungen), die `luna-core` aus Eingaben erzeugt:

```
luna_core_project ──► CoreProjectProjection ──► Project ──► luna_project_project (Kafka)
                   (nur neuere Versionen)      └──► /topic/projects (STOMP-Signal)
```

1. Ein `ProjectEventDto` von `luna-core` (Topic `luna_core_project`) wird gelesen; die **Projection**
   `CoreProjectProjection(id, coreProjectId, version)` lässt nur neuere Versionen durch.
2. Beim ersten Event entsteht eine aktive **Notiz** `Project(source = CORE, sourceId = coreProjectId, …)`. Neuere
   Versionen übernehmen Titel und Zusammenfassung – **nur solange die Notiz nicht vom Benutzer bearbeitet** wurde
   (`edited`; Bearbeiten, Archivieren und Wiederherstellen setzen es).
3. Nach jedem Anlegen und jeder Änderung wird **nach dem Commit** der vollständige Stand als `ProjectEventDto` auf
   `luna_project_project` veröffentlicht und ein Signal `ProjectChangedDto` an `/topic/projects` gesendet.

Fehler werden über `luna_project_project_retry` wiederholt (Standard 10-mal, 10 s) und landen danach in `luna_project_dlt`;
nicht lesbare Events direkt im DLT. Die Core-DTOs werden aus `src/main/resources/kafka-api/luna-core.yaml` generiert.

## Notiz

| Feld | Typ | Herkunft |
|---|---|---|
| `title` | Text (Pflicht, max. 500) | Core-Event / Benutzer |
| `summary` | Text (Pflicht, max. 10.000) | Core-Event / Benutzer |
| `status` | `ACTIVE`, `ARCHIVED` | neu immer `ACTIVE` |
| `archivedDate` | Zeitpunkt | beim Archivieren |
| `source`, `sourceId` | `CORE` + ID der Core-Notiz | Core-Event |
| `area` | `PERSONAL`, `WORK` (Lebensbereich) | Core-Event, danach **unveränderlich** (kein Update-Endpunkt ändert ihn, neuere Core-Versionen auch nicht) |
| `edited` | ja/nein | `true` nach jeder Änderung durch den Benutzer |

## REST-API

Spezifikation: [openapi.yaml](openapi.yaml). Veröffentlichte Events: [kafka-api.yaml](kafka-api.yaml).

| Methode und Pfad | Zweck |
|---|---|
| `GET /projects?status=&area=&page=&size=` | Liste, optional nach Status und Lebensbereich gefiltert; neueste zuerst |
| `GET /projects/{id}` | Details (`404`, wenn unbekannt) |
| `PUT /projects/{id}` | Titel und Zusammenfassung ändern; mit `version` (`409` bei Konflikt) |
| `POST /projects/{id}/archive` | Archivieren (bereits archiviert: unverändert) |
| `POST /projects/{id}/restore` | Wiederherstellen (bereits aktiv: unverändert) |

Optionale Felder fehlen in den Antworten, wenn sie leer sind.

**Frontend:** Bereich „Notizen“ (`/projects`, Details unter `/projects/:id`), siehe
[frontend/docs](../frontend/docs/README.md#warnungen-und-notizen-schritt-7b).

## Betrieb

- **Stack:** [`swarm/luna-project.yml`](../swarm/luna-project.yml), Image `luna-project:${LUNA_PROJECT_VERSION}`.
- **Secrets:** `luna_db_password` (`spring.datasource.password`), `kafka_luna_project_password` (`app.kafka.password`).
- **Kafka:** Benutzer `luna-project`; liest `luna_core_project`, `luna_project_project_retry` und `luna_project_dlt`,
  schreibt `luna_project_*`.

## Entwicklung

```bash
cd luna-project
./mvnw verify               # bauen, testen, Coverage prüfen
./mvnw verify -Popenapi     # openapi.yaml und kafka-api.yaml neu erzeugen
./mvnw package jib:dockerBuild
```

## Offen (_TODO_)

- Events werden nach dem Commit direkt gesendet: Ist Kafka in diesem Moment nicht erreichbar, geht das Event verloren
  (kein Outbox-Muster). Gilt ebenso für `luna-alert` und `luna-task`.

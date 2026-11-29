# luna-project

Service für **Projekte** (Port 7087, Produktion unter `/api/luna-project`).
Konventionen, Tech-Stack und Betrieb stehen in [AGENTS.md](../AGENTS.md#projekte).

## Zweck

Ein Projekt sammelt Aufgaben, Termine, Notizen und Warnungen zu einem Thema (Umzug, Steuererklärung, Website-Relaunch).
Jedes Projekt gehört zu genau einem Lebensbereich; Projekte haben keine Unterprojekte und werden **nie gelöscht**.

```
REST (manuell anlegen, bearbeiten, Status) ──► Project ──► luna_project_project (Kafka) + /topic/projects (STOMP)
luna_core_project (Vorschläge der KI) ───────►
```

## Projekt

| Feld | Typ | Hinweis |
|---|---|---|
| `name` | Text (Pflicht, max. 200) | je Bereich eindeutig, ohne Beachtung der Schreibweise (`name_key`); abgelehnte Projekte zählen nicht |
| `description` | Text (optional, max. 2000) | |
| `status` | `PROPOSED`, `ACTIVE`, `ARCHIVED`, `REJECTED` | manuell angelegt: sofort `ACTIVE` |
| `area` | `PERSONAL`, `WORK` | nach dem Anlegen **unveränderlich** |

Übergänge: `PROPOSED → ACTIVE` (bestätigen) oder `REJECTED` (ablehnen), `ACTIVE → ARCHIVED`, `ARCHIVED → ACTIVE`
(wieder aktivieren). Umbenennen geht nur bei `PROPOSED` und `ACTIVE`. Derselbe Status noch einmal ändert nichts, jeder andere
unzulässige Übergang antwortet mit `409`.

## Vorschläge der KI

`luna-core` veröffentlicht neue Projekte als `ProjectProposalEventDto` auf `luna_core_project`. Die ID des Vorschlags
wird die ID des Projekts (die Elemente der Eingabe tragen sie schon). Ein Vorschlag, dessen Name im Bereich schon vergeben ist,
wird als `REJECTED` gespeichert, damit die Element-Services die Zuordnung verwerfen. Fehler werden über
`luna_project_project_retry` wiederholt (Standard 10-mal, 10 s) und landen danach in `luna_project_dlt`.
Die Core-DTOs werden aus `src/main/resources/kafka-api/luna-core.yaml` generiert.

## REST-API

Spezifikation: [openapi.yaml](openapi.yaml). Veröffentlichte Events: [kafka-api.yaml](kafka-api.yaml).

| Methode und Pfad | Zweck |
|---|---|
| `GET /projects?status=&area=&page=&size=` | Liste, optional nach Status und Lebensbereich gefiltert; neueste zuerst |
| `POST /projects` | manuell anlegen (`name`, `description`, `area`), sofort aktiv; `201` mit `ResourceReferenceDto`, `409` bei doppeltem Namen |
| `GET /projects/{id}` | Details (`404`, wenn unbekannt) |
| `PUT /projects/{id}` | Name und Beschreibung ändern; mit `version` (`409` bei Konflikt oder doppeltem Namen) |
| `POST /projects/{id}/archive` / `reactivate` / `confirm` / `reject` | Statuswechsel |

Jede Änderung wird nach dem Commit als `ProjectEventDto` auf `luna_project_project` veröffentlicht (Key = ID) und als Signal
`ProjectChangedDto` an `/topic/projects` gesendet.

**Frontend:** Bereich „Projekte“ (`/projects`, `/projects/new`, `/projects/:id`), siehe
[frontend/docs](../frontend/docs/README.md#projekte-schritt-11).

## Betrieb

- **Stack:** [`swarm/luna-project.yml`](../swarm/luna-project.yml), Image `luna-project:${LUNA_PROJECT_VERSION}`.
- **Secrets:** `luna_db_password` (`spring.datasource.password`), `kafka_luna_project_password` (`app.kafka.password`).
- **Kafka:** Benutzer `luna-project`; liest `luna_core_project`, `luna_project_project_retry` und `luna_project_dlt`,
  schreibt `luna_project_*`.

## Entwicklung

```bash
cd luna-project
./mvnw verify               # bauen, testen, Coverage prüfen
./mvnw verify -Popenapi     # openapi.yaml, kafka-api.yaml und die Kopien bei den Konsumenten neu erzeugen
./mvnw package jib:dockerBuild
```

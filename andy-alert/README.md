# andy-alert

Element-Service für **Warnungen** (Alerts) (Port 7083, Produktion unter `/api/andy-alert`).
Konventionen, Tech-Stack und Betrieb stehen in [AGENTS.md](../AGENTS.md).

## Zweck

`andy-alert` verarbeitet die Alerts, die `andy-core` aus Eingaben erzeugt, und verwaltet ihren Status:

```
andy_core_alert ──► CoreAlertProjection ──► Alert ──► andy_alert_alert (Kafka)
                    (nur neuere Versionen)        └──► /topic/alerts (STOMP-Signal)
```

1. Ein `AlertEventDto` von `andy-core` (Topic `andy_core_alert`) wird gelesen; die **Projection**
   `CoreAlertProjection(id, coreAlertId, version)` lässt nur neuere Versionen durch.
2. Beim ersten Event entsteht ein offener **Alert** `Alert(source = CORE, sourceId = coreAlertId, …)`.
   Der Inhalt wird **nicht vom Benutzer bearbeitet**; neuere Versionen übernehmen daher immer Titel, Meldung, Schwere
   und betroffenes System. Der Status bleibt erhalten (kein `edited`).
3. Nach jedem Anlegen und jeder Änderung wird **nach dem Commit** der vollständige Stand als `AlertEventDto` auf
   `andy_alert_alert` veröffentlicht und ein Signal `AlertChangedDto` an `/topic/alerts` gesendet.

**Zweite Quelle: Kafka.** `andy-kafka` liest die Dead-Letter-Topics fremder Kafka-Cluster und veröffentlicht jede
Nachricht auf `andy_kafka_alert` (Kafka-API: `src/main/resources/kafka-api/andy-kafka.yaml`). `andy-alert` liest das
Topic **direkt, ohne `andy-core`**, und legt je Nachricht einen offenen **Alert** `Alert(source = KAFKA, sourceId =
Event-ID, …)` an: Titel = Topic, Meldung = `Exception-Klasse: Fehlertext`, `Topic: <Ursprungstopic>` und der (ggf.
gekürzte) Inhalt, betroffenes System = Cluster, Schwere `WARNING`, Herkunft `KAFKA` (`from` = Cluster, `subject` =
Topic), Bereich vom Cluster. Die Event-ID ist aus Cluster, Topic, Partition und Offset fest: eine Nachricht, die noch einmal
ankommt, ändert nichts. Fehler gehen über `andy_alert_kafka_retry` in den DLT.

Fehler werden über `andy_alert_alert_retry` wiederholt (Standard 10-mal, 10 s) und landen danach in `andy_alert_dlt`;
nicht lesbare Events direkt im DLT. Die Core-DTOs werden aus `src/main/resources/kafka-api/andy-core.yaml` generiert.

## Alert

| Feld | Typ | Herkunft |
|---|---|---|
| `title`, `message` | Text | Core-Event |
| `severity` | `INFO`, `WARNING`, `CRITICAL` | Core-Event |
| `affectedSystem` | Text (optional) | Core-Event |
| `status` | `OPEN`, `ACKNOWLEDGED`, `RESOLVED` | neu immer `OPEN` |
| `acknowledgedDate`, `resolvedDate` | Zeitpunkt | beim Bestätigen bzw. Beheben |
| `source`, `sourceId` | `CORE` + ID des Core-Alerts, oder `KAFKA` + ID des Kafka-Events | Core-Event bzw. Event von `andy-kafka` |
| `area` | `PERSONAL`, `WORK` (Lebensbereich) | Core-Event, danach **unveränderlich** (kein Update-Endpunkt ändert ihn, neuere Core-Versionen auch nicht) |
| `projectId` | Projekt aus `andy-project` (optional, nur aus dem Bereich des Elements) | Core-Event; danach nur durch den Benutzer (`PUT /alerts/{id}/project`), neuere Core-Versionen ändern es nie |
| `origin` | `source` (`MANUAL`, `MAIL`, `KAFKA`), bei E-Mails `from` und `subject`, bei Kafka Cluster (`from`) und Topic (`subject`) | Core-Event (`origin`), danach **unveränderlich**; fehlt bei Elementen aus der Zeit davor |
| `tags` | Liste kurzer, kleingeschriebener Texte (höchstens 30 Zeichen) | Core-Event (höchstens 5 von der KI, normalisiert), danach vom Benutzer änderbar (`PUT /alerts/{id}/tags`); neuere Core-Versionen ersetzen sie nur bei unbearbeiteten Elementen (Warnungen: immer) |

Für die Sortierung nach Schwere speichert der Service zusätzlich `severity_rank` (`CRITICAL` 0, `WARNING` 1,
`INFO` 2), weil die Schwere selbst als Text gespeichert ist.

## REST-API

Spezifikation: [openapi.yaml](openapi.yaml). Veröffentlichte Events: [kafka-api.yaml](kafka-api.yaml).

| Methode und Pfad | Zweck |
|---|---|
| `GET /alerts?status=&status=&area=&page=&size=&tag=` | Liste, optional nach einem oder mehreren Status und nach Lebensbereich gefiltert; schwerste zuerst, dann neueste |
| `GET /alerts/tags?area=` | Alle Tags der alerts der Bereiche (sortiert), als Vorschläge für die Tags |
| `PUT /alerts/{id}/tags` | Tags der Warnung setzen (`{"tags": [...]}`, normalisiert; ohne Angabe werden sie entfernt) |
| `GET /alerts/{id}` | Details (`404`, wenn unbekannt) |
| `POST /alerts/{id}/acknowledge` | Bestätigen (`OPEN` → `ACKNOWLEDGED`; bereits bestätigt: unverändert; behoben: `409`) |
| `POST /alerts/{id}/resolve` | Beheben (aus `OPEN` oder `ACKNOWLEDGED`; bereits behoben: unverändert) |
| `POST /alerts/{id}/reopen` | Wieder öffnen (→ `OPEN`, Zeitpunkte werden gelöscht; bereits offen: unverändert) |

Optionale Felder fehlen in den Antworten, wenn sie leer sind.

**Frontend:** Bereich „Warnungen“ (`/alerts`, Details unter `/alerts/:id`), siehe
[frontend/docs](../frontend/docs/README.md#warnungen-und-notizen-schritt-7b).

**Projekte:** Die Listen filtern zusätzlich per `?project=<id>`. Der Service hält eine Kopie der Projekte von
`andy-project` (`project_projection`: ID, Bereich, Status; Topic `andy_project_project`). `PUT /alerts/{id}/project` (`{projectId}`; ohne `projectId` wird das Projekt entfernt) lehnt ein unbekanntes, fremdes oder nicht aktives Projekt mit `400` ab.
Wird ein Projekt abgelehnt, verliert jedes Element es (ohne `edited`; archivierte Projekte bleiben) und der Stand wird neu veröffentlicht. Ein Core-Event, das ein bereits abgelehntes Projekt nennt, setzt kein Projekt.

## Betrieb

- **Stack:** [`swarm/andy-alert.yml`](../swarm/andy-alert.yml), Image `andy-alert:${ANDY_ALERT_VERSION}`.
- **Secrets:** `andy_db_password` (`spring.datasource.password`), `kafka_andy_alert_password` (`app.kafka.password`).
- **Kafka:** Benutzer `andy-alert`; liest `andy_core_alert`, `andy_kafka_alert`, `andy_project_project` (Kopie der Projekte), `andy_alert_project_retry`, `andy_alert_alert_retry`, `andy_alert_kafka_retry` und `andy_alert_dlt`,
  schreibt `andy_alert_*`.

## Entwicklung

```bash
# aus dem Hauptverzeichnis des Repositorys
./mvnw -pl andy-alert -am verify               # bauen, testen, Coverage prüfen
./mvnw -pl andy-alert -am verify -Popenapi     # openapi.yaml und kafka-api.yaml neu erzeugen
./mvnw -pl andy-alert -am package jib:dockerBuild
```

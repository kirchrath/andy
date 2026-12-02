# andy-contract

Element-Service für **Verträge** (Port 7093, Produktion unter `/api/andy-contract`).
Konventionen, Tech-Stack und Betrieb stehen in [AGENTS.md](../AGENTS.md).

## Zweck

`andy-contract` verarbeitet die Verträge, die `andy-core` aus Eingaben erzeugt, und verwaltet sie als eigene Verträge:

> **Vertrags-Events von `andy-core` kommen rein, werden gespeichert und jede Änderung wird weitergemeldet.**

## Verarbeitung der Core-Events

```
andy_core_contract ──► CoreContractProjection ──► Contract ──► andy_contract_contract (Kafka)
                   (nur neuere Versionen)      └──► /topic/contracts (STOMP-Signal)
```

1. Ein `ContractEventDto` von `andy-core` (Topic `andy_core_contract`, Key = Core-ID) wird gelesen.
2. Die **Projection** `CoreContractProjection(id, coreContractId, version)` merkt sich je Core-Vertrag die zuletzt
   verarbeitete Version (`audit.version` des Core-Events). Events mit gleicher oder älterer Version werden verworfen.
3. Beim ersten Event entsteht eine aktiver **Vertrag** `Contract(source = CORE, sourceId = coreContractId, …)`.
   Neuere Versionen übernehmen Vertragspartner, Titel, Beginn, Ende, Kündigungsfrist und Beschreibung – **nur solange der Vertrag nicht vom
   Benutzer bearbeitet** wurde (`edited = false`). Bei bearbeiteten Verträgen wird die Version nur in der Projection
   vermerkt.
4. Nach jedem Anlegen und jeder Änderung wird **nach dem Commit** der vollständige Stand als `ContractEventDto`
   (`id`, `audit`, `data`; Key = Contract-ID) auf `andy_contract_contract` veröffentlicht und ein Signal `ContractChangedDto` an
   `/topic/contracts` gesendet.

Fehler bei der Verarbeitung werden über das Retry-Topic `andy_contract_contract_retry` wiederholt (Standard: 10-mal im
Abstand von 10 s, `app.kafka.retry.*`), danach landet das Event im DLT `andy_contract_dlt`. Nicht lesbare Events gehen
ohne Wiederholung direkt ins DLT.

Die Java-Typen der Core-Events werden beim Build aus `src/main/resources/kafka-api/andy-core.yaml` generiert
(Package `de.kirchrath.andy.contract.dto.core`). Die Datei ist eine Kopie von `andy-core/kafka-api.yaml` und wird vom
`GenerateOpenApiTest` in `andy-core` geschrieben.

## Vertrag

| Feld | Typ | Herkunft |
|---|---|---|
| `counterparty` | Text (Pflicht, max. 500): die andere Vertragspartei | Core-Event / Benutzer |
| `title` | Text (Pflicht, max. 500) | Core-Event / Benutzer |
| `startDate`, `endDate` | Zeitpunkt | Core-Event / Benutzer |
| `cancellationDeadline` | Zeitpunkt: letzter Tag zum Kündigen | Core-Event / Benutzer |
| `description` | Text (max. 10.000) | Core-Event / Benutzer |
| `status` | `ACTIVE`, `CANCELLED`, `ENDED` | neu immer `ACTIVE` |
| `cancelledDate` | Zeitpunkt | beim Kündigen |
| `source`, `sourceId` | `CORE` + ID der Core-Vertrag | Core-Event |
| `area` | `PERSONAL`, `WORK` (Lebensbereich) | Core-Event, danach **unveränderlich** (kein Update-Endpunkt ändert ihn, neuere Core-Versionen auch nicht) |
| `projectId` | Projekt aus `andy-project` (optional, nur aus dem Bereich des Elements) | Core-Event, Eingabe oder Benutzer (zählt als Bearbeitung); neuere Core-Versionen überschreiben es nur bei unbearbeiteten Elementen |
| `origin` | `source` (`MANUAL`, `MAIL`), bei E-Mails `from` und `subject` | Core-Event (`origin`), danach **unveränderlich**; fehlt bei Elementen aus der Zeit davor |
| `tags` | Liste kurzer, kleingeschriebener Texte (höchstens 30 Zeichen) | Core-Event (höchstens 5 von der KI, normalisiert), danach vom Benutzer änderbar (`PUT`, zählt als Bearbeitung); neuere Core-Versionen ersetzen sie nur bei unbearbeiteten Elementen |
| `edited` | ja/nein | `true` nach jeder Änderung durch den Benutzer |

## REST-API

Spezifikation: [openapi.yaml](openapi.yaml). Veröffentlichte Events: [kafka-api.yaml](kafka-api.yaml).

| Methode und Pfad | Zweck |
|---|---|
| `GET /contracts?status=&area=&page=&size=&tag=` | Liste, optional nach Status und Lebensbereich gefiltert; sortiert nach Fälligkeit (ohne Fälligkeit zuletzt), dann Eingang |
| `GET /contracts/tags?area=` | Alle Tags der Verträge der Bereiche (sortiert), als Vorschläge für die Tags |
| `GET /contracts/deadlines?from=&to=&area=&project=` | Verträge (jeder Status) mit Kündigungsfrist in [`from`, `to`), die früheste zuerst, in einer Seite |
| `GET /contracts/{id}` | Details (`404`, wenn unbekannt) |
| `PUT /contracts/{id}` | Alle Felder ändern; mit `version` (`409` bei Konflikt) |
| `POST /contracts/{id}/cancel` | Kündigen (bereits gekündigt: unverändert) |
| `POST /contracts/{id}/end` | Beenden (bereits beendet: unverändert) |
| `POST /contracts/{id}/reactivate` | Wieder aktivieren (bereits aktiv: unverändert) |

Optionale Felder (`description`, `dueDate`, `paidDate`, `sourceId`) fehlen in den Antworten, wenn sie leer
sind (`spring.jackson.default-property-inclusion: non_null`).

**Frontend:** Reiter „Verträge“ der Seite „Finanzen & Verträge“ (folgt in Stufe 4, siehe [FINANCE.md](../FINANCE.md)).

## Konfiguration

| Property | Bedeutung |
|---|---|
| `app.kafka.topics.core-contract` | Eingang `andy_core_contract` |
| `app.kafka.topics.core-contract-retry` | Retry-Topic `andy_contract_contract_retry` |
| `app.kafka.topics.dlt` | Dead-Letter-Topic `andy_contract_dlt` |
| `app.kafka.topics.contract` | Ausgang `andy_contract_contract` |
| `app.kafka.retry.retries` / `delay` | Wiederholungen (Standard 10) und Abstand (Standard 10 s) |
| `app.websocket.topics.contracts` | STOMP-Topic für Änderungssignale (`/topic/contracts`) |

Datenbank-Schema `andy_contract`; Kafka-Benutzer und Consumer-Gruppe `andy-contract`.

**Projekte:** Die Listen filtern zusätzlich per `?project=<id>`. Der Service hält eine Kopie der Projekte von
`andy-project` (`project_projection`: ID, Bereich, Status; Topic `andy_project_project`). Eine Änderung per `PUT` mit `projectId` (ohne `projectId` entfällt das Projekt) lehnt ein unbekanntes, fremdes oder nicht aktives Projekt mit `400` ab; das bereits gesetzte bleibt erlaubt.
Wird ein Projekt abgelehnt, verliert jedes Element es (ohne `edited`; archivierte Projekte bleiben) und der Stand wird neu veröffentlicht. Ein Core-Event, das ein bereits abgelehntes Projekt nennt, setzt kein Projekt.

## Betrieb

- **Stack:** [`swarm/andy-contract.yml`](../swarm/andy-contract.yml), Image `andy-contract:${ANDY_CONTRACT_VERSION}`
  (`./mvnw -pl andy-contract -am package jib:dockerBuild`), Traefik leitet `/api/andy-contract` (ohne Präfix) an Port 7093 weiter.
  Schritte siehe [README](../README.md).
- **Secrets:** `andy_db_password` (`spring.datasource.password`) und `kafka_andy_contract_password` (`app.kafka.password`).
- **Kafka:** Benutzer `andy-contract`; liest `andy_core_contract`, `andy_project_project` (Kopie der Projekte), `andy_contract_project_retry`, `andy_contract_contract_retry` und `andy_contract_dlt`, schreibt
  `andy_contract_*`. `kafka-init` legt die lesbaren Topics an, falls sie fehlen. Fehlen Rechte oder Topics beim Start,
  versucht der Consumer es alle 10 s erneut (`spring.kafka.listener.auth-exception-retry-interval`).

## Entwicklung

```bash
# aus dem Hauptverzeichnis des Repositorys
./mvnw -pl andy-contract -am verify               # bauen, testen, Coverage prüfen
./mvnw -pl andy-contract -am verify -Popenapi     # openapi.yaml und kafka-api.yaml neu erzeugen
./mvnw -pl andy-contract -am package jib:dockerBuild
```

## Offen (_TODO_)

- Events werden nach dem Commit direkt gesendet: Ist Kafka in diesem Moment nicht erreichbar, geht das Event verloren
  (kein Outbox-Muster).

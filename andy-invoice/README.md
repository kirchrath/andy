# andy-invoice

Element-Service für **Rechnungen** (Port 7092, Produktion unter `/api/andy-invoice`).
Konventionen, Tech-Stack und Betrieb stehen in [AGENTS.md](../AGENTS.md).

## Zweck

`andy-invoice` verarbeitet die Rechnungen, die `andy-core` aus Eingaben erzeugt, und verwaltet sie als eigene Rechnungen:

> **Rechnungs-Events von `andy-core` kommen rein, werden gespeichert und jede Änderung wird weitergemeldet.**

## Verarbeitung der Core-Events

```
andy_core_invoice ──► CoreInvoiceProjection ──► Invoice ──► andy_invoice_invoice (Kafka)
                   (nur neuere Versionen)      └──► /topic/invoices (STOMP-Signal)
```

1. Ein `InvoiceEventDto` von `andy-core` (Topic `andy_core_invoice`, Key = Core-ID) wird gelesen.
2. Die **Projection** `CoreInvoiceProjection(id, coreInvoiceId, version)` merkt sich je Core-Rechnung die zuletzt
   verarbeitete Version (`audit.version` des Core-Events). Events mit gleicher oder älterer Version werden verworfen.
3. Beim ersten Event entsteht eine offene **Rechnung** `Invoice(source = CORE, sourceId = coreInvoiceId, …)`.
   Neuere Versionen übernehmen Aussteller, Nummer, Betrag, Währung, Beschreibung und Fälligkeit – **nur solange die Rechnung nicht vom
   Benutzer bearbeitet** wurde (`edited = false`). Bei bearbeiteten Rechnungen wird die Version nur in der Projection
   vermerkt.
4. Nach jedem Anlegen und jeder Änderung wird **nach dem Commit** der vollständige Stand als `InvoiceEventDto`
   (`id`, `audit`, `data`; Key = Invoice-ID) auf `andy_invoice_invoice` veröffentlicht und ein Signal `InvoiceChangedDto` an
   `/topic/invoices` gesendet.

Fehler bei der Verarbeitung werden über das Retry-Topic `andy_invoice_invoice_retry` wiederholt (Standard: 10-mal im
Abstand von 10 s, `app.kafka.retry.*`), danach landet das Event im DLT `andy_invoice_dlt`. Nicht lesbare Events gehen
ohne Wiederholung direkt ins DLT.

Die Java-Typen der Core-Events werden beim Build aus `src/main/resources/kafka-api/andy-core.yaml` generiert
(Package `de.kirchrath.andy.invoice.dto.core`). Die Datei ist eine Kopie von `andy-core/kafka-api.yaml` und wird vom
`GenerateOpenApiTest` in `andy-core` geschrieben.

## Rechnung

| Feld | Typ | Herkunft |
|---|---|---|
| `issuer` | Text (Pflicht, max. 500): wer die Rechnung ausgestellt hat | Core-Event / Benutzer |
| `invoiceNumber` | Text (max. 200) | Core-Event / Benutzer |
| `amount` | Dezimalzahl (Pflicht, ≥ 0, zwei Nachkommastellen gespeichert) | Core-Event / Benutzer |
| `currency` | Währungscode nach ISO 4217 (Pflicht, drei Buchstaben, groß gespeichert) | Core-Event / Benutzer |
| `description` | Text (max. 10.000) | Core-Event / Benutzer |
| `dueDate` | Zeitpunkt | Core-Event / Benutzer |
| `status` | `OPEN`, `PAID`, `CANCELLED` | neu immer `OPEN` |
| `paidDate` | Zeitpunkt | beim Bezahlen |
| `source`, `sourceId` | `CORE` + ID der Core-Rechnung | Core-Event |
| `area` | `PERSONAL`, `WORK` (Lebensbereich) | Core-Event, danach **unveränderlich** (kein Update-Endpunkt ändert ihn, neuere Core-Versionen auch nicht) |
| `projectId` | Projekt aus `andy-project` (optional, nur aus dem Bereich des Elements) | Core-Event, Eingabe oder Benutzer (zählt als Bearbeitung); neuere Core-Versionen überschreiben es nur bei unbearbeiteten Elementen |
| `origin` | `source` (`MANUAL`, `MAIL`), bei E-Mails `from` und `subject` | Core-Event (`origin`), danach **unveränderlich**; fehlt bei Elementen aus der Zeit davor |
| `tags` | Liste kurzer, kleingeschriebener Texte (höchstens 30 Zeichen) | Core-Event (höchstens 5 von der KI, normalisiert), danach vom Benutzer änderbar (`PUT`, zählt als Bearbeitung); neuere Core-Versionen ersetzen sie nur bei unbearbeiteten Elementen |
| `edited` | ja/nein | `true` nach jeder Änderung durch den Benutzer |

## REST-API

Spezifikation: [openapi.yaml](openapi.yaml). Veröffentlichte Events: [kafka-api.yaml](kafka-api.yaml).

| Methode und Pfad | Zweck |
|---|---|
| `GET /invoices?status=&area=&page=&size=&tag=` | Liste, optional nach Status und Lebensbereich gefiltert; sortiert nach Fälligkeit (ohne Fälligkeit zuletzt), dann Eingang |
| `GET /invoices/tags?area=` | Alle Tags der Rechnungen der Bereiche (sortiert), als Vorschläge für die Tags |
| `GET /invoices/due?from=&to=&area=&project=` | Rechnungen (jeder Status) mit Fälligkeit in [`from`, `to`), die früheste zuerst, in einer Seite; für die Ansicht „Termine“ im Frontend |
| `GET /invoices/{id}` | Details (`404`, wenn unbekannt) |
| `PUT /invoices/{id}` | Alle Felder ändern; mit `version` (`409` bei Konflikt) |
| `POST /invoices/{id}/pay` | Bezahlen (bereits bezahlt: unverändert) |
| `POST /invoices/{id}/cancel` | Stornieren (bereits storniert: unverändert) |
| `POST /invoices/{id}/reopen` | Wieder öffnen (bereits offen: unverändert) |

Optionale Felder (`description`, `dueDate`, `paidDate`, `sourceId`) fehlen in den Antworten, wenn sie leer
sind (`spring.jackson.default-property-inclusion: non_null`).

**Frontend:** Reiter „Rechnungen“ der Seite „Finanzen & Verträge“ (folgt in Stufe 2, siehe [FINANCE.md](../FINANCE.md)).

## Konfiguration

| Property | Bedeutung |
|---|---|
| `app.kafka.topics.core-invoice` | Eingang `andy_core_invoice` |
| `app.kafka.topics.core-invoice-retry` | Retry-Topic `andy_invoice_invoice_retry` |
| `app.kafka.topics.dlt` | Dead-Letter-Topic `andy_invoice_dlt` |
| `app.kafka.topics.invoice` | Ausgang `andy_invoice_invoice` |
| `app.kafka.retry.retries` / `delay` | Wiederholungen (Standard 10) und Abstand (Standard 10 s) |
| `app.websocket.topics.invoices` | STOMP-Topic für Änderungssignale (`/topic/invoices`) |

Datenbank-Schema `andy_invoice`; Kafka-Benutzer und Consumer-Gruppe `andy-invoice`.

**Projekte:** Die Listen filtern zusätzlich per `?project=<id>`. Der Service hält eine Kopie der Projekte von
`andy-project` (`project_projection`: ID, Bereich, Status; Topic `andy_project_project`). Eine Änderung per `PUT` mit `projectId` (ohne `projectId` entfällt das Projekt) lehnt ein unbekanntes, fremdes oder nicht aktives Projekt mit `400` ab; das bereits gesetzte bleibt erlaubt.
Wird ein Projekt abgelehnt, verliert jedes Element es (ohne `edited`; archivierte Projekte bleiben) und der Stand wird neu veröffentlicht. Ein Core-Event, das ein bereits abgelehntes Projekt nennt, setzt kein Projekt.

## Betrieb

- **Stack:** [`swarm/andy-invoice.yml`](../swarm/andy-invoice.yml), Image `andy-invoice:${ANDY_INVOICE_VERSION}`
  (`./mvnw -pl andy-invoice -am package jib:dockerBuild`), Traefik leitet `/api/andy-invoice` (ohne Präfix) an Port 7092 weiter.
  Schritte siehe [README](../README.md).
- **Secrets:** `andy_db_password` (`spring.datasource.password`) und `kafka_andy_invoice_password` (`app.kafka.password`).
- **Kafka:** Benutzer `andy-invoice`; liest `andy_core_invoice`, `andy_project_project` (Kopie der Projekte), `andy_invoice_project_retry`, `andy_invoice_invoice_retry` und `andy_invoice_dlt`, schreibt
  `andy_invoice_*`. `kafka-init` legt die lesbaren Topics an, falls sie fehlen. Fehlen Rechte oder Topics beim Start,
  versucht der Consumer es alle 10 s erneut (`spring.kafka.listener.auth-exception-retry-interval`).

## Entwicklung

```bash
# aus dem Hauptverzeichnis des Repositorys
./mvnw -pl andy-invoice -am verify               # bauen, testen, Coverage prüfen
./mvnw -pl andy-invoice -am verify -Popenapi     # openapi.yaml und kafka-api.yaml neu erzeugen
./mvnw -pl andy-invoice -am package jib:dockerBuild
```

## Offen (_TODO_)

- Events werden nach dem Commit direkt gesendet: Ist Kafka in diesem Moment nicht erreichbar, geht das Event verloren
  (kein Outbox-Muster).

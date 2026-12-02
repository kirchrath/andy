# andy-shopping

Element-Service für die **Einkaufsliste** (Port 7094, Produktion unter `/api/andy-shopping`).
Konventionen, Tech-Stack und Betrieb stehen in [AGENTS.md](../AGENTS.md).

## Zweck

`andy-shopping` verwaltet die **Einkaufsliste** (Port 7094, Produktion unter `/api/andy-shopping`):

> **Artikel-Events von `andy-core` und manuell eingegebene Artikel kommen auf eine Liste je Lebensbereich; jede Änderung wird weitergemeldet.**

## Verarbeitung der Core-Events

```
andy_core_shopping_item ──► CoreShoppingItemProjection ──► ShoppingItem ──► andy_shopping_item (Kafka)
                         (nur neuere Versionen)           └──► /topic/shopping-items (STOMP-Signal)
```

1. Ein `ShoppingItemEventDto` von `andy-core` (Topic `andy_core_shopping_item`, Key = Core-ID) wird gelesen.
2. Die **Projection** merkt sich je Core-Artikel die zuletzt verarbeitete Version; gleiche oder ältere Events werden verworfen.
3. Beim ersten Event entsteht ein offener **Artikel** `ShoppingItem(source = CORE, sourceId = coreId, …)` – **außer** ein
   offener Artikel desselben Bereichs mit gleichem Namen und gleicher Einheit (ohne Groß-/Kleinschreibung) ist schon auf der
   Liste: dann wird dessen **Menge erhöht** und nichts Neues angelegt. Neuere Versionen aktualisieren den Artikel nur solange er
   nicht vom Benutzer bearbeitet wurde (`edited = false`).
4. Nach jedem Anlegen und jeder Änderung wird nach dem Commit der Stand als `ShoppingItemEventDto` (Key = Artikel-ID) auf
   `andy_shopping_item` veröffentlicht und ein Signal `ShoppingItemChangedDto` an `/topic/shopping-items` gesendet.

Fehler werden über `andy_shopping_core_item_retry` wiederholt (Standard: 10-mal im Abstand von 10 s), danach landet das Event im
DLT `andy_shopping_dlt`. Die Java-Typen der Core-Events werden aus `src/main/resources/kafka-api/andy-core.yaml` generiert
(Kopie von `andy-core/kafka-api.yaml`, geschrieben vom `GenerateOpenApiTest` in `andy-core`).

## Artikel

| Feld | Typ | Herkunft |
|---|---|---|
| `name` | Text (Pflicht, max. 500) | Core-Event / Benutzer |
| `quantity` | Dezimalzahl (≥ 0, optional) | Core-Event / Benutzer |
| `unit` | Text (max. 50, optional) | Core-Event / Benutzer |
| `category` | freier Text (max. 200, optional); Vorschläge aus den bisherigen Kategorien | Core-Event / Benutzer |
| `note` | Text (max. 2.000, optional) | Core-Event / Benutzer |
| `status` | `OPEN`, `BOUGHT`, `REMOVED` | neu immer `OPEN` |
| `boughtDate` | Zeitpunkt | beim Abhaken |
| `source`, `sourceId` | `CORE` + Core-ID, oder `MANUAL` | Core-Event / Eingabe |
| `area` | `PERSONAL`, `WORK` | Core-Event / Eingabe, danach **unveränderlich** |
| `projectId` | Projekt aus `andy-project` (optional, aktiv und aus dem Bereich des Artikels) | Core-Event / Benutzer |
| `edited` | ja/nein | `true` nach einer Änderung per `PUT` |

Keine Tags und keine Herkunft.

## REST-API

Spezifikation: [openapi.yaml](openapi.yaml). Veröffentlichte Events: [kafka-api.yaml](kafka-api.yaml).

| Methode und Pfad | Zweck |
|---|---|
| `GET /shopping-items?status=&area=&project=` | Liste ohne entfernte Artikel (oder nach Status), nach Kategorie (ohne Kategorie zuletzt) und Name sortiert, ohne Seiten |
| `GET /shopping-items/categories?area=` | Kategorien der Artikel der Bereiche (sortiert) als Vorschläge |
| `POST /shopping-items` | Artikel anlegen (`area`, `name`, optional Menge, Einheit, Kategorie, Notiz, Projekt) |
| `GET /shopping-items/{id}` | Details (`404`, wenn unbekannt) |
| `PUT /shopping-items/{id}` | Alle Felder ändern; mit `version` (`409` bei Konflikt) |
| `POST /shopping-items/{id}/buy` | Abhaken (bereits gekauft: unverändert) |
| `POST /shopping-items/{id}/reopen` | Wieder auf die Liste (gekauft oder entfernt) |
| `POST /shopping-items/{id}/remove` | Von der Liste entfernen (Status `REMOVED`) |
| `POST /shopping-items/remove-bought?area=` | Alle gekauften Artikel der Bereiche entfernen; Antwort: Anzahl |

Optionale Felder fehlen in den Antworten, wenn sie leer sind (`spring.jackson.default-property-inclusion: non_null`).

**Frontend:** Seite „Einkauf & Haushalt“ (folgt in Stufe 3, siehe [SHOPPING.md](../SHOPPING.md)).

## Konfiguration

| Property | Bedeutung |
|---|---|
| `app.kafka.topics.core-shopping-item` | Eingang `andy_core_shopping_item` |
| `app.kafka.topics.core-shopping-item-retry` | Retry-Topic `andy_shopping_core_item_retry` |
| `app.kafka.topics.dlt` | Dead-Letter-Topic `andy_shopping_dlt` |
| `app.kafka.topics.shoppingItem` | Ausgang `andy_shopping_item` |
| `app.kafka.retry.retries` / `delay` | Wiederholungen (Standard 10) und Abstand (Standard 10 s) |
| `app.websocket.topics.shoppingItems` | STOMP-Topic für Änderungssignale (`/topic/shopping-items`) |

Datenbank-Schema `andy_shopping`; Kafka-Benutzer und Consumer-Gruppe `andy-shopping`.

**Projekte:** Die Listen filtern zusätzlich per `?project=<id>`. Der Service hält eine Kopie der Projekte von
`andy-project` (`project_projection`: ID, Bereich, Status; Topic `andy_project_project`). Eine Änderung per `PUT` mit `projectId` (ohne `projectId` entfällt das Projekt) lehnt ein unbekanntes, fremdes oder nicht aktives Projekt mit `400` ab; das bereits gesetzte bleibt erlaubt.
Wird ein Projekt abgelehnt, verliert jedes Element es (ohne `edited`; archivierte Projekte bleiben) und der Stand wird neu veröffentlicht. Ein Core-Event, das ein bereits abgelehntes Projekt nennt, setzt kein Projekt.

## Betrieb

- **Stack:** [`swarm/andy-shopping.yml`](../swarm/andy-shopping.yml), Image `andy-shopping:${ANDY_SHOPPING_VERSION}`
  (`./mvnw -pl andy-shopping -am package jib:dockerBuild`), Traefik leitet `/api/andy-shopping` (ohne Präfix) an Port 7094 weiter.
  Schritte siehe [README](../README.md).
- **Secrets:** `andy_db_password` (`spring.datasource.password`) und `kafka_andy_shopping_password` (`app.kafka.password`).
- **Kafka:** Benutzer `andy-shopping`; liest `andy_core_shopping_item`, `andy_project_project` (Kopie der Projekte), `andy_shopping_project_retry`, `andy_shopping_core_item_retry` und `andy_shopping_dlt`, schreibt
  `andy_shopping_*`. `kafka-init` legt die lesbaren Topics an, falls sie fehlen. Fehlen Rechte oder Topics beim Start,
  versucht der Consumer es alle 10 s erneut (`spring.kafka.listener.auth-exception-retry-interval`).

## Entwicklung

```bash
# aus dem Hauptverzeichnis des Repositorys
./mvnw -pl andy-shopping -am verify               # bauen, testen, Coverage prüfen
./mvnw -pl andy-shopping -am verify -Popenapi     # openapi.yaml und kafka-api.yaml neu erzeugen
./mvnw -pl andy-shopping -am package jib:dockerBuild
```

## Offen (_TODO_)

- Events werden nach dem Commit direkt gesendet: Ist Kafka in diesem Moment nicht erreichbar, geht das Event verloren
  (kein Outbox-Muster).

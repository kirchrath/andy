# andy-graph

Service für den **Graphen** (Port 7089, Produktion unter `/api/andy-graph`).
Konventionen, Tech-Stack und Betrieb stehen in [AGENTS.md](../AGENTS.md).

## Zweck

Stellt alle Daten als Graph dar: Aufgaben, Notizen, Termine, Warnungen, Rechnungen, Verträge, Einkaufsartikel und Projekte sind **Knoten**; **Tags** und **Tage**
verbinden sie als Hubs. Der Service liest nur Events und veröffentlicht nichts.

```
andy_task_task, andy_note_note, andy_appointment_appointment, andy_alert_alert, andy_invoice_invoice, andy_contract_contract, andy_shopping_item, andy_project_project (Kafka)
   ──► graph_node, graph_edge (Postgres) ──► GET /graph
```

## Datenmodell

| Knoten (`kind`) | ID | `label` | `active` (aktuell) | Datum (`day`) |
|---|---|---|---|---|
| `TASK` | ID der Aufgabe | Titel | offen | Fälligkeitstag, nur wenn gesetzt |
| `NOTE` | ID der Notiz | Titel | aktiv | Tag der Anlage |
| `APPOINTMENT` | ID des Termins | Titel | geplant (und noch nicht vorbei, `until`) | Beginntag |
| `ALERT` | ID der Warnung | Titel | offen oder bestätigt | Tag der Anlage |
| `INVOICE` | ID der Rechnung | Aussteller | offen | Fälligkeitstag (ohne Fälligkeit kein Tag) |
| `CONTRACT` | ID des Vertrags | Bezeichnung | aktiv | Tag der Kündigungsfrist (ohne Frist kein Tag) |
| `SHOPPING_ITEM` | ID des Artikels | Name | offen (Kategorie und Tags gibt es nicht) | Tag der Anlage; ein entfernter Artikel verschwindet aus dem Graphen |
| `PROJECT` | ID des Projekts | Name | aktiv | – |
| `TAG` | aus Bereich und Tag abgeleitet | Tag | – | – |
| `DAY` | aus Bereich und Datum abgeleitet | Datum (`yyyy-mm-dd`) | – | das Datum |

Kanten (`graph_edge`): `IN_PROJECT` (Element → Projekt), `HAS_TAG` (Element → Tag), `ON_DAY` (Element → Tag des Datums).
Tags und Tage sind **je Lebensbereich** eigene Knoten, es gibt keine Kanten über Bereiche hinweg. Der Tag eines Datums
richtet sich nach der Zeitzone `app.graph.time-zone` (Standard `Europe/Berlin`).

Jedes Event setzt den Knoten des Elements und ersetzt dessen Kanten; es zählt nur eine **neuere Version** (`element_version`).
Tag- und Tag-Knoten ohne Kanten werden gelöscht. Ein abgelehntes Projekt (`REJECTED`) wird entfernt; Kanten von Elementen
zu einem fehlenden Knoten werden nicht ausgeliefert.

Fehler werden je Topic über `andy_graph_<topic>_retry` wiederholt (Standard 10-mal, 10 s) und landen danach in `andy_graph_dlt`.
Die Event-DTOs werden aus den Kopien der `kafka-api.yaml` der Produzenten generiert
(`src/main/resources/kafka-api/andy-<service>.yaml`). Eine neue Consumer-Gruppe beginnt am Anfang der Topics und baut den Graphen
aus deren Historie neu auf.

## REST-API

Spezifikation: [openapi.yaml](openapi.yaml). Alle Endpunkte brauchen ein Bearer-Token (Keycloak).

| Methode | Pfad | Zweck |
|---|---|---|
| `GET` | `/graph` | Der Graph: `nodes`, `edges`, `truncated`, `matchingElements`, `shownElements` |

Parameter von `GET /graph`:

| Parameter | Bedeutung |
|---|---|
| `area` (mehrfach) | Lebensbereiche (leer: alle) |
| `kind` (mehrfach) | Arten, die gezeigt werden (leer: alle sieben); `TAG` und `DAY` blenden die Hubs ein, `PROJECT` auch Projekte, zu denen gezeigte Elemente gehören |
| `project` | nur Elemente dieses Projekts (und das Projekt) |
| `tag` | nur Elemente mit diesem Tag (in den gewählten Bereichen) |
| `from`, `to` | Zeitraum der Tage (`yyyy-mm-dd`); Elemente **ohne Datum bleiben erhalten** |
| `all` | `true`: auch erledigte, archivierte, abgesagte und vergangene Elemente; Standard `false` (nur aktuelle) |
| `limit` | höchstens so viele Knoten, 100–100.000, Standard 1000 (sonst `400`) |

Es werden die **zuletzt geänderten** Elemente samt ihrer Projekt-, Tag- und Tag-Knoten genommen, bis das Limit erreicht ist;
dann ist `truncated` gesetzt.

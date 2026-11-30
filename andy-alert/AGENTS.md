# andy-alert (Warnungen)

Besonderheiten dieses Services. Die gemeinsamen Regeln der Element-Services (Projection, `edited`, eigene Events, REST)
stehen in [../AGENTS.md](../AGENTS.md#element-services), die Java-Regeln in
[../docs/java-conventions.md](../docs/java-conventions.md), Betrieb und API in [README.md](README.md).

## Datenmodell

- **`andy-alert`:** `Alert` mit `title`, `message`, `severity`, `affectedSystem`, `status` (`OPEN`, `ACKNOWLEDGED`,
  `RESOLVED`), `acknowledgedDate`, `resolvedDate`, `source`, `sourceId`. **Ausnahme:** Inhalte sind nicht
  bearbeitbar, daher **kein `edited`**; neuere Core-Versionen überschreiben den Inhalt immer, der Status bleibt.
  Sortierung nach Schwere über eine zusätzliche Spalte `severity_rank` (Enums sind als Text gespeichert).

## Tags

Siehe [Tags](../AGENTS.md#tags): Tabelle `alert_tag` (`<Element>Tag`), `<Element>Tags` füllt die `@Transient`-Liste `tags` der Entität und
ersetzt sie; `?tag=` filtert die Liste, `GET /alerts/tags` liefert Vorschläge, `PUT /alerts/{id}/tags` setzt sie.

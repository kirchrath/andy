# andy-note (Notizen)

Besonderheiten dieses Services. Die gemeinsamen Regeln der Element-Services (Projection, `edited`, eigene Events, REST)
stehen in [../AGENTS.md](../AGENTS.md#element-services), die Java-Regeln in
[../docs/java-conventions.md](../docs/java-conventions.md), Betrieb und API in [README.md](README.md).

## Datenmodell

- **`andy-note`:** `Note` mit `title`, `summary`, `status` (`ACTIVE`, `ARCHIVED`), `archivedDate`, `source`,
  `sourceId` und `edited`.

## Tags

Siehe [Tags](../AGENTS.md#tags): Tabelle `note_tag` (`<Element>Tag`), `<Element>Tags` füllt die `@Transient`-Liste `tags` der Entität und
ersetzt sie; `?tag=` filtert die Liste, `GET /notes/tags` liefert Vorschläge.

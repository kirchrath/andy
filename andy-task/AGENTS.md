# andy-task (Aufgaben)

Besonderheiten dieses Services. Die gemeinsamen Regeln der Element-Services (Projection, `edited`, eigene Events, REST)
stehen in [../AGENTS.md](../AGENTS.md#element-services), die Java-Regeln in
[../docs/java-conventions.md](../docs/java-conventions.md), Betrieb und API in [README.md](README.md).

## Datenmodell

- **`andy-task`:** `Task` mit `title`, `description`, `dueDate`, `priority` (wie im Core-Event), `status`
  (`OPEN`, `DONE`), `completedDate`, `source`, `sourceId` und `edited`.

## Tags

Siehe [Tags](../AGENTS.md#tags): Tabelle `task_tag` (`<Element>Tag`), `<Element>Tags` füllt die `@Transient`-Liste `tags` der Entität und
ersetzt sie; `?tag=` filtert die Liste, `GET /tasks/tags` liefert Vorschläge.

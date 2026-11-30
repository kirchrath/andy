# andy-note (Notizen)

Besonderheiten dieses Services. Die gemeinsamen Regeln der Element-Services (Projection, `edited`, eigene Events, REST)
stehen in [../AGENTS.md](../AGENTS.md#element-services), die Java-Regeln in
[../docs/java-conventions.md](../docs/java-conventions.md), Betrieb und API in [README.md](README.md).

## Datenmodell

- **`andy-note`:** `Note` mit `title`, `summary`, `status` (`ACTIVE`, `ARCHIVED`), `archivedDate`, `source`,
  `sourceId` und `edited`.

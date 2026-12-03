# andy-contract (Verträge)

Besonderheiten dieses Services. Die gemeinsamen Regeln der Element-Services (Projection, `edited`, eigene Events, REST)
stehen in [../AGENTS.md](../AGENTS.md#element-services), die Java-Regeln in
[../docs/java-conventions.md](../docs/java-conventions.md), Betrieb und API in [README.md](README.md), der Plan in
[../FINANCE.md](../FINANCE.md).

## Datenmodell

- **`andy-contract`:** `Contract` mit `counterparty`, `title`, `startDate`, `endDate`, `cancellationDeadline`, `description`,
  `status` (`ACTIVE`, `CANCELLED`, `ENDED`), `cancelledDate`, `source`, `sourceId` und `edited`. Kündigen, Beenden und
  Wieder-Aktivieren zählen als Bearbeitung. Die Liste ist nach der Kündigungsfrist sortiert (ohne Frist zuletzt).

## Tags

Siehe [Tags](../AGENTS.md#tags): Tabelle `contract_tag` (`<Element>Tag`), `<Element>Tags` füllt die `@Transient`-Liste `tags` der Entität und
ersetzt sie; `?tag=` filtert die Liste, `GET /contracts/tags` liefert Vorschläge.

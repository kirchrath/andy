# andy-invoice (Rechnungen)

Besonderheiten dieses Services. Die gemeinsamen Regeln der Element-Services (Projection, `edited`, eigene Events, REST)
stehen in [../AGENTS.md](../AGENTS.md#element-services), die Java-Regeln in
[../docs/java-conventions.md](../docs/java-conventions.md), Betrieb und API in [README.md](README.md), der Plan in
[../FINANCE.md](../FINANCE.md).

## Datenmodell

- **`andy-invoice`:** `Invoice` mit `issuer`, `invoiceNumber`, `amount` (`BigDecimal`), `currency`, `description`, `dueDate`,
  `status` (`OPEN`, `PAID`, `CANCELLED`), `paidDate`, `source`, `sourceId` und `edited`. Bezahlen, Stornieren und Wieder-Öffnen
  zählen als Bearbeitung.

## Tags

Siehe [Tags](../AGENTS.md#tags): Tabelle `invoice_tag` (`<Element>Tag`), `<Element>Tags` füllt die `@Transient`-Liste `tags` der Entität und
ersetzt sie; `?tag=` filtert die Liste, `GET /invoices/tags` liefert Vorschläge.

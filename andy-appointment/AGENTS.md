# andy-appointment (Termine)

Besonderheiten dieses Services. Die gemeinsamen Regeln der Element-Services (Projection, `edited`, eigene Events, REST)
stehen in [../AGENTS.md](../AGENTS.md#element-services), die Java-Regeln in
[../docs/java-conventions.md](../docs/java-conventions.md), Betrieb und API in [README.md](README.md).

## Datenmodell

- **`andy-appointment`:** `Appointment` mit `title`, `start`, `end` (optional, nicht vor `start`), `allDay`,
  `location`, `description`, `status` (`SCHEDULED`, `CANCELLED`), `cancelledDate`, `source`, `sourceId` und `edited`.
  Ganztägige Termine beginnen um 00:00 Ortszeit, `end` ist der letzte Tag. Eine zusätzliche Spalte `effective_end`
  (Ende, ohne Ende der Beginn, ganztägig das Ende des letzten Tages) trennt kommende von vergangenen Terminen
  (laufende zählen als kommend) und dient der Abfrage eines Zeitraums (`GET /appointments/range`).

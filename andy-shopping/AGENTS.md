# andy-shopping (Einkaufsliste)

Besonderheiten dieses Services. Die gemeinsamen Regeln der Element-Services (Projection, `edited`, eigene Events, REST)
stehen in [../AGENTS.md](../AGENTS.md#element-services), die Java-Regeln in
[../docs/java-conventions.md](../docs/java-conventions.md), Betrieb und API in [README.md](README.md), der Plan in
[../SHOPPING.md](../SHOPPING.md).

## Datenmodell

- **`ShoppingItem`:** `name`, `quantity` (`BigDecimal`, optional), `unit`, `category` (freier Text), `note`,
  `status` (`OPEN`, `BOUGHT`, `REMOVED`), `boughtDate`, `source` (`CORE`, `MANUAL`), `sourceId` und `edited`.
  Eine Liste je Lebensbereich, kein Listenobjekt.
- **Keine Tags, keine Herkunft** (`origin`) – bewusst nicht, anders als die übrigen Element-Services.
- **Entfernen statt Löschen:** „Entfernen“ setzt `REMOVED` und veröffentlicht den Stand, damit Graph und „Fragen an Andy“ den
  Artikel nicht stehen lassen; die Liste blendet `REMOVED` aus.
- **Zusammenführen:** Ein Core-Event für einen Artikel, der offen auf der Liste steht (gleicher Bereich, gleicher Name und
  gleiche Einheit ohne Groß-/Kleinschreibung), legt nichts Neues an, sondern addiert die Menge (fehlende Menge zählt als nichts).
  Die Projection merkt sich das Core-Event trotzdem; spätere Versionen eines zusammengeführten Core-Artikels werden ignoriert.
  Manuell angelegte Artikel werden nicht zusammengeführt.

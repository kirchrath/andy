# andy-ask (Fragen an Andy)

Besonderheiten dieses Services; Plan und Entscheidungen stehen in [../ASK.md](../ASK.md), Betrieb in [README.md](README.md),
Java-Regeln in [../docs/java-conventions.md](../docs/java-conventions.md).

- **Nur lesen:** der Service konsumiert die Events der Element-Services und von `andy-project` und veröffentlicht nichts. Er
  schreibt auch nie in die Elemente; Vorschläge der KI führt das Frontend mit dem Login des Nutzers über die REST-Endpunkte der
  Element-Services aus.
- **Lesemodell:** Tabelle `ask_element`, eine Zeile je Aufgabe, Notiz, Termin, Warnung und Projekt (`AskElement`), gesetzt von den
  Events (`AskProjectionDomainService`); es zählt nur eine neuere Version. Wie in `andy-graph` baut eine neue Consumer-Gruppe das
  Modell aus der Historie neu auf.
- **Bereiche trennen:** jede Frage gilt für genau einen Lebensbereich; Abfragen und KI-Anbieter sind fest auf diesen Bereich
  gesetzt (die KI kann ihn nicht wählen).

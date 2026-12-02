# Einkauf & Haushalt (Plan und Entscheidungen)

> Wird **nur bei Fragen zu diesem Thema** gelesen. Entscheidungen per Interview geklärt; der Stand steht unten.

## Entscheidungen

| Thema | Entscheidung |
|---|---|
| **Umfang dieser Runde** | **Einkaufsliste.** Haushaltsaufgaben, Vorräte und Garantien gehören nicht dazu. |
| **Service** | **`andy-shopping`** nach dem Muster der Element-Services: eigenes Schema, Port **7094**, Image, Topics `andy_core_shopping_item` (Eingang) und `andy_shopping_item` (Ausgang), Seite `/shopping`. Typ in `andy-core`: **`SHOPPING_ITEM`**. |
| **Struktur** | **Eine einzige Liste** je Lebensbereich; kein Listenobjekt, nur Artikel. |
| **Artikel** | Name (Pflicht), Menge (Dezimalzahl, optional), Einheit (freier Text, optional), Kategorie (freier Text mit Vorschlägen aus den bisherigen Kategorien), Notiz. Alle Felder per `PUT` änderbar (zählt als Bearbeitung, `edited`). |
| **Status** | `OPEN`, `BOUGHT` (`boughtDate`). Abhaken markiert als gekauft; gekaufte bleiben sichtbar, bis „Gekaufte entfernen“ sie löscht; wieder öffnen möglich. |
| **Lebensbereich, Projekt** | Wie bei den anderen Elementen (Bereich unveränderlich, Projekt optional). **Keine Tags, keine Herkunftsanzeige.** |
| **Erfassung** | Aus der Schnelleingabe per KI **und** manuell im Bereich (Artikel direkt hinzufügen). Die KI erkennt aus Eingaben, auch aus Rezepten und Mails, **mehrere Artikel auf einmal**. |
| **Duplikate** | Ist ein Artikel mit gleichem Namen (ohne Groß-/Kleinschreibung) und gleicher Einheit im selben Bereich noch **offen**, wird kein neuer angelegt, sondern die Menge des vorhandenen **erhöht**. |
| **Oberfläche** | Eine Seite „Einkauf & Haushalt“ (ersetzt den Platzhalter): Liste gruppiert nach Kategorie, Abhaken per Klick, Artikel direkt hinzufügen, Detailseite zum Bearbeiten. **Keine Benachrichtigung.** |
| **Integration** | **Graph** (Knotenart Artikel) und **Fragen an Andy** (Daten lesen, Vorschläge). |
| **Vorgehen** | Ein neuer Branch (auf dem Branch von „Finanzen & Verträge“, PR #55), ein Draft-PR, der nach jeder Stufe erweitert wird. |

## Stand

Alle fünf Stufen sind umgesetzt (siehe PR). Offen: Ende-zu-Ende-Tests laufen nur in der CI-Umgebung mit Docker (`e2e/tests/shopping.spec.ts`), nicht lokal geprüft.

## Stufen

1. `andy-core`: Typ `SHOPPING_ITEM` (Erkennung mehrerer Artikel, Event, Projektion); Plan und Entscheidungen.
2. **`andy-shopping`** (Service, Duplikat-Zusammenführung, Tests, Stack, E2E-Umgebung).
3. Frontend: Seite „Einkauf & Haushalt“ (Liste nach Kategorie, Hinzufügen, Detail).
4. Graph: Knotenart Artikel.
5. Fragen an Andy: Daten und Vorschläge.

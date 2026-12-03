# Finanzen & Verträge (Plan und Entscheidungen)

> Wird **nur bei Fragen zu diesem Thema** gelesen. Entscheidungen per Interview geklärt; der Stand steht unten.

## Entscheidungen

| Thema | Entscheidung |
|---|---|
| **Services** | Zwei Services nach dem Muster der Element-Services: **`andy-invoice`** (Rechnungen) und **`andy-contract`** (Verträge); je eigenes Schema, Port, Image, Topics `andy_invoice_invoice` und `andy_contract_contract`. |
| **Rechnung** | Felder wie im Core-Event: Aussteller, Rechnungsnummer, Betrag (Dezimalzahl), Währung (ISO 4217), Fälligkeit, Beschreibung. Status `OPEN`, `PAID`, `CANCELLED` (`paidDate`); bezahlen, stornieren, wieder öffnen. Alle Felder per `PUT` änderbar (zählt als Bearbeitung, `edited`). Tags, Projekt, Herkunft, Lebensbereich wie bei den anderen Elementen. Fälligkeit im Kalender/als Erinnerung; Überfälliges hervorgehoben. |
| **Vertrag** | Felder wie im Core-Event: Vertragspartner, Titel, Beginn, Ende, Kündigungsfrist, Beschreibung. Status `ACTIVE`, `CANCELLED`, `ENDED`; kündigen, beenden, wieder aktivieren. Alle Felder per `PUT` änderbar. Tags, Projekt, Herkunft, Lebensbereich. Bald ablaufende Kündigungsfristen hervorgehoben und als Benachrichtigung gemeldet. |
| **Oberfläche** | Eine Seite **„Finanzen & Verträge“** (ersetzt den Platzhalter) mit zwei Reitern **Rechnungen** und **Verträge**, je Liste und Detailseite. |
| **Graph** | Neue Knotenarten Rechnung und Vertrag. |
| **Fragen an Andy** | **Noch nicht** (später). |
| **Vorgehen** | Ein Branch (auf dem Branch von „Fragen an Andy“, PR #54), ein Draft-PR, der nach jeder Stufe erweitert wird. |

## Stufen

1. `andy-core`: Tags für Rechnungen und Verträge; **`andy-invoice`** (Service, Tests, Stack, E2E-Umgebung).
2. Frontend: Seite „Finanzen & Verträge“, Reiter Rechnungen (Liste, Detail, Erinnerung).
3. **`andy-contract`** (Service, Tests, Stack, E2E-Umgebung).
4. Frontend: Reiter Verträge, Erinnerung an Kündigungsfristen.
5. Graph: Knotenarten Rechnung und Vertrag.

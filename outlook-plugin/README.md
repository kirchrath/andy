# outlook-plugin

Chrome-Erweiterung (Manifest V3) für **Outlook im Web** (`outlook.office.com`, `outlook.office365.com`, `outlook.cloud.microsoft`): Der Button
**„An Andy“** unten rechts schreibt die geöffnete E-Mail als Textdatei in ein Verzeichnis dieses Rechners. `andy-mail`
nimmt sie dort ab ([Format und Ablauf](../andy-mail/README.md#verzeichnis-outlook-plugin)).

```
Outlook im Web ──► Button „An Andy“ ──► <Datum>-<Zeit>-<Hash>.txt im Verzeichnis ──► andy-mail ──► andy-core
```

Das Plugin liest nur, was Outlook im Browser **anzeigt**. Es nutzt nie die Anmeldung von Outlook, ruft kein Netz auf und
braucht außer dem Zugriff auf die beiden Outlook-Adressen keine Berechtigungen.

## Einrichten

```bash
cd outlook-plugin
npm ci
npm run build          # erzeugt dist/ (content.js und manifest.json)
```

1. In Chrome `chrome://extensions` öffnen, **Entwicklermodus** einschalten, **Entpackte Erweiterung laden** und `dist/`
   wählen.
2. In Outlook im Web eine E-Mail öffnen und **An Andy** klicken. Beim ersten Mal fragt Chrome nach dem Verzeichnis:
   dasselbe, das `setup.sh` als Outlook-Verzeichnis (`ANDY_OUTLOOK_DIR`, Standard `~/andy-inbox/outlook`) angelegt hat.
   Chrome merkt es sich; nach einem Neustart fragt es einmal nach der Erlaubnis (Klick auf den Button).
3. Nach dem Klick steht auf dem Button kurz „An Andy gesendet“. Spätestens nach einer Minute erscheint die E-Mail unter
   „Letzte Eingaben“.

Andy läuft dafür auf **demselben Rechner** wie Chrome (Docker Desktop); das Verzeichnis wird in den Container
eingebunden.

## Neue Mails automatisch abholen

Über dem Button steht der Schalter **„Auto: aus“**. Ein Klick schaltet das automatische Abholen ein („Auto: an“, der Zustand
bleibt im Browser erhalten):

- Beim Einschalten gelten die **bereits ungelesenen** Mails der Liste als bekannt; abgeholt wird nur, was danach eintrifft
  (oder bei geschlossenem Tab eintraf und beim nächsten Öffnen noch ungelesen ist).
- Das Plugin beobachtet die Liste des Posteingangs und prüft zusätzlich jede Minute. Neue ungelesene Mails öffnet es
  **nacheinander** (älteste zuerst), liest sie wie der Button, sendet sie und öffnet danach wieder die Mail, die vorher
  geöffnet war. Outlook zeigt die Mails dadurch je nach Einstellung als gelesen an.
- Es arbeitet **nur bei geöffnetem Outlook-Tab** und nicht, solange du in einem Eingabefeld tippst (z. B. eine Antwort).
- Das Plugin kann die Verzeichnisfreigabe nicht selbst erfragen: Nach einem Browser-Neustart steht auf dem Schalter
  „Auto: „An Andy“ klicken“, bis du einmal den Button „An Andy“ geklickt und die Freigabe bestätigt hast.
- Jede gesendete Mail wird (bis 500 Stück) gemerkt; eine Mail, die sich nicht öffnen lässt, wird nach drei Versuchen
  aufgegeben. Doppelte Dateien erkennt `andy-mail` ohnehin am Inhalt.

> Auch die **Fundstellen der Liste** (`list`, `listItem`, `unread`, `selected` in [`src/selectors.ts`](src/selectors.ts)) sind
> nicht gegen ein echtes Konto geprüft. Findet das Plugin keine neuen Mails, dort anpassen.

## Was es liest

Absender, Empfänger, Betreff, Text und Anhangsnamen aus dem Lesebereich; das Datum nur, wenn Outlook es
maschinenlesbar (`<time datetime>` mit Zeitzone) anzeigt, sonst gilt der Zeitpunkt der Abnahme. Eine `Message-Id` zeigt
Outlook im Web nicht an: dieselbe E-Mail zweimal zu senden ergibt trotzdem nur eine, solange der Inhalt gleich ist
(die ID entsteht aus dem Dateiinhalt) – das Datum im Dateinamen gehört nicht dazu.

> **Die Fundstellen im Outlook-Aufbau sind nicht gegen ein echtes Konto geprüft.** Outlook ändert sein Markup ohne
> Ankündigung. Alle Selektoren stehen in [`src/selectors.ts`](src/selectors.ts) (je Teil mehrere Kandidaten, deutsch und
> englisch). Findet das Plugin nichts („Keine geöffnete E-Mail gefunden“), dort anpassen und mit dem Test in
> `src/extract.test.ts` absichern.

## Entwicklung

Node 24 (`.nvmrc`).

```bash
npm run lint           # ESLint (strict) und Prettier
npm run coverage       # Vitest mit 100 % Abdeckung (ohne src/content.ts, der nur verdrahtet)
npm run build
```

| Datei                                    | Aufgabe                                                        |
| ---------------------------------------- | -------------------------------------------------------------- |
| `src/content.ts`                         | Verdrahtung im Browser (Button, Verzeichnisauswahl, IndexedDB) |
| `src/button.ts`                          | Button und Rückmeldung                                         |
| `src/send.ts`                            | Ablauf: lesen, Verzeichnis sichern, schreiben                  |
| `src/extract.ts`, `src/selectors.ts`     | E-Mail aus der Seite lesen                                     |
| `src/mail.ts`                            | Dateiformat und Dateiname                                      |
| `src/directory.ts`, `src/handleStore.ts` | File System Access und gemerktes Verzeichnis                   |
| `src/autoPickup.ts`                      | Automatisches Abholen (Beobachten, Öffnen, Senden)             |
| `src/inbox.ts`, `src/settings.ts`        | Liste des Posteingangs lesen; Schalter und gesendete Mails     |

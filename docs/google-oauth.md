# Google-Anbindung einrichten

Jeder Mandant trägt seine **eigene OAuth-App** bei Google ein (Einstellungen, OAuth). Der Betreiber stellt nur die Adresse des Rückrufs bereit
(`app.oauth.redirect-url`, im Stack aus `ANDY_DOMAIN`). Diese Schritte gelten für Gmail, Google Kalender und Google Aufgaben.

1. **Projekt anlegen** in der [Google Cloud Console](https://console.cloud.google.com/) (oder ein vorhandenes nutzen).
2. **APIs aktivieren** (APIs & Dienste, Bibliothek): *Google Calendar API* für Kalender-Quellen und -Ziele, *Google Tasks API* für Aufgaben. Ohne sie
   antwortet Google mit **403** („Verbindung fehlgeschlagen“); Andy zeigt dazu den Grund, den Google nennt (z. B. „… API has not been used in project …“). Für Gmail (IMAP mit OAuth) ist keine API nötig.
3. **OAuth-Zustimmungsbildschirm:** Typ *Extern*, App-Name, Support-Adresse. Scopes: `https://mail.google.com/`, `…/auth/calendar.readonly`,
   `…/auth/calendar.events`, `…/auth/tasks.readonly`, `…/auth/tasks`.
4. **Veröffentlichungsstatus „In Produktion“ setzen.** Im Status *Test* laufen Refresh-Tokens nach **7 Tagen** ab, und Andy meldet dann ständig
   „Erneut verbinden“. Ohne Verifizierung zeigt Google beim Verbinden eine Warnung („Nicht bestätigte App“, *Erweitert*, *Weiter*) und erlaubt höchstens
   100 Benutzer; für Familie und Freunde reicht das. Die Verifizierung (nötig für mehr Benutzer) braucht Datenschutzerklärung und eine geprüfte Domain.
5. **OAuth-Client-ID** anlegen (Anmeldedaten, Typ *Webanwendung*). **Autorisierte Weiterleitungs-URI:** `https://<Domain>/api/andy/oauth/callback`
   (genau diese Adresse, mit der Domain aus `ANDY_DOMAIN`). Client-ID und Client-Secret in Andy unter Einstellungen, OAuth, Google eintragen.
6. Quelle oder Ziel in Andy anlegen und **Verbinden** wählen; bei der Warnung aus Schritt 4 *Erweitert*, *Weiter zu <App>*.

Die Domain im Rückruf muss von außen erreichbar sein (Browser des Benutzers); sie läuft über denselben Tunnel wie Andy (siehe `swarm/AGENTS.md`).

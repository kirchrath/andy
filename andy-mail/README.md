# andy-mail

Quelle **E-Mail** (Port 7086, Produktion unter `/api/andy-mail`).
Konventionen, Tech-Stack und Betrieb stehen in [AGENTS.md](../AGENTS.md).

## Zweck

`andy-mail` holt neue E-Mails der konfigurierten Postfächer per **IMAP** ab und gibt sie an `andy-core` weiter:

```
IMAP-Postfächer ──► Mailbox (Abrufstand) ──► Email ──► andy_mail_email (Kafka) ──► andy-core (Analyse)
```

1. Der `MailScheduler` fragt alle Konten im Abstand `app.mail.poll-interval` (Standard 1 Minute) ab, immer per TLS
   (`imaps`) und nur lesend; das Postfach wird nicht verändert (keine „gelesen“-Markierung).
2. Je Konto merkt sich eine `Mailbox` UIDVALIDITY und die höchste bekannte UID. Der **erste Abruf** eines Kontos
   merkt sich nur den aktuellen Stand: **ältere E-Mails werden nie nachgeholt**. Ändert sich die UIDVALIDITY, beginnt
   der Abruf ebenso neu ab dem aktuellen Stand (mit Log-Warnung).
3. Jede neue E-Mail wird als `Email` gespeichert und **nach dem Commit** als `EmailEventDto` auf `andy_mail_email`
   veröffentlicht (Key = ID der E-Mail).
4. Fehler (z. B. falsches Passwort, Server nicht erreichbar) stehen am Postfach: `status = FAILED`, Anzahl `failures`
   und `lastError`; der nächste erfolgreiche Abruf setzt `OK`.

Keine eigenen REST-Endpunkte und kein Push; die E-Mails erscheinen über `andy-core` in „Letzte Eingaben“.

## E-Mail

| Feld | Inhalt |
|---|---|
| `account`, `address` | Name des Kontos in der Konfiguration und seine Adresse |
| `messageId`, `from`, `to`, `subject`, `sentDate` | Kopf der E-Mail (`from`/`to` als „Name <adresse>“; `to` mit allen Empfängern) |
| `receivedDate` | Eingang im Postfach (IMAP-INTERNALDATE) |
| `text` | Text der E-Mail: der erste `text/plain`-Teil, sonst der erste `text/html`-Teil, mit **jsoup** in Text umgewandelt; gekürzt auf `app.mail.max-text-length` (Standard 10.000), dann `textTruncated = true` |
| `attachments` | Name, Typ und Größe der Anhänge, **ohne Inhalt** |

Veröffentlichte Events: [kafka-api.yaml](kafka-api.yaml) (Kopie für `andy-core` unter
`../andy-core/src/main/resources/kafka-api/andy-mail.yaml`).

## Konten

Konten stehen unter `app.mail.accounts.<name>` mit `username` (Adresse), `password` (App-Passwort), `area`
(Lebensbereich aller E-Mails des Kontos: `PERSONAL` oder `WORK`, **Pflicht** – ohne startet `andy-mail` nicht) und
optional `host`, `port` und `folder`; ohne diese gelten `app.mail.defaults` (`imap.gmail.com`, `993`, `INBOX`). So kommen auch
andere Anbieter mit IMAP ohne Codeänderung dazu.

```yaml
app:
  mail:
    accounts:
      privat:
        username: vorname.nachname@gmail.com
        password: abcd efgh ijkl mnop
        area: PERSONAL
      verein:
        username: kasse@verein.example
        password: <app-passwort>
        area: WORK
        host: imap.example.net
```

- **Produktion:** Die Datei ist das Docker Secret `mail_accounts_v<n>` (Auswahl über `ANDY_MAIL_ACCOUNTS_VERSION`),
  eingebunden als `/run/secrets/mail-accounts.yml` und per `spring.config.import` geladen. Ein neues oder geändertes
  Konto: neue Version anlegen, Variable erhöhen, neu deployen; alte Version danach mit `docker secret rm` entfernen.

  ```bash
  docker secret create mail_accounts_v2 mail-accounts.yml && rm mail-accounts.yml
  export ANDY_MAIL_ACCOUNTS_VERSION=2
  ```

- **Lokal:** `andy-mail/mail-accounts.yml` (steht in `.gitignore`, nie einchecken).

### Gmail: App-Passwort einrichten

1. Im Google-Konto die **Bestätigung in zwei Schritten** einschalten.
2. Unter <https://myaccount.google.com/apppasswords> ein App-Passwort für „Andy“ erzeugen und als `password`
   eintragen. IMAP ist bei privaten Gmail-Konten immer aktiv.
3. Bei Google-Workspace-Konten muss der Admin App-Passwörter erlauben; mit dem Advanced-Protection-Programm gibt es
   keine App-Passwörter.

Outlook.com bzw. Microsoft 365 erlauben kein IMAP mit Passwort mehr (nur OAuth mit App-Registrierung); sie kommen
über das Verzeichnis (nächster Abschnitt) und das [Outlook-Plugin](../outlook-plugin/README.md) an.

## Verzeichnis (Outlook-Plugin)

Neben IMAP nimmt `andy-mail` E-Mails ab, die als Textdateien in einem Verzeichnis liegen. Das Chrome-Plugin
schreibt sie dort hinein; jede andere Quelle kann dasselbe Format nutzen. Verzeichnisse stehen unter
`app.mail.directories.<name>` (der Name darf kein Konto sein) mit `path`, `area` (Pflicht wie bei Konten) und
optional `stable-after` (Standard `5s`: Dateien, die jünger sind, werden noch geschrieben und warten).

```yaml
app:
  mail:
    directories:
      outlook:
        path: /inbox/outlook
        area: WORK
```

Im Stack ist das Verzeichnis `outlook` immer eingerichtet: `ANDY_OUTLOOK_DIR` (Verzeichnis des Rechners, `setup.sh`
fragt danach) wird nach `/inbox/outlook` eingebunden, `ANDY_OUTLOOK_AREA` (Standard `WORK`) ist der Lebensbereich.

Je Abruf (wie bei den Konten jede Minute) wird jede `*.txt`-Datei, die sich seit `stable-after` nicht geändert hat,
der Reihe nach gelesen und als `Email` gespeichert (Konto = Name des Verzeichnisses), nach dem Commit auf
`andy_mail_email` veröffentlicht und dann **gelöscht**. Andere Dateien (z. B. `*.crswap` des Browsers) bleiben
unberührt.

- **Doppelte:** Die ID der E-Mail ist fest aus Name und `Message-Id` abgeleitet, ohne `Message-Id` aus dem ganzen
  Dateiinhalt. Dieselbe E-Mail zweimal abzulegen ergibt eine E-Mail; die zweite Datei wird nur gelöscht.
- **Kaputte Dateien** (Fehler im Kopf, unlesbares Datum) bleiben liegen und werden mit Warnung geloggt; die anderen
  Dateien werden trotzdem abgenommen. Nach dem Korrigieren der Datei wird sie beim nächsten Abruf übernommen.
- **Verzeichnis nicht lesbar:** Das steht wie bei Konten am Postfach (`status = FAILED`, `lastError`).

### Dateiformat

UTF-8; Kopfzeilen `Name: Wert` (Namen ohne Beachtung der Groß-/Kleinschreibung), eine Leerzeile, dann der Text.

```text
Message-Id: <abc123@outlook.example>
From: Max Muster <max@example.com>
To: Andy <andy@example.com>
To: kollegin@example.com
Subject: Rechnung 4711
Date: 2026-11-28T09:30:00+01:00
Attachment: rechnung.pdf

Bitte bis Freitag überweisen.
```

| Kopfzeile | Bedeutung |
|---|---|
| `Message-Id` | optional; macht die ID fest (siehe Doppelte) |
| `From` | optional; „Name <adresse>“ oder Adresse |
| `To` | optional, **je Empfänger eine Zeile** (Namen können Kommas enthalten) |
| `Subject` | optional |
| `Date` | optional; ISO-8601 **mit Offset**; fehlt es, ist `sentDate` leer und `receivedDate` der Zeitpunkt der Abnahme |
| `Attachment` | optional, je Anhang eine Zeile mit dem Namen (ohne Inhalt, Typ `application/octet-stream`) |

Unbekannte Kopfzeilen werden ignoriert. Der Text wird auf `app.mail.max-text-length` gekürzt. Eine Zeile im Kopf ohne
Doppelpunkt macht die Datei kaputt.

## Lokale Ausgabe: Einstellungen und abgelegte Dateien

Nur bei `andy.mode=local` (siehe [LOCAL.md](../LOCAL.md)):

- **Einstellungen** (`/settings/mail`): IMAP-Konten (mit Verbindungstest) und Eingangsordner legt der Benutzer in der Oberfläche an;
  sie liegen in `mail_account_setting` und `mail_directory_setting`. Passwörter liegen nur im Speicher (`PUT /settings/secrets/{name}`,
  die Hülle übergibt sie aus dem Schlüsselbund). Das OpenAPI-File ([openapi.yaml](openapi.yaml)) beschreibt diese Endpunkte.
- **E-Mail-Dateien ablegen** (`POST /emails/files`, `multipart/form-data`, Feld `files`, Query `area`): `.eml` (MIME, Jakarta Mail)
  und `.msg` (Outlook, Apache POI HSMF) werden eingelesen und wie abgeholte Mails behandelt (gespeichert, als Event veröffentlicht,
  Herkunft Mail). Die Mail bekommt den Lebensbereich der Ablage; dieselbe Mail (Message-Id, sonst Inhalt) wird nur einmal
  übernommen. Antwort: `imported`, `alreadyKnown`, `failed` (Namen nicht lesbarer Dateien). Grenzen: 10 MB je Datei, 50 MB je Ablage
  (`spring.servlet.multipart`). Bei `.msg` kommen Absendername, Empfänger, Anhänge, Text (sonst HTML) und aus den Transport-Headern
  Message-Id und Datum; fehlen sie, gilt der Zeitpunkt der Ablage. Der Zustand liegt in einer Mailbox `dropped files`.

## Betrieb

- **Stack:** [`swarm/andy-mail.yml`](../swarm/andy-mail.yml), Image `andy-mail:${ANDY_MAIL_VERSION}`.
- **Verzeichnis:** `ANDY_OUTLOOK_DIR` wird nach `/inbox/outlook` eingebunden (siehe Abschnitt Verzeichnis); der Container
  braucht Schreibrechte, um abgenommene Dateien zu löschen.
- **Secrets:** `andy_db_password` (`spring.datasource.password`), `kafka_andy_mail_password` (`app.kafka.password`),
  `mail_accounts_v<n>` (Konten).
- **Kafka:** Benutzer `andy-mail`; schreibt `andy_mail_*`, liest nichts.
- **Netz:** braucht ausgehende Verbindungen zu den IMAP-Servern (Port 993).

## Entwicklung

```bash
# aus dem Hauptverzeichnis des Repositorys
./mvnw -pl andy-mail -am verify               # bauen, testen (GreenMail per Testcontainers), Coverage prüfen
./mvnw -pl andy-mail -am verify -Popenapi     # openapi.yaml und kafka-api.yaml (samt Kopie für andy-core) neu erzeugen
./mvnw -pl andy-mail -am package jib:dockerBuild
```

# Betrieb (`swarm/`)

Andy läuft im **Heimnetz** als **Docker Stack**. Diese Datei beschreibt Stack-Dateien, Secrets, Kafka-Sicherheit,
Keycloak und Zertifikate. Allgemeine Arbeitsregeln stehen in [../AGENTS.md](../AGENTS.md).

| Thema | Entscheidung |
|---|---|
| Orchestrierung | Docker Stack (Swarm), **ein Knoten** oder **drei**, von denen einer ausfallen darf (Abschnitt [Drei Knoten](#drei-knoten)); `setup.sh` fragt danach |
| Architektur | nur **`linux/amd64`** |
| Container-Registry | Standard **keine**, Images werden lokal gebaut; optional **ghcr.io** für Release-Images (Abschnitt Release-Images) |
| Reverse Proxy | **Traefik** im Stack (Routing über Service-Labels; `/api/<backend-name>` an das jeweilige Backend **mit StripPrefix**, alles andere ans Frontend) |
| Domain | Variable **`ANDY_DOMAIN`** (`setup.sh` fragt sie ab, gespeichert in `.andy-setup.env`), Standard **`andy.internal`** (nur im Heimnetz); der Betreiber läuft unter `admin.<Domain>` |
| Namensauflösung | vorerst über die **hosts-Datei** der einzelnen Geräte |
| HTTPS | eigene CA mit **step-ca** im Stack; Traefik bezieht und erneuert Zertifikate per **ACME** von step-ca (auf drei Knoten ein Zertifikat für ein Jahr) |
| Identity Provider | **Keycloak** läuft im Andy-Stack |
| Datenbank | **eine PostgreSQL-Instanz** (auf drei Knoten eine aktive mit zwei Kopien); getrennte Datenbanken für Andy und Keycloak; in der Andy-Datenbank **ein Schema pro Backend** |

Dienste im Stack: Traefik, step-ca, Frontend (nginx), alle Backends (Jib-Images), Keycloak, PostgreSQL, Kafka.

- **Stack-Dateien** liegen unter `swarm/`. Ein Stack `andy`, mehrere Dateien:
  `swarm/step-ca.yml` (step-ca, startet zuerst), `swarm/infrastructure.yml` (Traefik, Keycloak; auf drei Knoten zusätzlich `swarm/infrastructure-cluster.yml`), `swarm/postgres.yml` (PostgreSQL; auf drei Knoten
  `swarm/postgres-cluster.yml`, Abschnitt Drei Knoten), `swarm/kafka.yml` (Kafka; auf drei Knoten `swarm/kafka-cluster.yml`), `swarm/kafka-init.yml` (Benutzer, ACLs, Topics),
  `swarm/andy.yml` (Service `andy`, Version 1), `swarm/frontend.yml` (Frontend), `swarm/andy-admin.yml` und
  `swarm/admin-frontend.yml` (Betreiber), weitere Services je eine Datei `swarm/<service>.yml`. Die Stack-Dateien der
  Version-0-Services sind entfernt.
  Deploy gemeinsam: `docker stack deploy --prune -c swarm/step-ca.yml -c swarm/infrastructure.yml -c swarm/postgres.yml -c swarm/kafka.yml -c swarm/kafka-init.yml -c swarm/andy.yml -c swarm/frontend.yml -c swarm/andy-admin.yml -c swarm/admin-frontend.yml andy`
  (Pflichtvariablen siehe [README](../README.md)).
  step-ca steht in einer eigenen Datei, weil Kafka (und auf drei Knoten Traefik) ein Zertifikat davon braucht, bevor es starten kann.
- **Image-Versionen** sind **exakt gepinnt** (aktuell Traefik `v3.7.19`, step-ca `0.30.2`, PostgreSQL `18.7`,
  Keycloak `26.8.2`, Kafka `apache/kafka:4.4.0`). Updates nur bewusst per Commit.
- **Secrets** sind **externe Docker Secrets** (`docker secret create` auf dem Server).
  Backends lesen sie per **`spring.config.import=optional:configtree:/run/secrets/`** (Profil `prod`); das Secret
  wird dazu mit dem **Property-Namen als Ziel** eingebunden (z. B. `target: spring.datasource.password`).
- **Eigene Images** (Backends und Frontend) werden im Stack über eine Versions-Variable referenziert
  (z. B. `andy:${ANDY_VERSION}`, `andy-frontend:${ANDY_FRONTEND_VERSION}`), nie über `latest`.
  Pflichtvariablen als `${VAR:?Meldung}` – die Meldung **ohne Bindestrich**, sonst liest Docker ihn als
  Standardwert-Operator. Mit `docker stack config -c …` prüfen.
- Die Infrastruktur-Datei dient **auch der lokalen Entwicklung**; PostgreSQL (7432) und Keycloak (7080) sind
  daher auch auf dem Server veröffentlicht. Die Keycloak-URL (Issuer) ist über `ANDY_KEYCLOAK_URL` umschaltbar – **nur** für den Vite-Dev-Server auf
  `http://localhost:7080/auth`; mit dem Frontend-Image im Stack (auch lokal unter `andy.internal`) bleibt sie auf dem
  Standard, sonst schlägt die Anmeldung nach dem Login fehl (Issuer passt nicht).
- **Kafka** (`apache/kafka`, KRaft-Modus, ein Knoten) läuft in `swarm/kafka.yml`, ist wie PostgreSQL und
  Keycloak auch auf dem Server unter **7094** veröffentlicht (lokale Entwicklung) und speichert seine Daten im
  Volume `kafka-data`. Backends im Stack nutzen `kafka:9094`; die für externe Clients mitgeteilte Adresse ist über
  `ANDY_KAFKA_HOST` umschaltbar (Standard `localhost:7094`, auf dem Server z. B. `andy.internal:7094`).
- **Kafka-Sicherheit:** **immer TLS** und **SASL/SCRAM-SHA-512** (auch lokal); nur der Controller-Listener lauscht
  ohne TLS auf `localhost` im Container (auf drei Knoten mit TLS und Client-Zertifikat, siehe [Drei Knoten](#drei-knoten)).
  - Zertifikat von step-ca, **1 Jahr** gültig, über einen eigenen Provisioner `kafka`; erzeugt per
    `swarm/kafka/create-certificate.sh <n>` als **versionierte Secrets** `kafka_keystore_v<n>` /
    `kafka_keystore_password_v<n>`, ausgewählt über `ANDY_KAFKA_CERT_VERSION`. Das zugehörige Wurzelzertifikat wird zur
    **Docker-Config** `andy_root_ca_v<n>`, damit Kafka und die Backends es auf jedem Knoten haben (nicht aus dem Volume von step-ca).
  - **Ein Kafka-Benutzer je Service** (Name = Service-Name, Passwort-Secret `kafka_<service mit _>_password`, z. B. `kafka_andy_password`),
    Superuser `admin` (`kafka_admin_password`).
  - **ACLs je Service:** schreiben (inkl. automatischer Topic-Anlage beim ersten Schreiben) nur auf Topics mit dem
    eigenen Präfix `andy_<service ohne andy->_`; lesen nur **ausdrücklich freigegebene** Topics (inkl. eigenem
    Retry-Topic und DLT, deren Listener ebenfalls lesen); Consumer-Gruppe = Service-Name.
    **Sonderfall `andy`:** Schreibrechte auf alle Topics `andy_*`, Leserechte auf alle Topics `andy_*` (ein Eintrag mit
    `*` in `ANDY_KAFKA_SERVICES` wird als Präfix-ACL gesetzt) und Consumer-Gruppen mit Präfix `andy` (die Module von `andy`
    bilden ihre Gruppen selbst).
  - Fremde Topics darf ein Leser nicht anlegen. Damit ein Consumer auch vor dem ersten Event des Erzeugers startet,
    legt **`kafka-init` alle lesbaren Topics** an (`--if-not-exists`). Consumer setzen zusätzlich
    `spring.kafka.listener.auth-exception-retry-interval` (z. B. `10s`), damit sie bei fehlenden Rechten oder Topics
    (z. B. während `kafka-init` noch läuft) nicht endgültig stoppen.
  - Benutzer und ACLs pflegt der Init-Service **`kafka-init`** idempotent bei jedem Deploy aus `ANDY_KAFKA_SERVICES`
    in `swarm/kafka-init.yml`.
  - Kafka-Tests (Testcontainers) laufen **ohne** TLS/SASL.
- **Zeitzone:** **Alle** Container (Infrastruktur und Backends) binden `/etc/localtime:/etc/localtime:ro`
  vom Host ein; Logs und `TimeProvider` nutzen so die Zeitzone des Servers.
- Traefik leitet HTTP auf HTTPS um; **kein Traefik-Dashboard**.
- PostgreSQL legt beim ersten Start per Init-Skript die Datenbanken `keycloak` und `andy` mit je einem Benutzer an.
- Der **Keycloak-Realm** für Andy heißt **`andy`** (Issuer lokal `http://localhost:7080/auth/realms/andy`,
  im Stack `https://andy.internal/auth/realms/andy`). Er wird aus **`swarm/keycloak/andy-realm.json`** per
  `--import-realm` angelegt – **nur wenn er noch nicht existiert**. Spätere Änderungen an der Datei zieht
  **`swarm/keycloak/configure.sh`** nach (Admin-API, idempotent, `setup.sh` ruft es nach jedem Deploy auf); was das
  Skript nicht abdeckt, in der Admin-Konsole nachziehen und das Skript erweitern. Der Import enthält **keine Secrets** und
  als einzige Benutzer die Service-Konten von `andy-admin` und `andy`. Das Client-Secret von `andy-admin` ist das Docker-Secret
  `keycloak_andy_admin_client_secret` (erzeugt `setup.sh`); `configure.sh` setzt denselben Wert in Keycloak. Der
  `partialImport` von Keycloak übernimmt weder die Rollen des Service-Kontos noch die Scope-Zuordnung des Clients; das
  Skript weist beide ausdrücklich zu.
  - Client **`andy-frontend`**: öffentlich, nur Authorization Code mit **PKCE (S256)**, Weiterleitungen nur an
    `https://andy.internal/*` und `http://localhost:5173/*`.
  - Client **`andy-admin`** (Version 1): vertraulich, nur Service-Account mit `view-users` und `manage-users` von
    `realm-management`, Client-Scope `kc-admin-api` (Audience der Admin-API); pflegt `andy_tenants` (siehe
    [andy-admin/AGENTS.md](../andy-admin/AGENTS.md)).
  - Client **`andy`** (Version 1): genauso, für die Einladungen in `andy` (siehe [andy/README.md](../andy/README.md));
    sein Secret setzt `configure.sh` erst, wenn `andy` im Stack läuft (TASK-35).
  - Benutzerattribut **`andy_tenants`** (Version 1, JSON `[{id, role}]`) im Benutzerprofil, nur für Administratoren
    sichtbar und änderbar; der Mapper `andy_tenants` am Client `andy-frontend` schreibt es als JSON-Claim ins Access-Token.
  - Realm: Anmeldeseite Deutsch (Standard) und Englisch, „Angemeldet bleiben“, keine Registrierung.
- Der **Realm des Betreibers** (Version 1) heißt **`andy-admin`** und steht in **`swarm/keycloak/andy-admin-realm.json`**
  (Import wie beim Realm `andy`): Realm-Rolle **`operator`** (Zugriff auf `andy-admin`), Client
  **`admin-frontend`** öffentlich mit **PKCE (S256)**, Weiterleitungen nur an `https://admin.andy.internal/*` und
  `http://localhost:5174/*`; keine Benutzer, keine Registrierung. Die Tests von `andy-admin` importieren die Datei.
  Keycloak hat einen festen `KC_HOSTNAME` (`https://andy.internal/auth`); damit der Betreiber sich unter
  **`admin.andy.internal`** anmeldet, setzt `configure.sh` am Realm das Attribut **`frontendUrl`**
  (`https://admin.andy.internal/auth`, Issuer `https://admin.andy.internal/auth/realms/andy-admin`). Konten des Betreibers
  (Rolle `operator`) bietet `setup.sh` an.
- **Adresse des Betreibers:** Traefik leitet auf `admin.andy.internal` `/api/andy-admin` an `andy-admin`, `/auth` an
  Keycloak und alles andere an `admin-frontend` (eigene Stack-Dateien `swarm/andy-admin.yml`, `swarm/admin-frontend.yml`);
  `admin.andy.internal` ist wie `andy.internal` ein Netzwerk-Alias von Traefik. `andy` (Version 1) läuft im Stack
  (`swarm/andy.yml`, Secrets `kafka_andy_password`, `keycloak_andy_client_secret`, `andy_master_key`, `andy_oauth_state_secret`).
  Die OAuth-App für Google trägt jeder Mandant selbst in den Einstellungen ein, im Stack ist dafür nichts zu konfigurieren.
- **Schema-Namen** in der Andy-Datenbank: Service-Name mit `_` statt `-` (z. B. `andy_core`).
- Traefik entfernt das Pfad-Präfix vor der Weiterleitung; Backends kennen ihr Präfix nicht und haben
  lokal und in Produktion dieselben Pfade.

- Das Root-Zertifikat von step-ca muss auf jedem Gerät installiert werden, das Andy nutzt.
- **Backends → Keycloak:** Im Stack holen Backends die Schlüssel **intern per HTTP**
  (`jwk-set-uri: http://keycloak:8080/auth/realms/andy/protocol/openid-connect/certs`); die `issuer-uri` bleibt
  `https://andy.internal/auth/realms/andy` und wird im Token geprüft. Dafür ist kein Truststore nötig.
- **Backends → Kafka:** TLS mit dem Root-Zertifikat von step-ca, das **zur Laufzeit** aus der
  Docker-Config `andy_root_ca_v<n>` gelesen wird (`/step/certs/root_ca.crt`, PEM). Kein eingechecktes Zertifikat,
  kein Truststore im Image.
- Innerhalb des Stacks löst `andy.internal` über einen **Netzwerk-Alias am Traefik-Service** auf Traefik auf.
- **Lokale Entwicklung:** Backends erreichen Keycloak direkt unter `http://localhost:7080/auth` (ohne Traefik/TLS).
  Die Keycloak-/Issuer-URL ist daher je Umgebung konfigurierbar und nie fest im Code.
- Secrets (DB-Passwörter, Keycloak-Admin, Kafka-Passwörter und -Keystore, CA-Schlüssel und -Passwort) als **Docker Secrets** bzw. außerhalb des Repos
  bereitstellen – nie im Stack-File oder Repo.
- **Spätere Ausbaustufe (nicht umsetzen, solange nicht beauftragt):** Umstieg auf eine Unterdomain der echten
  Domain (Registrar domainprovider.de, Nameserver bei **deSEC**) mit **Let's Encrypt** per DNS-Challenge.
- Sollte später ein zweiter Knoten oder eine zweite Architektur dazukommen, wird eine Registry nötig –
  dann zuerst Vorschläge vorlegen.

## Drei Knoten

Andy kann auf drei gleichen Geräten laufen und übersteht dann den Ausfall **eines** Geräts (TASK-56). Alle drei Knoten sind Manager und tragen das Label
`andy.node=1`, `2` und `3`. Dienste mit Daten sind fest an ihren Knoten gebunden: Swarm würde sie sonst auf einem anderen Knoten mit einem **leeren** Volume
starten. Alle anderen laufen auf jedem Knoten einmal.

**Einrichten:** Mit dem USB-Stick und `swarm/usb/connect.sh` ([docs/usb-stick.md](../docs/usb-stick.md)) sind die Schritte 1, 2 und 4 erledigt, Schritt 5 ist
vorbereitet. Von Hand geht es so:

1. Auf allen Geräten Docker installieren, feste IP-Adressen vergeben. Zwischen den Geräten müssen TCP 2377 und 7946, UDP 7946 und 4789 und die IP-Protokolle 50
   (verschlüsselte Netze zwischen den Knoten) und 112 (keepalived; ist es gesperrt, beanspruchen mehrere Geräte die gemeinsame Adresse) offen sein.
2. Auf dem ersten Gerät `docker swarm init --advertise-addr <IP>`, dort `docker swarm join-token manager` und den gezeigten Befehl auf den beiden anderen ausführen.
3. Auf dem ersten Gerät `./setup.sh` starten und **3** Knoten angeben. Es braucht Images aus einer Registry (`ghcr.io`), vergibt die Labels und läuft immer auf
   diesem Gerät (`andy.node=1`).
4. Auf jedem Gerät `sudo swarm/keepalived/install.sh <gemeinsame IP>/24 <IP 1> <IP 2> <IP 3>`. Die gemeinsame IP muss im Heimnetz frei sein und außerhalb des
   DHCP-Bereichs liegen; auf sie zeigen die Einträge für `<Domain>` und `admin.<Domain>`.
5. Auf jedem Gerät die [Sicherung](#sicherung) einrichten. Für die Schritte 4 und 5 muss das Repository auf allen drei Geräten liegen.

Der Wechsel einer bestehenden Installation zwischen einem und drei Knoten ist nicht vorgesehen: Die Daten liegen in anderen Volumes, `setup.sh` bricht deshalb ab.

- **Netze:** Beide Netze (`andy`, `database`) sind auf drei Knoten verschlüsselt. Für `andy` macht das `swarm/network-cluster.yml`; sie muss die **letzte** Datei von
  `docker stack deploy` sein.
- **Verbindungen zur Datenbank:** Kein `socketTimeout` in der URL, es würde auch lange Migrationen abbrechen. Eine tote Verbindung erkennt der Kernel nach etwa
  25 Sekunden (`sysctls` an `andy`, `andy-admin` und `keycloak`).
- **Neue CA:** Kafka wird dann als Ganzes statt nacheinander aktualisiert und steht kurz still, weil sich alte und neue Zertifikate gegenseitig ablehnen.

**Gemessen** (vollständiger Stack auf drei Swarm-Knoten als Container, Abfragen über die gemeinsame Adresse bzw. einen anderen Knoten, je ein Lauf):

| Ausfall | Seite | API mit Datenbank | Anmeldung |
|---|---|---|---|
| Knoten mit aktiver Datenbank | 5,5 s (eine Abfrage) | 21 s | 18 s |
| Knoten ohne aktive Datenbank (vor der Änderung, siehe unten) | keine Pause (2,4 s langsamer) | 5,5 s | 8,5 s |
| Knoten mit aktiver Datenbank **und** gemeinsamer Adresse (vor der Änderung) | 3,5 s | 25 s | 24 s |

„Vor der Änderung“: noch mit `socketTimeout=30` in der Datenbank-URL statt der Erkennung durch den Kernel. Der Knoten mit aktiver Datenbank brauchte damals
24 s (API) und 26 s (Anmeldung), die Seite hatte keine Pause.

Der Speicherbedarf lag kurz nach dem Start bei 2,6 bis 3,1 GB je Knoten.

### USB-Stick

`swarm/usb/build.sh` ergänzt den unveränderten Debian-Installer (Version und Prüfsumme gepinnt) um Startmenü, Antworten (`installer/preseed.cfg`) und
Skripte: `disk.sh` sucht im Installer das interne Laufwerk und fragt einmal, `finish.sh` richtet das installierte System ein, `late.sh` wiederholt es nach einem
Fehler (der Installer selbst würde weitermachen). Bedienung:
[docs/usb-stick.md](../docs/usb-stick.md).

- **Startzeile:** Sprache, Tastatur, Name und Netz stehen dort und nicht in `preseed.cfg`, weil der Installer sie braucht, bevor er den Stick liest.
- **`build.sh`, `settings.sh`, `connect.sh`** laufen auf dem Mac: nur Bash 3.2 und die Werkzeuge von macOS verwenden.
- **Firewall:** eigene nftables-Tabelle `andy`. Nie `flush ruleset` verwenden, das löscht auch die Regeln von Docker.
- **Test:** `swarm/usb/usb.test.sh` (Einstellungen, Startmenüs, Suche nach dem Laufwerk). Änderungen an `installer/` zusätzlich in einer VM prüfen (QEMU mit UEFI, das
  Image als `usb-storage`, eine leere NVMe-Platte). So geprüft am 28.12.2026: ganze Installation, Laufwerke mit Windows-Partitionen (mit Secure Boot) und altem LVM bis zum Grundsystem, Abbruch bei zwei Laufwerken, Internetausfall im letzten Schritt,
  `connect.sh` mit drei VMs samt verschlüsseltem Netz und Wechsel der gemeinsamen Adresse.

### Router

`swarm/router/build.sh` baut mit dem ImageBuilder von OpenWrt (per Prüfsumme gepinnt) ein Image für den Raspberry Pi 3. Bedienung und Adressen:
[docs/router.md](../docs/router.md).

- **Einstellungen** liegen vollständig als Vorlagen in `files/etc/config/`; OpenWrt erzeugt dann keine eigenen. Adressen kommen aus `usb/usb.env`.
- **Anschlüsse:** `lan0` ist der eingebaute, `wan0` der USB-Adapter, `mobile0` der mit der Adresse aus `MOBILE_MAC`. Der Kernel vergibt `eth0` je nach Reihenfolge, vertauscht läge das Andy-Netz auf der Seite des
  Heimnetzes. Die Namen vergibt `10-andy-names`, für beim Start vorhandene Anschlüsse über den Dienst `andy-names` (hotplug meldet sie nicht).
- **Adapter im CD-Modus:** Der UE300 meldet sich manchmal als CD-Laufwerk (`2357:0600`). `usb-modeswitch` von OpenWrt schaltet ihn nur einmal je Start oder
  Einstecken um, der Dienst `andy-adapters` wiederholt es, bis es gelingt.
- **Sperre zum Heimnetz:** nach privaten Adressbereichen, damit sie hinter jedem Router gilt.
- **Zweite Leitung (4G):** Der Dienst `andy-uplink` läuft nur mit `MOBILE_MAC`. Er pingt über `wan0` drei Adressen im Internet und setzt nach 3 Fehlschlägen eine
  Route mit kleinerer Metrik über `mobile0`, nach 6 Erfolgen nimmt er sie weg. Über 4G dürfen nur die Knoten (Zone `mobile`); S3 und Systemupdates sperrt er per
  DNS. Die DNS-Server sind fest eingetragen, weil beide Router dieselbe Adresse haben können und einer ohne Internet mit Fehlern antwortet.
- **Test:** `swarm/router/router.test.sh` (Einstellungen, erzeugte Dateien, Namen der Anschlüsse, Umschaltlogik). Änderungen an `files/` zusätzlich in einer VM prüfen. So geprüft am
  02.01.2027 mit denselben Dateien in einem x86-Image (QEMU): Internet, Sperre in beide Richtungen, DNS, DHCP, Anmeldung nur mit Schlüssel, WLAN mit
  simulierter Funkkarte, Wechsel auf drei andere Heimnetze; mit zwei Routern im selben Adressbereich Ausfall bei
  stummem Internet (4G nach 37 Sekunden), Sperren, Rückkehr, offene UDP-Verbindung, Neustart der 4G-Seite und Betrieb ohne zweiten Adapter; der
  Auswurfbefehl an ein simuliertes CD-Laufwerk mit der Kennung des UE300 (nicht der Wechsel des Adapters selbst). Das Pi-Image selbst startet in QEMU (`raspi3b`) nur, wenn der Watchdog im Gerätebaum entfernt ist,
  sonst setzt QEMU den Pi sofort zurück. **Nicht geprüft:** echter Pi, echte Adapter, echter 4G-Router und Tunnel, WLAN des Pi, Bau auf macOS.

### Defektes Gerät ersetzen

Für ein Gerät, das **nicht** wiederkommt. War es nur aus, reicht Einschalten, es holt den Rückstand selbst auf. Bis das neue Gerät alle Daten hat, darf **kein
weiteres** ausfallen.

1. Neues Gerät vorbereiten: mit dem USB-Stick und der Nummer des alten Geräts installieren, dann `swarm/usb/connect.sh` starten. Es legt das Repository an und bricht
   danach ab, weil Andy schon läuft. Von Hand: Docker und jq installieren, feste IP-Adresse, dieselben Ports wie oben, noch nicht beitreten lassen.
2. **Nur wenn Knoten 1 ersetzt wird:** vor dem Beitritt die Daten von step-ca aus der letzten Sicherung von Knoten 1 zurückspielen. Ohne sie legt step-ca beim Start eine
   **neue CA** an, und alle Zertifikate sowie das Root-Zertifikat auf jedem eurer Geräte müssen neu.

   ```bash
   swarm/backup/restore.sh <andy-…-node1.tar.age> <age-Schlüsseldatei> /root/restore
   docker run --rm -i -v andy_step-ca-data:/home/step --user root --entrypoint tar smallstep/step-ca:0.30.2 --extract --directory /home/step < /root/restore/step-ca.tar
   cp /root/restore/andy-setup.env .andy-setup.env    # Antworten von setup.sh, in das Repository auf dem neuen Gerät
   ```

3. Auf einem der **beiden übrigen** Geräte `swarm/replace-node.sh <Nummer>` starten. Es entfernt den alten Knoten, zeigt den Befehl für den Beitritt, vergibt das Label
   und wartet, bis etcd, PostgreSQL und Kafka wieder drei vollständige Kopien haben. Nach einer Unterbrechung einfach erneut starten.
4. Auf Knoten 1 `./setup.sh`, auf dem neuen Gerät keepalived und Sicherung einrichten (`swarm/usb/connect.sh` oder Schritte 4 und 5 oben). Hat das neue Gerät eine andere IP-Adresse,
   keepalived auf **allen** Geräten neu einrichten. Den Ordner `/root/restore` löschen, er enthält Geheimnisse im Klartext.

Das alte Gerät darf nur mit `docker swarm leave --force` und gelöschten Volumes wieder ans Netz.

**Zugang (`swarm/infrastructure-cluster.yml`, zusätzlich zu `swarm/infrastructure.yml`):** Traefik läuft auf jedem Knoten mit dessen Ports 80 und 443, **keepalived**
(auf den Geräten, nicht im Stack) gibt die gemeinsame Adresse immer einem Knoten, dessen Traefik antwortet.

- **Zertifikat:** Mehrere Traefik können selbst bezogene Zertifikate nicht teilen. Sie nutzen deshalb eines von step-ca, **1 Jahr** gültig, als versionierte Secrets
  `traefik_certificate_v<n>` und `traefik_key_v<n>`. Jährlich `swarm/traefik/create-certificate.sh <n+1> <Domain>` und `./setup.sh`.
- **Ausgefallene Instanzen** erkennt Traefik am Healthcheck (alle 5 s); bis dahin geht eine Anfrage nach 2 s an die nächste Instanz.
- **Keycloak:** drei Instanzen mit gemeinsamen Sitzungen, sie finden sich über die Datenbank. Sie müssen über das Netz `andy` sprechen
  (`KC_CACHE_EMBEDDED_NETWORK_BIND_ADDRESS`), sonst melden sie Adressen, die nur auf dem eigenen Knoten gelten.
- **step-ca** läuft nur auf Knoten 1 und wird nur für neue Zertifikate gebraucht.
- **Nicht geprüft:** die gemeinsamen Adressen der Dienste in Swarm (IPVS fehlt im Kernel der Testumgebung, dort lösten die Namen direkt auf), der Cloudflare
  Tunnel mit drei Verbindungen und echte Geräte.

**Datenbank (`swarm/postgres-cluster.yml` statt `swarm/postgres.yml`):** drei PostgreSQL mit **Patroni** und drei **etcd** für die Abstimmung. Eine Datenbank ist
aktiv, zwei sind Kopien. Eine Änderung gilt erst als gespeichert, wenn eine der Kopien sie hat (`synchronous_mode: quorum`). Das Image `andy-postgres`
(`swarm/postgres/cluster/`) ist `postgres:18.7` plus Patroni; bei einem Update von PostgreSQL beide Stellen anheben. Clients nennen alle drei Hosts
(`ANDY_DB_HOSTS=postgres-1:5432,postgres-2:5432,postgres-3:5432`), der JDBC-Treiber findet die aktive selbst (`targetServerType=primary`).

- **Zustand:** auf einem beliebigen Knoten `docker exec $(docker ps -qf name=andy_postgres) with-patroni patronictl list`.
- **Gemessen** (drei Swarm-Knoten als Container, 8 Threads schreiben über Hikari, Knoten hart ausgeschaltet, wo nicht anders genannt je ein Lauf): aktive Datenbank fällt aus 19 s ohne
  Schreiben, eine Kopie fällt aus keine Pause; keine bestätigte Änderung verloren. Der Knoten war nach dem Start in unter 10 s wieder gleichauf.
- **Nach einem Ausfall** erst das nächste Gerät anfassen, wenn `patronictl list` wieder drei Mitglieder mit derselben Zeitlinie (`TL`) zeigt.
- War ein Knoten länger als einen Tag weg, holt er eventuell nicht mehr auf: `with-patroni patronictl reinit andy postgres-<n>` baut die Kopie neu auf.
- **Nicht geprüft:** die Verschlüsselung des Netzes `database` zwischen den Knoten (`encrypted`, der Kernel der Testumgebung kann kein ESP); auf den Geräten
  braucht sie UDP 4789 und das IP-Protokoll 50 in der Firewall.

**Backends:** `ANDY_REPLICAS=3` startet `andy` und `andy-admin` auf jedem Knoten einmal. Was dabei gilt, steht in
[andy/README.md](../andy/README.md#betrieb). Der Healthcheck fragt nur `/actuator/health/liveness` (ohne Datenbank), sonst würde Swarm bei jedem Wechsel der aktiven
Datenbank alle Instanzen neu starten. Fällt ein Knoten aus, enden seine Verbindungen in PostgreSQL nach etwa 25 s (`tcp_keepalives_*`), dann übernimmt
eine andere Instanz die Zeitpläne; seine Kafka-Topics übernehmen die anderen nach 15 s (`session.timeout.ms`).

**Kafka (`swarm/kafka-cluster.yml` statt `swarm/kafka.yml`):** drei Broker, die zugleich Controller sind. Jedes Topic liegt auf allen drei, eine Nachricht gilt erst
als gesendet, wenn zwei sie haben. Clients nennen alle Broker (`ANDY_KAFKA_BOOTSTRAP=kafka-1:9094,kafka-2:9094,kafka-3:9094`). Kein Port ist veröffentlicht.

- **Controller** erkennen sich am Kafka-Zertifikat (TLS mit Client-Zertifikat, Superuser `User:CN=kafka`); SCRAM geht dort nicht, weil die Controller dessen
  Benutzer selbst verwalten. Jeder Broker nutzt dasselbe Zertifikat mit allen drei Namen.
- **Gemessen** (drei Swarm-Knoten als Container, 25 Nachrichten je Sekunde, Knoten hart ausgeschaltet, zwei Läufe): etwa 10 s Pause beim Senden, auch wenn der
  Knoten Controller und Partition führt; keine Nachricht verloren. Mit den Standardwerten waren es 57 s, deshalb die kürzeren Zeiten in der Stack-Datei
  und `request.timeout.ms` in den Backends. Aktionen, die ein Ereignis senden, warten so lange.
- **Updates nur mit `./setup.sh`:** `docker stack deploy` startet geänderte Dienste **gleichzeitig** neu, also auch alle Kopien der Daten. `setup.sh` ändert
  `etcd`, `postgres` und `kafka` deshalb einzeln und wartet jedes Mal, bis alle Kopien gleichauf sind.

## Sicherung

`swarm/backup/backup.sh` sichert täglich (systemd-Timer `andy-backup.timer`, Host des Stacks, nicht im Stack): die Datenbanken `andy` und `keycloak`
(`pg_dump`, Format custom), den Hauptschlüssel von `andy` (aus dem laufenden Container, Docker zeigt Secrets sonst nicht) und die Daten von `step-ca`
(`/home/step`; Kafka wird nicht gesichert, sein Verlauf ist in der Datenbank). Alles wird in **ein** Archiv gepackt und mit **age** für einen öffentlichen
Schlüssel verschlüsselt; auf dem Server liegt nur der öffentliche Schlüssel (`AGE_RECIPIENT`), den privaten verwahrst du offline.

- **Ziele:** `BACKUP_DIR` (Standard `/var/backups/andy`), ein zweiter Rechner per `rsync` über SSH (`LOCAL_TARGET`, Schlüssel nur für dieses Ziel) und **AWS S3**
  (`S3_URI`, `aws s3 cp`; Aufbewahrung über eine Lebenszyklusregel des Buckets, der Benutzer braucht nur `s3:PutObject`). Mindestens ein Ziel ist Pflicht.
  Lokal und auf dem zweiten Rechner werden Archive nach `KEEP_DAYS` (Standard 14) Tagen gelöscht.
- **Einrichten:** `swarm/backup/andy-backup.env.example` nach `/etc/andy-backup.env` kopieren (`chmod 600`), `andy-backup.service` und `andy-backup.timer` nach
  `/etc/systemd/system/` kopieren (Pfad in `ExecStart` an den Ort des Repositorys anpassen), `systemctl enable --now andy-backup.timer`. Benötigt auf dem Host
  `age` und für S3 die AWS CLI.
- **Drei Knoten:** auf jedem Gerät einrichten. Jedes sichert selbst (Name endet auf `-node<n>`), immer aus der aktiven Datenbank; so gibt es eine Sicherung, egal
  welches Gerät ausfällt. Die Daten von `step-ca` und die Antworten
  von `setup.sh` (`.andy-setup.env`) sind nur im Archiv von Knoten 1.
- **Wiederherstellen:** `swarm/backup/restore.sh <Archiv> <Identitätsdatei> <Zielordner>` entpackt und zeigt die Befehle, mit denen die Teile zurückgespielt
  werden. **Üben:** einmal vollständig in eine neue Umgebung zurückspielen, bevor man sich darauf verlässt.
- **Test:** `swarm/backup/backup.test.sh` prüft Skript und Wiederherstellung mit echtem `age` und Attrappen für `docker`, `rsync`, `ssh` und `aws`; ein Lauf
  gegen den echten Stack, `rsync` und S3 ist damit **nicht** abgedeckt.

## Cloudflare Tunnel

`swarm/tunnel.yml` startet `cloudflared` im Stack (ausgehende Verbindung zu Cloudflare, kein offener Port am Router). `setup.sh` nimmt die Datei nur
auf, wenn das Docker-Secret `cloudflare_tunnel_token` existiert (`printf '%s' '<Token>' | docker secret create cloudflare_tunnel_token -`). Den Tunnel samt
öffentlichem Hostnamen legst du im Cloudflare-Dashboard an (Dienst `https://traefik:443`, „No TLS Verify“, da das Zertifikat von step-ca stammt);
`admin.<Domain>` wird **nicht** veröffentlicht. Die Hostnamen kommen aus `ANDY_DOMAIN` (Abschnitt Domain).

## Domain

Alle Hostnamen der Stack-Dateien kommen aus `ANDY_DOMAIN` (Standard `andy.internal`): Traefik-Regeln und Alias, `KC_HOSTNAME`, Issuer, CORS, OAuth-Rückruf,
Adresse der Links und Web-Push-Absender von `andy`. Die Frontend-Images enthalten keine Domain (die OIDC-Adresse ist ein Pfad, der gegen die Origin aufgelöst wird),
ein Image passt zu jeder Domain. Die Weiterleitungs-Adressen der Keycloak-Clients `andy-frontend` und `admin-frontend` setzt `swarm/keycloak/configure.sh`
(der Realm-Import läuft nur einmal). Das Zertifikat für die Domain stellt step-ca aus; ob das für den internen Alias einer öffentlichen Domain gelingt,
ist in TASK-54 als offen markiert und noch **nicht** geprüft. Ein Wechsel der Domain erfordert `./setup.sh --reconfigure`; bestehende Tokens sind dann ungültig
(Anmeldung neu).

## Release-Images (ghcr.io)

`.github/workflows/release.yml` baut bei jedem Tag `v<Version>` die fünf Images (`andy`, `andy-admin`, `andy-frontend`, `andy-admin-frontend`, `andy-postgres`, nur `linux/amd64`)
und lädt sie nach `ghcr.io/<Besitzer>/<Image>` (Tags `<Version>` ohne `v` und `latest`; Jib ohne Docker-Daemon; vorher laufen die Tests der Backends und Frontends und `swarm/setup.test.sh`, erst danach werden die Images gebaut). Auf dem Server setzt
`ANDY_REGISTRY=ghcr.io/<besitzer>/` (mit Schrägstrich am Ende) die Images der Stack-Dateien auf die Registry; ohne die Variable gelten weiter die lokal gebauten.
Sind die Pakete privat, vorher `docker login ghcr.io` mit einem Token (`read:packages`).
`setup.sh` fragt interaktiv nach `ANDY_REGISTRY` (Eingabetaste = lokal bauen) und der Release-Version, baut dann nichts und deployt mit `--with-registry-auth`.
**Nicht geprüft:** der Workflow ist nie gelaufen, ebenso der Registry-Pfad von `setup.sh`; Schritt 9 von TASK-54 passt die Entscheidung „Container-Registry: keine“ an.

## Absicherung für den öffentlichen Betrieb

- **Traefik-Regeln (Priorität 1000/2000, Dienst `noop@internal`):** Anfragen mit dem Header `Cf-Ray` (setzt Cloudflare immer, sie kommen durch den Tunnel)
  erreichen weder `/auth/admin` und `/auth/realms/master` von Keycloak noch `/api/andy/v3/api-docs`, `/swagger-ui` und `/actuator` (außer `/actuator/health`) noch `admin.<Domain>`
  (Antwort 418). Im Heimnetz (ohne den Header) bleibt alles erreichbar. Wer den Header selbst mitsendet, sperrt nur sich selbst aus.
- **Nicht am Router weiterleiten:** PostgreSQL (7432), Keycloak (7080) und Kafka (7094) sind am Host veröffentlicht, sie dürfen **nicht** ins Internet; der Tunnel
  braucht keinen eingehenden Port. Zusätzlich die Firewall des Servers auf das Heimnetz beschränken.
- **Cloudflare:** SSL-Modus *Full*, „Always use HTTPS“, in den WAF-Einstellungen Rate-Limiting für `/auth/realms/*/protocol/openid-connect/token` erwägen
  (zusätzlich zur Sperre von Keycloak).
- **Sperre nach Fehlversuchen:** Beide Realms sperren ein Konto nach 10 falschen Passwörtern für 1 Minute, bei weiteren länger, höchstens 15 Minuten
  (der Zähler verfällt nach 12 Stunden). Die Werte stehen in den Realm-Dateien, `configure.sh` setzt sie auch in bestehenden Realms.
- **Nicht geprüft:** die Regeln wurden nie gegen einen laufenden Traefik getestet (Syntax von `HeaderRegexp`, `noop@internal`).

## Überwachung

Von außen prüft **UptimeRobot** (kostenloser Tarif, Prüfung alle 5 Minuten): Monitor-Typ *HTTP(s)*, URL `https://<Domain>/api/andy/actuator/health`, Stichwort
`"status":"UP"` (Monitor *Keyword*), Benachrichtigung per E-Mail oder App. Der Pfad läuft durch Cloudflare, Tunnel, Traefik und `andy`, fängt also einen Ausfall
jeder dieser Stellen ab; er zeigt keine Details. Nicht erfasst: Keycloak, `andy-admin` und die Sicherung (deren Ausbleiben fällt erst bei der nächsten Prüfung des
Backup-Ziels auf). Das Konto und den Monitor legst du selbst an; geprüft habe ich das nicht.

## E-Mail von Keycloak (SMTP)

Keycloak verschickt die Einladung des ersten Owners und „Passwort setzen“ (andy-admin, `executeActionsEmail`). `setup.sh` fragt interaktiv nach einem SMTP-Server
(Host, Port 587 mit STARTTLS, Absender, Benutzer; Eingabetaste = keiner) und legt das Passwort als Docker-Secret `smtp_password` an (ohne Server mit dem Platzhalter
`unused`, damit der Stack startet). `swarm/keycloak/configure.sh` trägt den Server im Realm `andy` ein. Gedacht für einen Dienst wie Brevo oder Mailgun; der Absender
(Domain) muss dort verifiziert sein (SPF/DKIM). Passwort ändern: Keycloak-Service entfernen, `docker secret rm smtp_password`, `./setup.sh`. Nicht gegen einen echten
SMTP-Server geprüft.

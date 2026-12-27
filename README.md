# Andy

Andy ist eine zentrale Anwendung zur Verwaltung des Alltags, betrieben im Heimnetz.
Architektur, Tech-Stack und Konventionen stehen in [AGENTS.md](AGENTS.md).

## Infrastruktur im Docker Swarm starten

Die Infrastruktur-Services (Traefik, Keycloak) stehen in
[`swarm/infrastructure.yml`](swarm/infrastructure.yml), step-ca in [`swarm/step-ca.yml`](swarm/step-ca.yml), PostgreSQL in [`swarm/postgres.yml`](swarm/postgres.yml), Kafka in [`swarm/kafka.yml`](swarm/kafka.yml),
`andy` (Version 1, ein Service mit allen Fachbereichen) in [`swarm/andy.yml`](swarm/andy.yml), das Frontend in
[`swarm/frontend.yml`](swarm/frontend.yml), die Verwaltung des Betreibers in [`swarm/andy-admin.yml`](swarm/andy-admin.yml)
und [`swarm/admin-frontend.yml`](swarm/admin-frontend.yml). Alle werden im selben Stack `andy` deployt. Die Services
der Version 0 sind entfernt.

| Service | Image | Ports (veröffentlicht) |
|---|---|---|
| Traefik | `traefik:v3.7.19` | 80 (Umleitung auf HTTPS), 443 |
| step-ca | `smallstep/step-ca:0.30.2` | – (intern 9000) |
| PostgreSQL | `postgres:18.7` | 7432 |
| Keycloak | `quay.io/keycloak/keycloak:26.8.2` | 7080 (unter `/auth`) |
| Kafka | `apache/kafka:4.4.0` | 7094 |
| `andy` | `andy:${ANDY_VERSION}` (lokal gebaut) | – (über Traefik unter `/api/andy`) |
| `andy-admin` | `andy-admin:${ANDY_ADMIN_VERSION}` (lokal gebaut) | – (über Traefik unter `/api/andy-admin`) |
| Frontend | `andy-frontend:${ANDY_FRONTEND_VERSION}` (lokal gebaut, nginx) | – (über Traefik unter `/`) |
| `admin-frontend` | `andy-admin-frontend:${ANDY_ADMIN_FRONTEND_VERSION}` (lokal gebaut, nginx) | – (über Traefik unter `admin.andy.internal`) |

### Schnellstart: `setup.sh`

Vor dem ersten Deployment: [docs/vorbereitung.md](docs/vorbereitung.md). Mit drei Geräten, von denen eines ausfallen darf: siehe [swarm/AGENTS.md, Drei Knoten](swarm/AGENTS.md#drei-knoten).

```bash
./setup.sh                  # erster und jeder weitere Start
./setup.sh --reconfigure    # Einstellungen (Kafka-Adresse) neu abfragen
./setup.sh --no-build       # Images nicht bauen
```

Das Skript erledigt die Schritte unten selbst: Swarm initialisieren, alle Secrets anlegen (erzeugte Passwörter wie das
Keycloak-Admin-Passwort und der Hauptschlüssel von `andy` werden am Ende **einmal** angezeigt – den Hauptschlüssel
sichern, ohne ihn sind die verschlüsselten Daten der Mandanten nicht lesbar), Images bauen, in der richtigen Reihenfolge deployen (step-ca, Kafka-Zertifikat,
dann alles), auf die Services warten, die Keycloak-Realms aktualisieren (`swarm/keycloak/configure.sh`, Schritt 11a), das
Root-Zertifikat nach `andy-root-ca.crt` exportieren und auf Wunsch das Andy-Konto und das Betreiber-Konto in Keycloak anlegen. Nicht geheime Antworten stehen in `.andy-setup.env` (nicht eingecheckt); Geheimnisse
liegen nur in Docker. Bereits vorhandene Secrets werden nie überschrieben; Docker-Secrets sind unveränderlich. KI-Anbieter, E-Mail-Konten und Ziele
richtet jeder Mandant in `andy` selbst ein, sie sind keine Stack-Einstellung. Neu gebaute Images behalten ihren Tag (die Version aus der `pom.xml`) und Swarm startet einen
Service bei gleichem Tag nicht neu; deshalb startet das Skript nach dem Bauen jeden Service neu, dessen laufender
Container ein älteres Image nutzt (`docker service update --force`). Die folgenden Schritte beschreiben dasselbe von
Hand; dort gilt für neu gebaute Images: `docker service update --force <service>`.

### Schritt-für-Schritt: Infrastruktur starten

Die Anleitung gilt für den **ersten** und jeden **weiteren** Start (z. B. nach `git pull`, geänderten Stack-Dateien
oder `docker stack rm`). Schritte mit **(First start only)** sind nur beim ersten Start nötig; bei jedem weiteren
Start werden sie übersprungen. Alle Befehle laufen im Wurzelverzeichnis des Repos auf dem Server
(bzw. lokal, siehe Schritt 4).

Nach einem Neustart des Servers ist nichts zu tun: Swarm startet alle Services selbst wieder.

#### 1. Repository aktualisieren

```bash
git pull
```

#### 2. Swarm initialisieren (First start only)

```bash
docker swarm init
```

#### 3. Secrets anlegen (First start only)

Alle Secrets sind `external` und werden direkt auf dem Server angelegt – nie im Repo.
Beispiel mit zufälligen Passwörtern:

```bash
for secret in step_ca_password postgres_password keycloak_db_password andy_db_password keycloak_admin_password \
              kafka_admin_password kafka_andy_password kafka_andy_admin_password \
              keycloak_andy_admin_client_secret keycloak_andy_client_secret andy_oauth_state_secret; do
  openssl rand -base64 24 | tr -d '\n' | docker secret create "$secret" -
done
# SMTP-Passwort von Keycloak; ohne SMTP-Server der Platzhalter "unused" (das Secret muss es geben)
printf '%s' 'unused' | docker secret create smtp_password -
# Hauptschlüssel von andy (verschlüsselt die Daten der Mandanten): sichern, er ist nicht ersetzbar
openssl rand -base64 32 | tr -d '\n' | docker secret create andy_master_key -
```

Das Keycloak-Admin-Passwort vorher notieren bzw. selbst wählen, z. B.:

```bash
printf '%s' 'mein-passwort' | docker secret create keycloak_admin_password -
```

| Secret | Verwendung |
|---|---|
| `step_ca_password` | Passwort der CA-Schlüssel von step-ca und des Provisioners `kafka` |
| `postgres_password` | Superuser `postgres` |
| `postgres_replication_password` | Nur auf drei Knoten: Abgleich der Datenbanken (`setup.sh` legt es immer an) |
| `keycloak_db_password` | DB-Benutzer `keycloak` (Datenbank `keycloak`) |
| `andy_db_password` | DB-Benutzer `andy` (Datenbank `andy`) |
| `keycloak_admin_password` | Keycloak-Bootstrap-Admin `admin` |
| `smtp_password` | Passwort des SMTP-Servers für die E-Mails von Keycloak; ohne Server `unused` |
| `kafka_admin_password` | Kafka-Superuser `admin` (wird nur beim allerersten Start von Kafka übernommen) |
| `kafka_andy_password`, `kafka_andy_admin_password` | Kafka-Benutzer von `andy` und `andy-admin` |
| `keycloak_andy_client_secret` | Secret des Service-Kontos `andy` im Realm `andy`; `swarm/keycloak/configure.sh` setzt denselben Wert in Keycloak |
| `andy_master_key` | Hauptschlüssel von `andy` (Base64, 32 Bytes); schützt die Datenschlüssel der Mandanten – **sichern** |
| `andy_oauth_state_secret` | Schlüssel zum Signieren des OAuth-Zustands von `andy` |
| `kafka_keystore_v<n>`, `kafka_keystore_password_v<n>` | TLS-Zertifikat von Kafka in Version `<n>` – erzeugt das Skript in Schritt 8 |
| `keycloak_andy_admin_client_secret` | Secret des Service-Kontos `andy-admin` im Realm `andy` (Version 1); `swarm/keycloak/configure.sh` setzt denselben Wert in Keycloak |

#### 4. Umgebungsvariablen setzen

```bash
# Aktuelle Version des Kafka-Zertifikats (beim ersten Start: 1). Pflicht – ohne sie bricht der Deploy ab.
export ANDY_KAFKA_CERT_VERSION=1

# Nur auf dem Server: Adresse, die Kafka externen Clients mitteilt (Standard: localhost:7094).
export ANDY_KAFKA_HOST=andy.internal:7094

# Nur für die Frontend-Entwicklung mit `npm run dev` (http://localhost:5173), wenn nur Infrastruktur und Backends im
# Stack laufen: Issuer der Tokens passend zu http://localhost:7080/auth. Im kompletten Stack mit Frontend
# (https://andy.internal, auch auf dem Laptop) NICHT setzen – sonst schlägt die Anmeldung nach dem Login fehl.
# export ANDY_KEYCLOAK_URL=http://localhost:7080/auth

# andy: Version des lokal gebauten Images (siehe andy/pom.xml). Pflicht.
export ANDY_VERSION=0.0.1-SNAPSHOT

# Frontend: Version des lokal gebauten Images (siehe frontend/package.json). Pflicht.
export ANDY_FRONTEND_VERSION=0.0.1

# Version 1, Betreiber: andy-admin (andy-admin/pom.xml) und admin-frontend (admin-frontend/package.json). Pflicht.
export ANDY_ADMIN_VERSION=0.0.1-SNAPSHOT
export ANDY_ADMIN_FRONTEND_VERSION=0.0.1

```

Die aktuell verwendete Zertifikat-Version zeigt `docker secret ls --filter name=kafka_keystore_v`
(höchste Version verwenden).

#### 5. step-ca und Datenbank deployen (First start only)

Traefik und Kafka brauchen Zertifikate von step-ca. Deshalb startet es beim ersten Mal vor allem anderen:

```bash
docker stack deploy -c swarm/step-ca.yml -c swarm/postgres.yml andy
```

Dabei erzeugt step-ca seine CA (Root-Zertifikat, ACME-Provisioner `acme`), und PostgreSQL legt per Init-Skript
([`swarm/postgres/create-databases.sh`](swarm/postgres/create-databases.sh)) die Datenbanken `keycloak` und `andy` an.

#### 6. Auf step-ca warten (First start only)

```bash
until docker ps --filter name=andy_step-ca --filter health=healthy --quiet | grep -q .; do sleep 5; done
```

#### 7. Root-Zertifikat holen und verteilen (First start only)

Root-Zertifikat aus step-ca holen und prüfen – Details im Abschnitt
[Root-Zertifikat von step-ca](#root-zertifikat-von-step-ca).
Anschließend auf allen Geräten installieren, die Andy nutzen.

#### 8. Kafka-Zertifikat erzeugen (First start only)

```bash
swarm/kafka/create-certificate.sh "$ANDY_KAFKA_CERT_VERSION"
```

Das Skript legt beim ersten Aufruf den step-ca-Provisioner `kafka` (max. 1 Jahr) an, startet step-ca neu und
erzeugt die Secrets `kafka_keystore_v<n>` und `kafka_keystore_password_v<n>`.

#### 9. Images der Backends und des Frontends bauen

Immer, wenn sich etwas geändert hat, mit [`build.sh`](build.sh) (Docker nötig; für die Backends Java 25 oder neuer, für die
Tests des Frontends Node 24):

```bash
./build.sh --skip-tests                 # alle Images, ohne Tests (z. B. auf dem Server nach git pull)
./build.sh --skip-tests andy            # nur die genannten Projekte
./build.sh                              # alle Projekte mit Tests (Backends `./mvnw -pl <service> -am verify`, Frontend Lint und Coverage)
```

Projekte: `andy`, `andy-admin`, `frontend`, `admin-frontend`.
Getaggt wird mit der Version aus der jeweiligen `pom.xml` (zusätzlich `latest`) bzw. aus `frontend/package.json`;
diese Versionen gehören in die Variablen aus Schritt 4. Das Frontend-Image baut Node im Build-Container, ohne Tests
ist auf dem Server also kein Node nötig.

#### 10. Gesamten Stack deployen

```bash
docker stack deploy --prune -c swarm/step-ca.yml -c swarm/infrastructure.yml -c swarm/postgres.yml -c swarm/kafka.yml -c swarm/kafka-init.yml -c swarm/andy.yml -c swarm/frontend.yml \
  -c swarm/andy-admin.yml -c swarm/admin-frontend.yml andy
```

Beim ersten Start von Kafka legt das Startskript ([`swarm/kafka/start.sh`](swarm/kafka/start.sh)) den Superuser
`admin` an. Der Service `kafka-init` ([`swarm/kafka/init.sh`](swarm/kafka/init.sh)) legt bei jeder Änderung seiner
Konfiguration die Benutzer und ACLs aller Services aus `ANDY_KAFKA_SERVICES` in `swarm/kafka-init.yml` an.

#### 11. Prüfen

```bash
docker service ls
docker service logs andy_kafka-init
docker service logs andy_andy
docker service logs andy_andy-admin
docker service ps andy_frontend
```

- Alle Services zeigen `1/1`. Ausnahme: `kafka-init` beendet sich nach getaner Arbeit und zeigt dann `0/1`.
- Das Log von `kafka-init` endet mit `Kafka users and ACLs are up to date.`
- Das Log von `andy` enthält `Started Application`; `https://andy.internal/api/andy/actuator/health`
  meldet `UP`. Ebenso `andy-admin` unter `https://andy.internal/api/andy-admin/actuator/health`.
- `https://andy.internal/` leitet zur Anmeldung bei Keycloak weiter und zeigt danach Andy.
- `https://admin.andy.internal/` leitet zur Anmeldung im Realm `andy-admin` weiter und zeigt danach die Mandanten.

#### 11a. Keycloak-Realms aktualisieren (jeder Start)

Keycloak importiert eine Realm-Datei nur, wenn es den Realm noch nicht gibt. Was später in
[`swarm/keycloak/andy-realm.json`](swarm/keycloak/andy-realm.json) dazukam (Client `andy-admin` mit Service-Konto, Mapper
und Attribut `andy_tenants`, Sperre nach Fehlversuchen), die Secrets der Clients `andy-admin` und `andy` und die öffentliche Adresse des Realms `andy-admin`
setzt [`swarm/keycloak/configure.sh`](swarm/keycloak/configure.sh) (idempotent, braucht `jq`). Die Secrets liest
man aus den laufenden Containern:

```bash
swarm/keycloak/configure.sh http://localhost:7080/auth \
  "$(docker exec "$(docker ps -q -f name=andy_keycloak | head -n 1)" cat /run/secrets/keycloak_admin_password)" \
  "$(docker exec "$(docker ps -q -f name=andy_andy-admin | head -n 1)" cat /run/secrets/app.keycloak.client-secret)" \
  "$(docker exec "$(docker ps -q -f name=andy_andy. | head -n 1)" cat /run/secrets/app.keycloak.client-secret)" \
  https://admin.andy.internal/auth \
  andy.internal
```

Der letzte Parameter ist die Domain (`ANDY_DOMAIN`). Mit SMTP-Server zusätzlich `ANDY_SMTP_HOST`, `ANDY_SMTP_PORT`, `ANDY_SMTP_FROM`,
`ANDY_SMTP_USER` und `ANDY_SMTP_PASSWORD` als Umgebungsvariablen setzen.

#### 12. Geräte einrichten (First start only)

- Auf jedem Gerät in der hosts-Datei: `<IP des Servers>  andy.internal admin.andy.internal` (`admin.andy.internal` nur auf
  Geräten des Betreibers nötig)
- Root-Zertifikat aus Schritt 7 installieren.

#### 13. Andy-Konto anlegen (First start only)

Keycloak legt beim ersten Start den Realm `andy` mit dem Client `andy-frontend` aus
[`swarm/keycloak/andy-realm.json`](swarm/keycloak/andy-realm.json) an. Benutzer enthält der Import bewusst nicht.

1. Admin-Konsole öffnen (`https://andy.internal/auth/admin`, lokal `http://localhost:7080/auth/admin`) und mit dem
   Bootstrap-Admin `admin` anmelden.
2. Oben links den Realm **andy** auswählen.
3. **Users → Create new user:** Benutzername, E-Mail und **Vorname** eintragen (der Vorname erscheint im
   Benutzermenü von Andy), **Email verified** einschalten, **Create**.
4. Reiter **Credentials → Set password:** Passwort setzen, **Temporary** ausschalten, speichern.

Danach meldet sich Andy mit diesem Konto an.

Das **Betreiber-Konto** (Version 1) entsteht genauso im Realm **andy-admin**; zusätzlich unter **Role mapping → Assign
role** die Realm-Rolle `operator` zuweisen. Damit meldet sich der Betreiber unter `https://admin.andy.internal/` an.

Danach ist Keycloak unter `https://andy.internal/auth` erreichbar (Admin-Konsole: `https://andy.internal/auth/admin`).
Lokal: PostgreSQL unter `localhost:7432`, Keycloak unter `http://localhost:7080/auth`, Kafka unter
`localhost:7094` (TLS + SCRAM).

### Wartung

**Kafka-Zertifikat jährlich erneuern:** Skript mit der nächsten Version aufrufen und mit dieser Version deployen:

```bash
export ANDY_KAFKA_CERT_VERSION=2
swarm/kafka/create-certificate.sh "$ANDY_KAFKA_CERT_VERSION"
docker stack deploy --prune -c swarm/step-ca.yml -c swarm/infrastructure.yml -c swarm/postgres.yml -c swarm/kafka.yml -c swarm/kafka-init.yml -c swarm/andy.yml -c swarm/frontend.yml \
  -c swarm/andy-admin.yml -c swarm/admin-frontend.yml andy
```

Alte Versionen können danach mit `docker secret rm kafka_keystore_v1 kafka_keystore_password_v1` entfernt werden.

**Umstieg von Version 0:** Die Services der Version 0 sind nicht mehr Teil des Stacks; `docker stack deploy --prune`
entfernt sie. Vorher die neuen Secrets `kafka_andy_password`, `keycloak_andy_client_secret`, `andy_oauth_state_secret` und
`andy_master_key` anlegen (Schritt 3) und `swarm/keycloak/configure.sh` ausführen (Schritt 11a). Die Daten der Version 0
übernimmt der Stack nicht (siehe `TASK-33`). Die alten Kafka-Benutzer und -ACLs entfernt `kafka-init` nicht
(siehe Fallstricke).

**Neuen Service an Kafka anbinden:**

1. Secret `kafka_<service>_password` anlegen (Bindestriche als `_`, z. B. `kafka_andy_admin_password`).
2. In `swarm/kafka-init.yml` beim Service `kafka-init` eine Zeile in `ANDY_KAFKA_SERVICES` ergänzen
   (`<service>: <Topics, die er lesen darf>`) und das Secret unter `secrets` eintragen (Service und Datei-Ende).
   Zu den lesbaren Topics gehören auch das eigene Retry-Topic und DLT (z. B. `andy_admin_tenant_status_retry`,
   `andy_admin_dlt`); `kafka-init` legt alle lesbaren Topics an, falls sie noch fehlen.
3. Neu deployen (Schritt 10) – `kafka-init` läuft bei jeder Änderung seiner Konfiguration erneut.
   Ohne Änderung erneut ausführen: `docker service update --force andy_kafka-init`.

### Festlegungen der Infrastruktur

| Thema | Festlegung |
|---|---|
| Keycloak-Admin | Benutzer `admin`, Passwort aus Secret `keycloak_admin_password`. Das ist der **Bootstrap-Admin** von Keycloak: Er ist zum Anlegen eines dauerhaften Admin-Kontos gedacht und sollte danach ersetzt werden. |
| DB-Benutzer | heißen wie ihre Datenbanken: `keycloak` (Datenbank `keycloak`) und `andy` (Datenbank `andy`) |
| Secrets | alle extern, siehe oben |
| Netzwerk | Overlay-Netz `andy`, `attachable` – auch Container außerhalb des Stacks können sich verbinden |
| Keycloak-Realm | `andy` aus `swarm/keycloak/andy-realm.json`: Anmeldeseite Deutsch (Standard) und Englisch, „Angemeldet bleiben“, keine Registrierung. Client `andy-frontend`: öffentlich, Authorization Code mit PKCE (S256), Weiterleitungen nur an `https://andy.internal/*` und `http://localhost:5173/*`. Keine Benutzer im Import (siehe Schritt 13) |
| Keycloak-URL | Variable `ANDY_KEYCLOAK_URL` setzt den Issuer der Tokens. Standard: `https://andy.internal/auth` – passend zum Frontend-Image, auch wenn der Stack auf dem Laptop läuft. `http://localhost:7080/auth` nur für den Vite-Dev-Server (`npm run dev`); passt der Issuer nicht zur Adresse, unter der das Frontend Keycloak erwartet, meldet Andy nach dem Login „Anmeldung fehlgeschlagen“ |
| Kafka-Adresse | Backends im Stack nutzen `kafka:9094`. Für Clients außerhalb des Stacks (Port 7094) teilt Kafka die Adresse aus `ANDY_KAFKA_HOST` mit. Standard: `localhost:7094`; auf dem Server z. B. `ANDY_KAFKA_HOST=andy.internal:7094` setzen, damit Entwicklungsrechner zugreifen können |
| Kafka | ein Knoten im KRaft-Modus (ohne ZooKeeper), feste `CLUSTER_ID` in der Stack-Datei, Daten im Volume `kafka-data` |
| Kafka-Sicherheit | TLS und SASL/SCRAM-SHA-512 auf `kafka:9094` und Port 7094; der Controller-Listener lauscht nur auf `localhost` im Container (ohne TLS). Zertifikat von step-ca (SANs `kafka`, `localhost`, `andy.internal`, 1 Jahr) über den Provisioner `kafka`, dessen Schlüssel mit `step_ca_password` geschützt ist |
| Kafka-Rechte | Je Service ein Benutzer (= Service-Name) mit ACLs: schreiben und Topics anlegen nur unter `andy_<service ohne andy->_` (`andy` selbst unter `andy_` und mit Präfix-Gruppe `andy`), lesen nur ausdrücklich freigegebene Topics, Consumer-Gruppe = Service-Name. Topics entstehen automatisch beim ersten Schreiben |
| Ports | Traefik 80/443, PostgreSQL 7432, Keycloak 7080, Kafka 7094 – auch bei lokaler Nutzung belegt Traefik 80 und 443 |

### Bekannte Fallstricke

- **Healthcheck von step-ca:** Der eingebaute Healthcheck des Images ruft `https://step-ca:9000` auf. Swarm trägt
  einen Service aber erst nach bestandenem Healthcheck ins DNS ein, dadurch wurde step-ca ständig neu gestartet.
  Die Stack-Datei überschreibt den Healthcheck daher mit `https://localhost:9000`.
- **Zeitzone:** Alle Container binden `/etc/localtime` vom Host ein. Getestet mit Europe/Berlin: Traefik, step-ca,
  PostgreSQL, Keycloak und Java in `amazoncorretto:25` liefern den richtigen Offset (z. B. `+01:00`).
  Java meldet als Zonen-ID allerdings einen gleichwertigen Alias (z. B. `Atlantic/Jan_Mayen` statt `Europe/Berlin`),
  weil die eingebundene Datei keinen Zonennamen enthält. Zeiten und Sommerzeit sind trotzdem korrekt;
  das ist bewusst so akzeptiert (kein zusätzliches `TZ`).
- **Kafka-Admin-Passwort:** Wird nur beim allerersten Start (leeres Volume `kafka-data`) übernommen. Spätere
  Änderungen am Secret `kafka_admin_password` wirken nicht automatisch.
- **Pflichtvariablen in Stack-Dateien:** Die Meldung in `${VAR:?Meldung}` darf keinen Bindestrich enthalten. Docker
  liest ihn sonst als Standardwert-Operator und setzt z. B. `andy:core image version` statt der Version ein.
  Prüfen lässt sich das mit `docker stack config -c … ` (zeigt die eingesetzten Werte).
- **Realm-Import:** Keycloak importiert `andy-realm.json` nur, wenn der Realm `andy` noch nicht existiert. Spätere
  Änderungen an der Datei wirken nicht auf eine bestehende Installation; sie müssen zusätzlich in der Admin-Konsole
  nachgezogen werden.
- **Geänderte Configs:** Swarm lehnt sie unter demselben Namen ab (`only updates to Labels are allowed`). `setup.sh` hängt deshalb eine
  Prüfsumme des Inhalts an den Namen (`ANDY_CONFIG_<NAME>`). Wer von Hand deployt, setzt nach einer Änderung der Datei einen neuen Wert,
  z. B. `export ANDY_CONFIG_KAFKA_INIT=2`.
- **Kafka-ACLs:** `kafka-init` ergänzt Benutzer und Rechte nur; entfernte Services oder Lese-Freigaben müssen
  von Hand mit `kafka-acls.sh --remove` entfernt werden.
- **Swarm-Load-Balancing:** Swarm nutzt für Service-IPs IPVS im Kernel. Fehlt es (z. B. in manchen Sandboxes
  oder Containern), schlagen Verbindungen mit `no route to host` fehl. Auf einem normalen Linux-Server ist IPVS
  vorhanden.

## Root-Zertifikat von step-ca

Im Stack stellt **step-ca** die Zertifikate für `andy.internal` und für Kafka aus.

- **Geräte** müssen dem Root-Zertifikat vertrauen (Browser, lokale Entwicklung).
- **Backends** lesen es **zur Laufzeit** aus der Docker-Config `andy_root_ca_v<n>` (`/step/certs/root_ca.crt`, read-only
  eingebunden) und nutzen es als PEM-Truststore für Kafka. Keycloak erreichen sie im Stack intern per HTTP
  (`jwk-set-uri`), dafür ist kein Truststore nötig. Ein eingechecktes Zertifikat oder ein Truststore im Image ist
  daher nicht nötig.

> Der **private Schlüssel** der CA verlässt step-ca nie.

Root-Zertifikat holen (einmalig nach der Initialisierung von step-ca und erneut, falls die CA neu aufgesetzt wird):

```bash
docker exec "$(docker ps -q -f name=andy_step-ca)" cat /home/step/certs/root_ca.crt > andy-root-ca.crt
```

Fingerprint prüfen und mit der Ausgabe von step-ca beim Initialisieren vergleichen:

```bash
openssl x509 -in andy-root-ca.crt -noout -subject -enddate -fingerprint -sha256
```

Anschließend auf allen Geräten installieren. Für die lokale Entwicklung von `andy` wird die Datei außerdem als
Kafka-Truststore genutzt (siehe [andy/README.md](andy/README.md)).

- **Neue CA:** Wird step-ca neu initialisiert, ändert sich das Root-Zertifikat. Dann das Kafka-Zertifikat neu
  erzeugen (Wartung), alle Services neu starten und das neue Root-Zertifikat auf allen Geräten installieren.

## Im Internet erreichbar machen (optional)

Andy lässt sich über einen Cloudflare Tunnel veröffentlichen, ohne einen Port am Router zu öffnen: Domain (`ANDY_DOMAIN`), Tunnel (`swarm/tunnel.yml`), Absicherung,
Release-Images (ghcr.io), Sicherung (`swarm/backup/`), Überwachung und Google-Anbindung (`docs/google-oauth.md`) stehen in [swarm/AGENTS.md](swarm/AGENTS.md); die Reihenfolge
und der Stand in TASK-54 (`backlog/`). Nichts davon ist bisher auf einem echten Server erprobt.

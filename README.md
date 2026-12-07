# Andy

Andy ist eine zentrale Anwendung zur Verwaltung des Alltags, betrieben im Heimnetz.
Architektur, Tech-Stack und Konventionen stehen in [AGENTS.md](AGENTS.md).

## Infrastruktur im Docker Swarm starten

Die Infrastruktur-Services (Traefik, step-ca, PostgreSQL, Keycloak) stehen in
[`swarm/infrastructure.yml`](swarm/infrastructure.yml), Kafka in [`swarm/kafka.yml`](swarm/kafka.yml),
`andy-core` in [`swarm/andy-core.yml`](swarm/andy-core.yml), die Element-Services in
[`swarm/andy-task.yml`](swarm/andy-task.yml), [`swarm/andy-alert.yml`](swarm/andy-alert.yml),
[`swarm/andy-note.yml`](swarm/andy-note.yml) und [`swarm/andy-appointment.yml`](swarm/andy-appointment.yml),
`andy-project` (Projekte) in [`swarm/andy-project.yml`](swarm/andy-project.yml),
`andy-mail` (E-Mail-Abruf) in [`swarm/andy-mail.yml`](swarm/andy-mail.yml), `andy-kafka` (fremde Kafka-Cluster als Quelle) in [`swarm/andy-kafka.yml`](swarm/andy-kafka.yml), `andy-graph` (Graph) in [`swarm/andy-graph.yml`](swarm/andy-graph.yml) und das Frontend in
[`swarm/frontend.yml`](swarm/frontend.yml). Alle werden im selben Stack `andy` deployt.

| Service | Image | Ports (veröffentlicht) |
|---|---|---|
| Traefik | `traefik:v3.7.19` | 80 (Umleitung auf HTTPS), 443 |
| step-ca | `smallstep/step-ca:0.30.2` | – (intern 9000) |
| PostgreSQL | `postgres:18.7` | 7432 |
| Keycloak | `quay.io/keycloak/keycloak:26.8.2` | 7080 (unter `/auth`) |
| Kafka | `apache/kafka:4.4.0` | 7094 |
| `andy-core` | `andy-core:${ANDY_CORE_VERSION}` (lokal gebaut) | – (über Traefik unter `/api/andy-core`) |
| `andy-task` | `andy-task:${ANDY_TASK_VERSION}` (lokal gebaut) | – (über Traefik unter `/api/andy-task`) |
| `andy-alert` | `andy-alert:${ANDY_ALERT_VERSION}` (lokal gebaut) | – (über Traefik unter `/api/andy-alert`) |
| `andy-note` | `andy-note:${ANDY_NOTE_VERSION}` (lokal gebaut) | – (über Traefik unter `/api/andy-note`) |
| `andy-appointment` | `andy-appointment:${ANDY_APPOINTMENT_VERSION}` (lokal gebaut) | – (über Traefik unter `/api/andy-appointment`) |
| `andy-project` | `andy-project:${ANDY_PROJECT_VERSION}` (lokal gebaut) | – (über Traefik unter `/api/andy-project`) |
| `andy-mail` | `andy-mail:${ANDY_MAIL_VERSION}` (lokal gebaut) | – (über Traefik unter `/api/andy-mail`) |
| `andy-kafka` | `andy-kafka:${ANDY_KAFKA_VERSION}` (lokal gebaut) | – (über Traefik unter `/api/andy-kafka`) |
| `andy-graph` | `andy-graph:${ANDY_GRAPH_VERSION}` (lokal gebaut) | – (über Traefik unter `/api/andy-graph`) |
| Frontend | `andy-frontend:${ANDY_FRONTEND_VERSION}` (lokal gebaut, nginx) | – (über Traefik unter `/`) |

### Schnellstart: `setup.sh`

```bash
./setup.sh                  # erster und jeder weitere Start
./setup.sh --reconfigure    # Einstellungen (KI-Anbieter, Kafka-Adresse, E-Mail-Konten, fremde Kafka-Cluster) neu abfragen
./setup.sh --no-build       # Images nicht bauen
```

Das Skript erledigt die Schritte unten selbst: Swarm initialisieren, alle Secrets anlegen (erzeugte Passwörter wie das
Keycloak-Admin-Passwort werden am Ende **einmal** angezeigt), KI-Anbieter je Lebensbereich und E-Mail-Konten abfragen
(API-Keys und Passwörter verdeckt), Images bauen, in der richtigen Reihenfolge deployen (step-ca, Kafka-Zertifikat,
dann alles), auf die Services warten, die Keycloak-Realms aktualisieren (`swarm/keycloak/configure.sh`, Schritt 11a), das
Root-Zertifikat nach `andy-root-ca.crt` exportieren und auf Wunsch das Andy-Konto und das Betreiber-Konto in Keycloak anlegen. Nicht geheime Antworten stehen in `.andy-setup.env` (nicht eingecheckt); Geheimnisse
liegen nur in Docker. Bereits vorhandene Secrets werden nie überschrieben; Docker-Secrets sind unveränderlich, die
API-Keys lassen sich daher nur durch Entfernen des Stacks und des Secrets ändern, die E-Mail-Konten über eine neue
Version (`--reconfigure`). Neu gebaute Images behalten ihren Tag (die Version aus der `pom.xml`) und Swarm startet einen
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
              kafka_admin_password kafka_andy_core_password kafka_andy_task_password \
              kafka_andy_alert_password kafka_andy_note_password kafka_andy_appointment_password \
              kafka_andy_project_password kafka_andy_mail_password kafka_andy_kafka_password kafka_andy_graph_password \
              kafka_andy_admin_password keycloak_andy_admin_client_secret; do
  openssl rand -base64 24 | tr -d '\n' | docker secret create "$secret" -
done
```

Die E-Mail-Konten für `andy-mail` als YAML-Datei mit App-Passwörtern und dem **Lebensbereich je Konto**
(`area: PERSONAL` oder `WORK`, Pflicht) anlegen (Aufbau und Einrichtung des Gmail-App-Passworts siehe
[andy-mail/README.md](andy-mail/README.md)) und als versioniertes Secret `mail_accounts_v<n>` speichern; die Datei
danach löschen:

```bash
docker secret create mail_accounts_v1 mail-accounts.yml && rm mail-accounts.yml
```

> [!IMPORTANT]
> **Update auf die Lebensbereiche:** Ein bestehendes Secret ohne `area` je Konto reicht nicht mehr – `andy-mail`
> startet dann nicht. Vor dem Deploy eine neue Version mit `area` anlegen und `ANDY_MAIL_ACCOUNTS_VERSION` erhöhen.
> Bestehende Eingaben, E-Mails und Elemente ordnen die Migrationen dem Bereich `WORK` zu.

Die API-Keys der KI-Anbieter je Lebensbereich für `andy-core` selbst eintragen (bei Ollama einen beliebigen
Platzhalter); beide Secrets sind Pflicht, auch wenn beide Bereiche denselben Anbieter nutzen:

```bash
printf '%s' '<api-key>' | docker secret create andy_core_ai_personal_api_key -
printf '%s' '<api-key>' | docker secret create andy_core_ai_work_api_key -
```

> [!IMPORTANT]
> **Update auf KI je Lebensbereich:** `SPRING_AI_MODEL_CHAT`, die `SPRING_AI_*`-Variablen, `ANDY_AI_API_KEY_PROPERTY`
> und das Secret `andy_core_ai_api_key` entfallen. Vor dem Deploy die beiden neuen Secrets anlegen und die
> Variablen `ANDY_AI_<BEREICH>_*` setzen (Schritt 4); das alte Secret danach mit `docker secret rm` entfernen.

Das Keycloak-Admin-Passwort vorher notieren bzw. selbst wählen, z. B.:

```bash
printf '%s' 'mein-passwort' | docker secret create keycloak_admin_password -
```

| Secret | Verwendung |
|---|---|
| `step_ca_password` | Passwort der CA-Schlüssel von step-ca und des Provisioners `kafka` |
| `postgres_password` | Superuser `postgres` |
| `keycloak_db_password` | DB-Benutzer `keycloak` (Datenbank `keycloak`) |
| `andy_db_password` | DB-Benutzer `andy` (Datenbank `andy`) |
| `keycloak_admin_password` | Keycloak-Bootstrap-Admin `admin` |
| `kafka_admin_password` | Kafka-Superuser `admin` (wird nur beim allerersten Start von Kafka übernommen) |
| `kafka_<service>_password` | Kafka-Benutzer je Service, z. B. `kafka_andy_core_password` für `andy-core` |
| `kafka_keystore_v<n>`, `kafka_keystore_password_v<n>` | TLS-Zertifikat von Kafka in Version `<n>` – erzeugt das Skript in Schritt 8 |
| `keycloak_andy_admin_client_secret` | Secret des Service-Kontos `andy-admin` im Realm `andy` (Version 1); `swarm/keycloak/configure.sh` setzt denselben Wert in Keycloak |
| `andy_core_ai_personal_api_key`, `andy_core_ai_work_api_key` | API-Key des KI-Anbieters je Lebensbereich für `andy-core` (bei Ollama ein Platzhalter) |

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

# andy-core: Version des lokal gebauten Images (siehe andy-core/pom.xml). Pflicht.
export ANDY_CORE_VERSION=0.0.1-SNAPSHOT

# andy-task: Version des lokal gebauten Images (siehe andy-task/pom.xml). Pflicht.
export ANDY_TASK_VERSION=0.0.1-SNAPSHOT

# andy-alert, andy-note, andy-appointment und andy-project: Versionen der lokal gebauten Images (siehe jeweilige pom.xml). Pflicht.
export ANDY_ALERT_VERSION=0.0.1-SNAPSHOT
export ANDY_NOTE_VERSION=0.0.1-SNAPSHOT
export ANDY_APPOINTMENT_VERSION=0.0.1-SNAPSHOT
export ANDY_PROJECT_VERSION=0.0.1-SNAPSHOT

# andy-mail: Version des lokal gebauten Images und aktuelle Version des Secrets mail_accounts_v<n>. Pflicht.
export ANDY_MAIL_VERSION=0.0.1-SNAPSHOT
export ANDY_MAIL_ACCOUNTS_VERSION=1
# andy-kafka: Version des Images und aktuelle Version des Secrets kafka_sources_v<n> (fremde Kafka-Cluster, siehe andy-kafka/README.md). Pflicht.
export ANDY_KAFKA_VERSION=0.0.1-SNAPSHOT
export ANDY_KAFKA_SOURCES_VERSION=1
# andy-graph: Version des lokal gebauten Images (siehe andy-graph/pom.xml). Pflicht.
export ANDY_GRAPH_VERSION=0.0.1-SNAPSHOT
# andy-mail: Verzeichnis dieses Rechners (absolut), in das das Outlook-Plugin E-Mails schreibt (siehe outlook-plugin/),
# und der Lebensbereich dieser E-Mails (PERSONAL oder WORK, Standard WORK). Das Verzeichnis muss existieren.
export ANDY_OUTLOOK_DIR=$HOME/andy-inbox/outlook
# export ANDY_OUTLOOK_AREA=WORK

# Frontend: Version des lokal gebauten Images (siehe frontend/package.json). Pflicht.
export ANDY_FRONTEND_VERSION=0.0.1

# Version 1, Betreiber: andy-admin (andy-admin/pom.xml) und admin-frontend (admin-frontend/package.json). Pflicht.
export ANDY_ADMIN_VERSION=0.0.1-SNAPSHOT
export ANDY_ADMIN_FRONTEND_VERSION=0.0.1

# andy-core: KI-Anbieter je Lebensbereich: Typ (ollama, anthropic oder openai) und Modell Pflicht,
# Basis-URL optional (sonst die Standard-Adresse des Typs). Jede Eingabe nutzt nur den Anbieter ihres Bereichs.
export ANDY_AI_PERSONAL_TYPE=anthropic
export ANDY_AI_PERSONAL_MODEL=<modell>
export ANDY_AI_WORK_TYPE=ollama
export ANDY_AI_WORK_MODEL=<modell>
export ANDY_AI_WORK_BASE_URL=http://<ollama-host>:11434
# export ANDY_AI_PERSONAL_BASE_URL=<url>
```

Nicht gesetzte Basis-URLs kommen leer im Container an; dann gilt die Standard-Adresse des Anbieter-Typs.

Die aktuell verwendete Zertifikat-Version zeigt `docker secret ls --filter name=kafka_keystore_v`
(höchste Version verwenden).

#### 5. Infrastruktur ohne Kafka deployen (First start only)

Kafka braucht ein Zertifikat von step-ca, das erst erzeugt werden kann, wenn step-ca läuft.
Deshalb beim ersten Start zunächst nur die Infrastruktur:

```bash
docker stack deploy -c swarm/infrastructure.yml andy
```

Dabei erzeugt step-ca seine CA (Root-Zertifikat, ACME-Provisioner `acme`), und PostgreSQL legt per Init-Skript
([`swarm/postgres/create-databases.sh`](swarm/postgres/create-databases.sh)) die Datenbanken `keycloak` und `andy` an.

#### 6. Auf step-ca warten und Traefik neu starten (First start only)

Traefik startet vor step-ca und bekommt dann noch kein Zertifikat für `andy.internal`.
Warten, bis step-ca `healthy` ist, dann Traefik neu starten:

```bash
until docker ps --filter name=andy_step-ca --filter health=healthy --quiet | grep -q .; do sleep 5; done
docker service update --force andy_traefik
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
./build.sh --skip-tests andy-core       # nur die genannten Projekte
./build.sh                              # alle Projekte mit Tests (Backends `./mvnw -pl <service> -am verify`, Frontend Lint und Coverage)
```

Projekte: `andy-core`, `andy-task`, `andy-alert`, `andy-note`, `andy-appointment`, `andy-project`, `andy-mail`, `andy-kafka`, `andy-graph`, `andy`, `andy-admin`, `frontend`, `admin-frontend`.
Getaggt wird mit der Version aus der jeweiligen `pom.xml` (zusätzlich `latest`) bzw. aus `frontend/package.json`;
diese Versionen gehören in die Variablen aus Schritt 4. Das Frontend-Image baut Node im Build-Container, ohne Tests
ist auf dem Server also kein Node nötig.

#### 10. Gesamten Stack deployen

```bash
docker stack deploy -c swarm/infrastructure.yml -c swarm/kafka.yml -c swarm/andy-core.yml -c swarm/andy-task.yml \
  -c swarm/andy-alert.yml -c swarm/andy-note.yml -c swarm/andy-appointment.yml -c swarm/andy-project.yml \
  -c swarm/andy-mail.yml -c swarm/andy-kafka.yml -c swarm/andy-graph.yml -c swarm/frontend.yml \
  -c swarm/andy-admin.yml -c swarm/admin-frontend.yml andy
```

Beim ersten Start von Kafka legt das Startskript ([`swarm/kafka/start.sh`](swarm/kafka/start.sh)) den Superuser
`admin` an. Der Service `kafka-init` ([`swarm/kafka/init.sh`](swarm/kafka/init.sh)) legt bei jeder Änderung seiner
Konfiguration die Benutzer und ACLs aller Services aus `ANDY_KAFKA_SERVICES` in `swarm/kafka.yml` an.

#### 11. Prüfen

```bash
docker service ls
docker service logs andy_kafka-init
docker service logs andy_andy-core
docker service logs andy_andy-task
docker service logs andy_andy-alert
docker service logs andy_andy-note
docker service logs andy_andy-appointment
docker service logs andy_andy-project
docker service logs andy_andy-mail
docker service ps andy_frontend
```

- Alle Services zeigen `1/1`. Ausnahme: `kafka-init` beendet sich nach getaner Arbeit und zeigt dann `0/1`.
- Das Log von `kafka-init` endet mit `Kafka users and ACLs are up to date.`
- Das Log von `andy-core` enthält `Started Application`; `https://andy.internal/api/andy-core/actuator/health`
  meldet `UP`. Ebenso `andy-task`, `andy-alert`, `andy-note`, `andy-appointment`, `andy-project`, `andy-mail`, `andy-kafka` und `andy-graph` unter
  `https://andy.internal/api/<service>/actuator/health`.
- `https://andy.internal/` leitet zur Anmeldung bei Keycloak weiter und zeigt danach Andy.
- `https://admin.andy.internal/` leitet zur Anmeldung im Realm `andy-admin` weiter und zeigt danach die Mandanten.

#### 11a. Keycloak-Realms aktualisieren (jeder Start)

Keycloak importiert eine Realm-Datei nur, wenn es den Realm noch nicht gibt. Was später in
[`swarm/keycloak/andy-realm.json`](swarm/keycloak/andy-realm.json) dazukam (Client `andy-admin` mit Service-Konto, Mapper
und Attribut `andy_tenants`), das Secret des Clients `andy-admin` und die öffentliche Adresse des Realms `andy-admin`
setzt [`swarm/keycloak/configure.sh`](swarm/keycloak/configure.sh) (idempotent, braucht `jq`). Die beiden Secrets liest
man aus den laufenden Containern:

```bash
swarm/keycloak/configure.sh http://localhost:7080/auth \
  "$(docker exec "$(docker ps -q -f name=andy_keycloak | head -n 1)" cat /run/secrets/keycloak_admin_password)" \
  "$(docker exec "$(docker ps -q -f name=andy_andy-admin | head -n 1)" cat /run/secrets/app.keycloak.client-secret)" \
  https://admin.andy.internal/auth
```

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
docker stack deploy -c swarm/infrastructure.yml -c swarm/kafka.yml -c swarm/andy-core.yml -c swarm/andy-task.yml \
  -c swarm/andy-alert.yml -c swarm/andy-note.yml -c swarm/andy-appointment.yml -c swarm/andy-project.yml \
  -c swarm/andy-mail.yml -c swarm/andy-kafka.yml -c swarm/andy-graph.yml -c swarm/frontend.yml \
  -c swarm/andy-admin.yml -c swarm/admin-frontend.yml andy
```

Alte Versionen können danach mit `docker secret rm kafka_keystore_v1 kafka_keystore_password_v1` entfernt werden.

**Bestehende Installation um einen Service erweitern** (`andy-task`, `andy-alert`, `andy-note`, `andy-appointment`, `andy-project`, `andy-mail`, `andy-kafka`, `andy-graph`): einmalig
das Secret anlegen, die Versions-Variable setzen (Schritt 4), das Image bauen (Schritt 9) und neu deployen
(Schritt 10), z. B.:

```bash
for service in task alert note appointment project mail kafka; do
  docker secret inspect "kafka_andy_${service}_password" > /dev/null 2>&1 ||
    openssl rand -base64 24 | tr -d '\n' | docker secret create "kafka_andy_${service}_password" -
done
```

Für `andy-mail` zusätzlich das Secret `mail_accounts_v<n>` mit den Konten anlegen (Schritt 3).

**Neuen Service an Kafka anbinden:**

1. Secret `kafka_<service>_password` anlegen (Bindestriche als `_`, z. B. `kafka_andy_mail_password`).
2. In `swarm/kafka.yml` beim Service `kafka-init` eine Zeile in `ANDY_KAFKA_SERVICES` ergänzen
   (`<service>: <Topics, die er lesen darf>`) und das Secret unter `secrets` eintragen (Service und Datei-Ende).
   Zu den lesbaren Topics gehören auch das eigene Retry-Topic und DLT (z. B. `andy_task_task_retry`,
   `andy_task_dlt`); `kafka-init` legt alle lesbaren Topics an, falls sie noch fehlen.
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
| Kafka-Rechte | Je Service ein Benutzer (= Service-Name) mit ACLs: schreiben und Topics anlegen nur unter `andy_<service ohne andy->_`, lesen nur ausdrücklich freigegebene Topics, Consumer-Gruppe = Service-Name. Topics entstehen automatisch beim ersten Schreiben |
| Ports | Traefik 80/443, PostgreSQL 7432, Keycloak 7080, Kafka 7094 – auch bei lokaler Nutzung belegt Traefik 80 und 443 |

### Bekannte Fallstricke

- **Erster Start:** Traefik startet vor step-ca und bekommt dann noch kein Zertifikat – deshalb Schritt 6.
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
  liest ihn sonst als Standardwert-Operator und setzt z. B. `andy-core:core image version` statt der Version ein.
  Prüfen lässt sich das mit `docker stack config -c … ` (zeigt die eingesetzten Werte).
- **Realm-Import:** Keycloak importiert `andy-realm.json` nur, wenn der Realm `andy` noch nicht existiert. Spätere
  Änderungen an der Datei wirken nicht auf eine bestehende Installation; sie müssen zusätzlich in der Admin-Konsole
  nachgezogen werden. Außerdem lehnt Swarm geänderte Configs ab (`only updates to Labels are allowed`): Dann in
  `swarm/infrastructure.yml` den Config-Namen ändern (z. B. `keycloak_andy_realm_v2`).
- **Kafka-ACLs:** `kafka-init` ergänzt Benutzer und Rechte nur; entfernte Services oder Lese-Freigaben müssen
  von Hand mit `kafka-acls.sh --remove` entfernt werden.
- **Swarm-Load-Balancing:** Swarm nutzt für Service-IPs IPVS im Kernel. Fehlt es (z. B. in manchen Sandboxes
  oder Containern), schlagen Verbindungen mit `no route to host` fehl. Auf einem normalen Linux-Server ist IPVS
  vorhanden.

## Root-Zertifikat von step-ca

Im Stack stellt **step-ca** die Zertifikate für `andy.internal` und für Kafka aus.

- **Geräte** müssen dem Root-Zertifikat vertrauen (Browser, lokale Entwicklung).
- **Backends** lesen es **zur Laufzeit** aus dem step-ca-Volume (`/step/certs/root_ca.crt`, read-only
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

Anschließend auf allen Geräten installieren. Für die lokale Entwicklung von `andy-core` wird die Datei außerdem als
Kafka-Truststore genutzt (siehe [andy-core/README.md](andy-core/README.md)).

- **Neue CA:** Wird step-ca neu initialisiert, ändert sich das Root-Zertifikat. Dann das Kafka-Zertifikat neu
  erzeugen (Wartung), alle Services neu starten und das neue Root-Zertifikat auf allen Geräten installieren.

# andy-kafka

Quelle **Kafka** (Port 7088, Produktion unter `/api/andy-kafka`).
Konventionen, Tech-Stack und Betrieb stehen in [AGENTS.md](../AGENTS.md).

## Zweck

`andy-kafka` liest die **Dead-Letter-Topics fremder Kafka-Cluster** (Topics, die auf `dlt` enden) und macht aus jeder
Nachricht eine **Warnung** in `andy-alert`:

```
fremde Cluster (…dlt) ──► andy-kafka ──► andy_kafka_alert (Andys Kafka) ──► andy-alert (Warnung)
```

Anders als die übrigen Quellen geht der Weg **nicht über `andy-core`**: Eine Nachricht in einem Dead-Letter-Topic ist
schon eine Fehlermeldung und braucht keine KI-Einordnung. `andy-alert` liest `andy_kafka_alert` direkt.

1. Der `ClusterScheduler` fragt alle Cluster im Abstand `app.sources.poll-interval` (Standard 5 s) ab, einen
   Consumer je Cluster, der zwischen den Abfragen offen bleibt. Er **liest nur** (Gruppe `andy-kafka`), der fremde
   Cluster wird nicht verändert.
2. Eine **neue Gruppe beginnt am Ende der Topics**: ältere Nachrichten werden nie nachgeholt. Neue Topics, die zum
   Muster passen, werden nach höchstens 30 s gefunden.
3. Jede Nachricht wird als `KafkaAlertEventDto` auf `andy_kafka_alert` veröffentlicht; **erst danach** wird die
   Leseposition bestätigt. Schlägt etwas fehl, wird dieselbe Nachricht später noch einmal gelesen; die ID ist aus
   Cluster, Topic, Partition und Offset fest, `andy-alert` legt daraus nur **eine** Warnung an.
4. Fehler (Cluster nicht erreichbar, Anmeldung abgelehnt, Veröffentlichen fehlgeschlagen) stehen am Cluster:
   `status = FAILED`, `failures` und `lastError`; die nächste erfolgreiche Abfrage setzt `OK`.

## Warum ein eigener Consumer und kein `@KafkaListener`

Die Nachrichten werden nicht mit einem Spring-Kafka-Listener-Container verarbeitet (so wie in den übrigen Services),
sondern mit einem eigenen `KafkaConsumer` je Cluster, den der `ClusterScheduler` abfragt. Entschieden und bewusst so
gelassen, weil:

- die Cluster erst zur Laufzeit in der Konfiguration stehen, jeder mit eigener Adresse und eigenen Zugangsdaten; ein
  `@KafkaListener` ist an die eine statische Spring-Kafka-Verbindung gebunden,
- jeder Cluster im Frontend ein- und ausgeschaltet werden kann und seinen Zustand (`OK`/`FAILED`, letzter Fehler) in der
  Datenbank hat, und
- die Leseposition erst nach dem Veröffentlichen auf `andy_kafka_alert` bestätigt wird.

**Wichtig beim Ändern:** Ein Kafka-Consumer darf nur von **einem** Thread benutzt werden. Deshalb öffnen, abfragen,
bestätigen und schließen nur der Scheduler-Thread (`ClusterClient`); das Ausschalten per REST ändert nur den Schalter in
der Datenbank, der nächste Abruf schließt dann den Consumer.

## Ein- und ausschalten

Jeder Cluster lässt sich im Frontend (**Kafka-Quellen**) ein- und ausschalten (`PUT /clusters/{name}/enabled`). Der
Schalter steht in der Datenbank von `andy-kafka`; neu eingerichtete Cluster sind eingeschaltet. Ein abgeschalteter
Cluster wird nicht gelesen. Beim Einschalten macht er **nach der letzten bestätigten Position** weiter, Nachrichten aus
der Zeit dazwischen kommen also noch an.

## Cluster einrichten

Cluster stehen unter `app.sources.clusters.<name>` mit `bootstrap-servers`, `area` (Lebensbereich aller Warnungen des
Clusters: `PERSONAL` oder `WORK`, **Pflicht** – ohne startet `andy-kafka` nicht) und optional `topic-pattern` (regulärer
Ausdruck, Standard `.*dlt$`) und `properties` (Kafka-Client-Einstellungen, z. B. für Anmeldung und TLS).

```yaml
app:
  sources:
    clusters:
      partner:
        bootstrap-servers: "kafka.partner.example:9093"
        area: WORK
        properties:
          security.protocol: SASL_SSL
          sasl.mechanism: SCRAM-SHA-512
          sasl.jaas.config: "org.apache.kafka.common.security.scram.ScramLoginModule required username=\"andy\" password=\"<passwort>\";"
      daheim:
        bootstrap-servers: "nas.example:9092"
        area: PERSONAL
        topic-pattern: "errors-.*"
```

- **Anmeldung:** Das Verfahren (`sasl.mechanism`) und das Anmeldemodul müssen zu dem passen, was der fremde Cluster erlaubt:
  `SCRAM-SHA-512` und `SCRAM-SHA-256` mit `ScramLoginModule`, `PLAIN` mit `PlainLoginModule`. `setup.sh` fragt
  Verfahren (Standard `SCRAM-SHA-512`) und Verbindung ab (mit TLS = `SASL_SSL`, Standard, oder ohne TLS = `SASL_PLAINTEXT`).
  Meldet der Cluster, dass das Verfahren nicht erlaubt ist (z. B. „mechanism PLAIN not enabled … enabled mechanisms are
  [SCRAM-SHA-512]“), steht das als Fehler am Cluster; dann mit `./setup.sh --reconfigure` eine neue Version der Cluster
  anlegen. Ein privates Zertifikat des fremden Clusters (TLS) muss über `properties` (`ssl.truststore.*`) bekannt gemacht werden.
- **Produktion:** Die Datei ist das Docker Secret `kafka_sources_v<n>` (Auswahl über `ANDY_KAFKA_SOURCES_VERSION`),
  eingebunden als `/run/secrets/kafka-sources.yml`. `setup.sh` fragt die Cluster ab und legt das Secret an
  (ohne Cluster: `clusters: {}`, der Service liest dann nichts). Ein neuer oder geänderter Cluster: neue Version
  anlegen (`./setup.sh --reconfigure`), deployen, die alte Version danach mit `docker secret rm` entfernen. Die
  Zugangsdaten stehen **nur** im Secret; die REST-API und das Frontend zeigen sie nie.
- **Lokal:** `andy-kafka/kafka-sources.yml` (steht in `.gitignore`, nie einchecken).

## Veröffentlichte Nachricht

| Feld | Inhalt |
|---|---|
| `id` | fest aus Cluster, Topic, Partition und Offset (zugleich der Schlüssel der Kafka-Nachricht) |
| `cluster`, `area` | Name des Clusters in der Konfiguration und sein Lebensbereich |
| `topic`, `partition`, `offset`, `timestamp`, `key` | die Nachricht im fremden Cluster |
| `value`, `valueTruncated` | Inhalt als Text, gekürzt auf `app.sources.max-value-length` (Standard 2.000 Zeichen) |
| `originalTopic`, `exceptionClass`, `exceptionMessage` | aus den DLT-Kopfzeilen von Spring Kafka (`kafka_dlt-original-topic`, `kafka_dlt-exception-fqcn`, `kafka_dlt-exception-message`), falls vorhanden |

Veröffentlichte Events: [kafka-api.yaml](kafka-api.yaml) (Kopie für `andy-alert` unter
`../andy-alert/src/main/resources/kafka-api/andy-kafka.yaml`).

## Die Warnung in `andy-alert`

Titel = Topic, Meldung = `Exception-Klasse: Fehlertext`, `Topic: <Ursprungstopic>` und der Inhalt (mit „…“, wenn
gekürzt), betroffenes System = Cluster, Schwere `WARNING` (ein Dead-Letter-Eintrag ist ein Fehler, davon kann es aber
viele geben), Herkunft `KAFKA` mit Cluster und Topic, Quelle `KAFKA`.

## REST-API

Spezifikation: [openapi.yaml](openapi.yaml).

| Methode und Pfad | Zweck |
|---|---|
| `GET /clusters` | Alle eingerichteten Cluster mit Bereich, Servern, Topic-Muster, Schalter und Zustand (ohne Zugangsdaten) |
| `PUT /clusters/{name}/enabled` | Cluster ein- oder ausschalten (`{"enabled": true}`); `404`, wenn der Cluster nicht eingerichtet ist |

Kein Push: das Frontend lädt die Liste alle 10 Sekunden neu.

## Konfiguration

| Property | Bedeutung |
|---|---|
| `app.kafka.topics.alert` | Ausgang `andy_kafka_alert` |
| `app.sources.poll-interval` | Abstand zwischen zwei Abfragen (Standard 5 s) |
| `app.sources.poll-timeout` | Wartezeit einer Abfrage auf Nachrichten (Standard 1 s) |
| `app.sources.max-value-length` | Längere Inhalte werden gekürzt (Standard 2.000) |
| `app.sources.clusters.<name>.*` | Cluster, siehe oben |
| `app.cors.allowed-origins` | Ursprünge des Frontends |

## Betrieb

- **Stack:** [`swarm/andy-kafka.yml`](../swarm/andy-kafka.yml), Image `andy-kafka:${ANDY_KAFKA_VERSION}`.
- **Secrets:** `andy_db_password` (`spring.datasource.password`), `kafka_andy_kafka_password` (`app.kafka.password`),
  `kafka_sources_v<n>` (Cluster).
- **Kafka:** Benutzer `andy-kafka`; schreibt `andy_kafka_*`, liest auf Andys Kafka nichts.
- **Netz:** braucht ausgehende Verbindungen zu den fremden Clustern.

## Entwicklung

```bash
# aus dem Hauptverzeichnis des Repositorys
./mvnw -pl andy-kafka -am verify               # bauen, testen (zweiter Kafka als fremder Cluster per Testcontainers), Coverage prüfen
./mvnw -pl andy-kafka -am verify -Popenapi     # openapi.yaml und kafka-api.yaml (samt Kopie für andy-alert) neu erzeugen
./mvnw -pl andy-kafka -am package jib:dockerBuild
```

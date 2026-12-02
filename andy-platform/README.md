# andy-platform

Bibliothek (Maven-Modul, kein Service, kein Docker-Image) mit dem, was **Server- und lokale Ausgabe** von Andy gemeinsam haben.
Hintergrund und Plan: [LOCAL.md](../LOCAL.md) (nur bei Fragen zur lokalen Ausgabe lesen).

## Inhalt

- **Modus** (`andy.mode`, `server` oder `local`; Standard `server`): `AndyMode` und `AndyProperties`, registriert über die
  Auto-Konfiguration `AndyPlatformAutoConfiguration`. Die Implementierungen von Ereignisbus, Authentifizierung und Konfiguration
  richten sich danach.
- **Ereignisbus** (`de.kirchrath.andy.platform.events`):
  - `EventPublisher.publish(topic, key, event)` sendet ein Event und kehrt zurück, wenn es angenommen ist; ein Fehler erreicht
    den Aufrufer. Server-Ausgabe: `KafkaEventPublisher` (Standard bei `andy.mode=server`, über die Auto-Konfiguration
    `EventBusAutoConfiguration`, wenn der Service keinen eigenen `EventPublisher` hat). Die lokale Ausgabe bringt ihren eigenen mit.
  - `@EventHandler(topics = …, properties = …)` an einer Methode, deren Parameter das Event ist. In der Server-Ausgabe ist es ein
    `@KafkaListener` (zusammengesetzte Annotation; Retry- und Dead-Letter-Topics bleiben je Service in `KafkaConfig`); `properties`
    sind Verbraucher-Eigenschaften wie der Java-Typ der Events und gelten nur dort.
- **Ereignisbus im Prozess** (`de.kirchrath.andy.platform.events.local`, nur bei `andy.mode=local` und mit einer `DataSource`;
  Auto-Konfiguration `LocalEventBusAutoConfiguration`):
  - **Dauerhaft in der Datenbank:** Das Log liegt im eigenen Schema `andy_events` (Tabellen `event_log`, `event_offset`,
    `event_dead_letter`, beim Start angelegt, unabhängig vom Schema der Services). `LocalEventPublisher` schreibt jedes Event als
    Zeile (in einer eigenen Transaktion) und weckt die Handler.
  - **Handler:** `EventHandlerRegistrar` findet die Methoden mit `@EventHandler` aller Beans; je Methode läuft ein Handler
    (`LocalEventConsumer`, virtueller Thread im `LocalEventDispatcher`), der die Events seiner Topics **in der Reihenfolge des
    Veröffentlichens** abarbeitet und seine Position merkt. Der Name (`<Bean>#<Methode>(<Ereignis>)`) bleibt zwischen Starts
    gleich; ein **neuer Handler liest das ganze Log von vorn** (z. B. `andy-graph` baut sich so neu auf).
  - **Zustellung:** mindestens einmal (nach einem Absturz zwischen Verarbeiten und Merken kommt das Event erneut; die Services
    prüfen die Version des Elements). Ein Handler, der fehlschlägt, wird wiederholt (`andy.events.retries`, Standard 10, Wartezeit
    `andy.events.retry-delay`, Standard 10 s, wie die Retry-Topics des Servers); danach landet das Event in `event_dead_letter` und der
    Handler macht mit dem nächsten weiter. `andy.events.poll-interval` (Standard 1 s) ist die längste Wartezeit ohne Weckruf.
  - **Grenzen:** Die Services veröffentlichen nach dem Commit ihrer Änderung; stürzt der Prozess zwischen Commit und Schreiben des
    Events ab, geht dieses Event verloren (kein Outbox in derselben Transaktion). Das Log wird noch nicht aufgeräumt. Jeder Handler
    hat seinen eigenen Abnehmer; zwei Handler auf demselben Topic bekommen beide jedes Event (bei Kafka teilen sie sich eine Gruppe).
- **Tests:** `EventBusContract` (Veröffentlichen, Themen, Reihenfolge) läuft gegen **beide** Umsetzungen
  (`KafkaEventBusContractTest` mit Kafka, `LocalEventBusContractTest` mit PostgreSQL, jeweils per Testcontainers).
- **Authentifizierung** (`de.kirchrath.andy.platform.security`, Auto-Konfiguration `AndySecurityAutoConfiguration`): Die Services
  haben keine eigene `SecurityConfig` mehr.
  - `andy.mode=server`: JWT von Keycloak (Resource Server), Regeln wie bisher: `/v3/api-docs*`, Swagger und `/actuator/health`
    offen, alles andere angemeldet, CORS aus `app.cors.allowed-origins`, ohne CSRF und Sitzung; hat der Service `app.websocket.endpoint`,
    wird das Token **nur dort** auch als Query-Parameter `access_token` gelesen.
  - `andy.mode=local`: ein Benutzer, das Token der laufenden Anwendung (`andy.security.local-token`, von der Hülle je Start
    vergeben; ohne Angabe denkt sich die Anwendung eines aus und schreibt es ins Log, nur für die Entwicklung) im Header
    `Authorization: Bearer …` (am WebSocket auch als `access_token`); ohne Token `401`. Zusätzlich lässt `LocalHostFilter` nur
    Anfragen mit `Host` des eigenen Rechners und eigener oder erlaubter `Origin` durch (sonst `403`: Schutz vor DNS-Rebinding und
    fremden Webseiten).
  - Ein Service mit besonderen Regeln definiert seine eigene `SecurityFilterChain` (die der Plattform tritt dann zurück).
- **KI** (`ai/`, nur aktiv, wenn Spring AI im Klassenpfad ist; genutzt von `andy-core` und `andy-ask`): `AiProviders` liefert den
  Anbieter je Lebensbereich (Name `PERSONAL`/`WORK`), `ChatModelFactory` baut das Modell, `AreaChatClients` je Bereich einen
  `ChatClient`. Die Server-Ausgabe liest die Anbieter aus `app.ai` (`PropertiesAiProviders`, der Start schlägt fehl, wenn ein
  Bereich keinen hat); die lokale liest die Wahl des Nutzers aus dem gemeinsamen Schema `andy_ai` (`JdbcAiProviders`; `andy-core`
  schreibt, alle lesen) und den API-Schlüssel aus dem `SecretStore` (`ai.<BEREICH>`). Fehlt Wahl oder Schlüssel, ist der Bereich
  „nicht eingerichtet“ (`isConfigured`).
- **Konfiguration der Mail-Konten** liegt in `andy-mail` hinter der Schnittstelle `MailSources` (IMAP-Konten und Verzeichnisse,
  nur dort gebraucht): `PropertiesMailSources` (Server) bzw. eigene Beans (lokal, Stufe 3 in LOCAL.md).

## Verwendung

Ein Service bindet das Modul in seiner `pom.xml` ein (`de.kirchrath.andy:andy-platform:${project.version}`). Gebaut wird im
Hauptverzeichnis mit dem Reaktor: `./mvnw -pl andy-task -am verify` baut den Service und `andy-platform`.

```bash
./mvnw -pl andy-platform verify   # Tests, Abdeckung von 100 % prüfen
```

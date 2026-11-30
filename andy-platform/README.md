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
- Geplant (siehe LOCAL.md, Stufe 1): **Ereignisbus im Prozess** (lokale Ausgabe, dauerhaft in der Datenbank), **Authentifizierung**
  (JWT/Keycloak und lokales Token), **Konfiguration der KI und der Mail-Konten**.

## Verwendung

Ein Service bindet das Modul in seiner `pom.xml` ein (`de.kirchrath.andy:andy-platform:${project.version}`). Gebaut wird im
Hauptverzeichnis mit dem Reaktor: `./mvnw -pl andy-task -am verify` baut den Service und `andy-platform`.

```bash
./mvnw -pl andy-platform verify   # Tests, Abdeckung von 100 % prüfen
```

# andy-platform

Bibliothek (Maven-Modul, kein Service, kein Docker-Image) mit dem, was **Server- und lokale Ausgabe** von Andy gemeinsam haben.
Hintergrund und Plan: [LOCAL.md](../LOCAL.md) (nur bei Fragen zur lokalen Ausgabe lesen).

## Inhalt

- **Modus** (`andy.mode`, `server` oder `local`; Standard `server`): `AndyMode` und `AndyProperties`, registriert über die
  Auto-Konfiguration `AndyPlatformAutoConfiguration`. Die Implementierungen von Ereignisbus, Authentifizierung und Konfiguration
  richten sich danach.
- Geplant (siehe LOCAL.md, Stufe 1): **Ereignisbus** (`EventPublisher`, `@EventHandler`; Kafka und im Prozess),
  **Authentifizierung** (JWT/Keycloak und lokales Token), **Konfiguration der KI und der Mail-Konten**.

## Verwendung

Ein Service bindet das Modul in seiner `pom.xml` ein (`de.kirchrath.andy:andy-platform:${project.version}`). Gebaut wird im
Hauptverzeichnis mit dem Reaktor: `./mvnw -pl andy-task -am verify` baut den Service und `andy-platform`.

```bash
./mvnw -pl andy-platform verify   # Tests, Abdeckung von 100 % prüfen
```

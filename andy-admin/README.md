# andy-admin

Verwaltung der Mandanten von **Version 1** durch den Betreiber (siehe [V1.md](../V1.md)). **Im Aufbau** (Schritt 2, TASK-25).
Läuft nur in der Server-Ausgabe; die lokale Ausgabe legt Mandanten in `andy` selbst an.

## Aufbau

- Ein Service nach [docs/java-conventions.md](../docs/java-conventions.md), Paket `de.kirchrath.andy.admin`; der
  `ArchitectureTest` prüft die Schichten (leere Regeln sind erlaubt, solange eine Schicht noch fehlt).
- **Kein `platform`:** Ereignisbus ist Spring Kafka direkt (`KafkaTemplate`, `@KafkaListener`), die Sicherheit steht in
  `SecurityConfig` (Resource-Server des Betreiber-Realms **`andy-admin`**; ohne Token nur Health und API-Doku).
- Eigenes Schema `andy_admin` (Flyway) in der Andy-Datenbank.

## Konfiguration

| Thema | Wert |
|---|---|
| Port | 7092, Pfad `/api/andy-admin` |
| Realm | `andy-admin` (lokal `http://localhost:7080/auth/realms/andy-admin`) |
| CORS | `app.cors.allowed-origins` (kommt mit dem Frontend `admin-frontend/`, Teilschritt e) |
| Issuer in Produktion | kommt mit der Adresse des Betreibers im Stack (Teilschritt f); bis dahin nur `jwk-set-uri` |

## Betrieb

```bash
./mvnw -pl andy-admin -am verify                 # bauen, testen, Coverage
./mvnw -pl andy-admin -am package jib:dockerBuild # Image andy-admin:<version> und :latest
```

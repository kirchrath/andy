# Regeln für Java-Services

Gelten für alle Backends (`andy-*`). Die übrigen Arbeitsregeln und die gemeinsame Architektur stehen in
[AGENTS.md](../AGENTS.md).

## Package-Struktur

Im Haupt-Package (z. B. `de.kirchrath.andy.core`) liegt **nur** `Application.java`. Alle weiteren Klassen liegen
in diesen Sub-Packages:

| Package | Inhalt |
|---|---|
| `config` | Konfigurationen |
| `inbound` | Handler und Controller |
| `data.entity` | Entities (Records) |
| `data.repository` | Spring-Data-JDBC-Repositories |
| `dto` | DTOs (Records) |
| `converter` | Converter (`@Component`, `<X>Converter`) und MapStruct-Mapper (`<X>Mapper`) zwischen `data` und `dto` |
| `exception` | Exceptions |
| `outbound` | Clients zu externen Systemen |
| `services` | **die komplette Logik** des Systems, in `@Component`- oder `@Service`-Klassen |

## Entities

- ORM ist **Spring Data JDBC**; Entities sind **Records**.
- Jede Entity hat: `id` (**`UUID`**), `createdDate` und `lastModifiedDate` (**`OffsetDateTime`**) sowie
  `version` (**`Long`**).
  Diese Felder werden **per Annotation oder per Lifecycle-Event** gesetzt, nie manuell in der Fachlogik.
  - **ID:** Jede Entity implementiert **`EntityWithId<T>`** (`data.entity`) mit `id()` und `withId(UUID)`
    (liefert eine Kopie mit neuer ID). Der zentrale Listener **`EntityIdCallback`** (`config`,
    `BeforeConvertCallback`) setzt vor dem Speichern per `UuidProvider` eine neue ID, wenn `id()` `null` ist.
  - **Audit-Felder:** `@CreatedDate`, `@LastModifiedDate` (Auditing mit dem `TimeProvider`) und `@Version`.
- **Enums** für Entities und DTOs sind **getrennt** (z. B. `AndyElementType` in `data.entity`,
  `AndyElementTypeDto` in `dto`) und werden über Converter aufeinander abgebildet (siehe unten).
- **Enums** werden in der Datenbank als **String** gespeichert. Die erlaubten Werte werden **nicht** als
  Constraint in der Migration gepflegt.

## Converter und Architekturregeln

- **`data` und `dto` kennen sich nicht:** Nichts in `data` darf auf `dto` referenzieren und umgekehrt.
- Abbildungen zwischen beiden erledigen **Converter-Komponenten** im Package **`converter`**:
  - `<X>Converter` – `@Component`, wird von `services` genutzt und kann zusätzliche Logik kapseln.
  - `<X>Mapper` – MapStruct-Interface mit `@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)`,
    wird nur vom zugehörigen Converter genutzt.
  - Converter fallen unter die 100-%-Abdeckung; ausgenommen sind nur die von MapStruct generierten
    `*MapperImpl`-Klassen (enthalten bei Enums einen unerreichbaren `default`-Zweig).
- **ArchUnit-Tests in allen Services:** Jeder Service hat einen **`ArchitectureTest`** im Haupt-Testpaket
  (`@AnalyzeClasses` auf das Basispaket, ohne Testklassen). Architekturregeln werden dort als `@ArchTest`-Methoden
  nach dem üblichen Test-Namensschema und mit given/when/then ergänzt.
  Bisherige Regeln: `data` → `dto` verboten, `dto` → `data` verboten sowie die Regeln aus
  [Service-Schichten und Transaktionen](#service-schichten-und-transaktionen).

## Service-Schichten und Transaktionen

- **`<X>DomainService`** (Package `services`, `@Transactional`) ist die **Transaktionsgrenze**. Er darf nur von
  `<X>ApplicationService`s aufgerufen werden.
- **`<X>ApplicationService`** (Package `services`) **leitet nur weiter** und enthält **keine Logik**; er existiert
  als Schicht für spätere Kompositionen. Je Anwendungsfall (öffentliche Methode) ruft er **genau eine**
  DomainService-Methode auf. Als Felder (per Konstruktor injiziert) hat er **nur DomainServices**. Parameter und
  Rückgabetypen (inkl. generischer Typargumente) sind nur DTO-artige Typen: `dto`, `java.*`, primitive Typen sowie
  Spring Datas `Pageable` und `Page` – **keine Entities**. Scheduler arbeiten daher z. B. mit IDs.
- Die **Logik** liegt im DomainService. Aufrufe externer Systeme (z. B. KI-Anbieter) kapseln Clients im Package
  `outbound`, die der DomainService nutzt (der Aufruf läuft damit innerhalb der Transaktion).
- ApplicationServices werden **nur** von Handlern und Controllern (`inbound`) sowie von Schedulern
  (**`<X>Scheduler`** im Package `services`) aufgerufen.
- **Repositories** dürfen nur von DomainServices und von Komponenten niedrigerer Hierarchie genutzt werden; diese
  Komponenten tragen **`@Transactional(propagation = Propagation.MANDATORY)`**, damit sie nur innerhalb einer
  offenen Transaktion laufen.
- **Keine eigenen Queries** (`@Query`), wenn es mit normalen Repository-Methoden (abgeleitete Methoden, `Limit`,
  `Sort`, `Pageable`) oder per Criteria/`JdbcAggregateTemplate` realisierbar ist.
- Alle Regeln dieses Abschnitts sind im `ArchitectureTest` abgesichert.

## Fehlerbehandlung

- **Kafka-Handler (Consumer):** Exceptions, die bis zum Handler gelangen, werden über ein **Retry-Topic**
  wiederholt. Anzahl der Wiederholungen je Topic konfigurierbar, **Standard 10**. Danach landet das Event auf einem
  **Dead-Letter-Topic** – je Ursprungstopic konfigurierbar, Standard ist ein gemeinsames DLT je Service
  (Namen siehe Topic-Namen). Umsetzung mit dem ersten Kafka-Consumer eines Services.
  - Umgesetzt über die **nicht blockierenden Retry-Topics** von Spring Kafka (`RetryTopicConfiguration` aus
    `app.kafka.retry.retries` und `app.kafka.retry.delay`, feste Wartezeit, **ein** Retry-Topic). Die Topic-Namen
    kommen per eigener `RetryTopicNamesProviderFactory` aus `app.kafka.topics` statt aus Springs Suffixen
    (Vorlage: `andy-admin`, `config/KafkaConfig`).
  - Nicht lesbare Events (`ErrorHandlingDeserializer`) gehen **ohne Wiederholung direkt** ins DLT.
- **Scheduler:** Fehler spiegeln sich im **Status der verarbeiteten Entität** wider (z. B. `attempts`, `FAILED`).
- **REST:** Ist der Client für den Fehler verantwortlich, antwortet der Service mit einem passenden
  **Client-Error (4xx)**; Server-Errors helfen dem Anwender nicht weiter und sind zu vermeiden.

## Keine „Magic Strings“

- **Interne** Zeichenketten nur als **gut benannte Konstanten**.
- **Externe** Werte (Topics, Prompts/Ressourcen, URLs, Benutzer-/Anwendungsnamen) kommen **ausschließlich aus der
  `application.yml`** (gebunden per `@ConfigurationProperties`, keine `@Value`-Literale im Code). Werte, die bereits
  als Property existieren, werden referenziert (z. B. `${spring.application.name}`) statt wiederholt.
- **Review-Checkliste:**
  - Steht irgendwo ein String-Literal, das kein Log-/Fehlertext und keine benannte Konstante ist?
  - Wird ein Topic, Prompt, Pfad oder Name im Code statt in der `application.yml` festgelegt?
  - Ist ein Wert doppelt gepflegt, obwohl er per Platzhalter referenziert werden könnte?

## Lombok

- Lombok wird **nur** für diese Annotationen verwendet: **`@Slf4j`** (Logging), **`@Builder(toBuilder = true)`**
  und **`@With`** (z. B. an Record-Komponenten von Entities statt handgeschriebener `with…`-Methoden).
- Alle anderen Lombok-Features (z. B. `@Data`, `@Getter`, `@RequiredArgsConstructor`, `@Value`) werden nicht
  genutzt; Konstruktoren für Dependency Injection werden explizit geschrieben.

## Keine statischen Methoden

- Statische Methoden dürfen im **Produktionscode** nicht direkt verwendet werden, damit alles testbar bleibt.
  **In Tests sind statische Methodenaufrufe erlaubt** (z. B. `Path.of`, AssertJ, MockMvc-Builder).
- **Erlaubt sind reine Factory-Methoden** ohne Seiteneffekte und ohne Nichtdeterminismus, z. B. `List.of`,
  `Set.of`, `Map.of`, `Optional.of`/`ofNullable`/`empty`. Verboten bleiben Aufrufe, die von Zeit, Zufall oder
  Umgebung abhängen – dafür gibt es Provider (siehe unten).
- **Logging** ausschließlich über Lombok **`@Slf4j`** (kein direkter Aufruf von `LoggerFactory`).
- IDs kommen aus einem **`UuidProvider`** (statt `UUID.randomUUID()`).
- Zeitpunkte kommen aus einem **`TimeProvider`** (statt `OffsetDateTime.now()`, `Instant.now()` o. ä.).
  Er liefert `OffsetDateTime` mit dem Offset der **Zeitzone des Servers**.
  Im Stack übernehmen die Backend-Container die Zeitzone **vom Host**: `/etc/localtime` wird read-only
  eingebunden (siehe [Betrieb](../AGENTS.md#betrieb)).
- `UuidProvider` und `TimeProvider` liegen im Package **`services`**.
- Für weitere statische Aufrufe ebenso einen injizierbaren Provider anlegen.

## DTOs

- **Alles, was an Daten das System verlässt, ist ein DTO.** Klassennamen enden **immer auf `Dto`**.
- DTOs sind **Records**. Es gibt drei Arten:

1. **List-Dtos** – Antworten auf List-Anfragen, Name `<Entity>ListDto`:
   - `items`: Liste von `<Entity>ListItemDto`
   - `totalPages`, `totalCount`
   - Ein `<Entity>ListItemDto` enthält die **ID** der Entität und **nur die Daten, die für die Darstellung in
     einer Liste nötig sind**.
2. **Entity-Dtos** – Name `<Entity>Dto`, enthält **nicht** die ID der Entität, sondern:
   - `data`: `<Entity>DataDto` mit den eigentlichen Daten
   - `audit`: `AuditDto` mit `createdDate`, `lastModifiedDate` (`OffsetDateTime`) und `version` (`Long`)
3. **Eingebettete Dtos** – Records, die weder ein List-Dto noch direkt eine Entität repräsentieren
   (Name endet ebenfalls auf `Dto`).

- **Anlegen von Entitäten:** Endpunkte, die eine Entität anlegen, antworten in **allen Services** mit einem
  **`ResourceReferenceDto`**, dessen einzige Property `id` (`UUID`) ist.

Beispiel für eine Entität `Task` (Felder und Typen nur zur Veranschaulichung, keine Festlegung):

```java
record TaskListDto(List<TaskListItemDto> items, int totalPages, long totalCount) {}
record TaskListItemDto(UUID id, String title) {}
record TaskDto(TaskDataDto data, AuditDto audit) {}
record TaskDataDto(String title, String description) {}
```

- **Pagination** von List-Anfragen über die Query-Parameter `page` (**ab 0**) und `size`.
  Der Controller nimmt ein Spring-`Pageable` entgegen (Standard/Obergrenze über `spring.data.web.pageable.*`,
  zu große Werte werden gekappt; `sort` ist in der OpenAPI ausgeblendet) und reicht es über den ApplicationService
  an den DomainService weiter; die Sortierung legt der DomainService fest – **typsicher per Methodenreferenz**
  (`Sort.Order.asc(Task::dueDate)`, Spring Data 4), nicht über Property-Namen als String.

## API / OpenAPI

- Die API wird per **OpenAPI** veröffentlicht.
- Ein **spezieller Test** erzeugt die Spezifikation und schreibt sie nach **`<backend>/openapi.yaml`**
  (z. B. `andy/openapi.yaml`). Die Datei ist eingecheckt; aus ihr wird der Frontend-Wrapper generiert.
  - Der Test heißt **`GenerateOpenApiTest`** und liegt in einem **eigenen Quellverzeichnis `src/openapi/java`**
    (neben `src/main` und `src/test`).
  - Er läuft **nur mit dem Maven-Profil `openapi`** (`./mvnw -pl <service> -am verify -Popenapi`); normale Testläufe verändern
    `openapi.yaml` nicht. Das Profil bindet `src/openapi/java` per `build-helper-maven-plugin` als Testquelle ein.
  - Titel, Version und Server stehen per `@OpenAPIDefinition` an `Application.java`: Titel z. B. `Andy API`,
    Version = Projekt-Version (`spring.application.version: @project.version@` in `application.yml`),
    Server = Pfad-Präfix in Produktion (z. B. `/api/andy`).
  - Ohne Token erreichbar sind `/v3/api-docs/**`, `/v3/api-docs.yaml`, die Swagger-UI (`/swagger-ui.html`,
    `/swagger-ui/**`) und `/actuator/health`.

## Konfiguration

- Es gibt immer `application.yml` sowie die Profile **`application-local.yml`** und **`application-prod.yml`**.
- In `application.yml` sind **alle** verfügbaren Properties definiert. Werte, die durch ein Profil gesetzt werden
  müssen, sind dort bewusst definiert, aber **leer** gelassen.

## Tests

- **100 % Testabdeckung** in **allen** JaCoCo-Zählern (Instruction, Line, Branch, Complexity, Method, Class),
  per JaCoCo-`check` erzwungen.
  Ausgenommen: `Application.java`, die Packages `config`, `inbound`, `data`, `dto` und `exception` sowie die
  von MapStruct generierten `*MapperImpl`-Klassen.
- Testnamen nach dem Muster **`thatActionShouldResultIntoX`**. Einzige Ausnahme: der Haupt-Test
  `ApplicationTests.contextLoads()` wie in Spring-Initializr-Projekten.
- Tests, die den Spring-Kontext starten, nutzen PostgreSQL über **Testcontainers** (`config/TestcontainersConfig`
  im Test-Quellbaum, `@ServiceConnection`, Image `postgres:18.7`). Der Container setzt wie die echte Konfiguration
  `currentSchema=<schema>` in der JDBC-URL (`withUrlParam`), sonst findet Spring Data JDBC die Tabellen nicht. Kafka-Integrationstests nutzen ebenso
  **Testcontainers** (Image `apache/kafka:4.4.0`, `@ServiceConnection`), kein Embedded Kafka.
- **Speicher:** Jeder zwischengespeicherte Spring-Kontext hält eigene Container offen. `andy` begrenzt sie in
  `src/test/resources/spring.properties` auf 4 (`spring.test.context.cache.maxSize`), sonst reichen 16 GB nicht.
- **Fallstricke:** GreenMail hat ein selbstsigniertes Zertifikat ohne passenden Namen; nur in Tests/E2E daher
  `mail.imaps.ssl.trust=*` und `mail.imaps.ssl.checkserveridentity=false` (über `app.mail.session`). Scheduler, die
  Integrationstests stören könnten, starten mit `initialDelay` (z. B. `MailScheduler`). Zeitpunkte aus JSON-Events
  kommen in UTC an; für relative Angaben vorher per `TimeProvider.atServerOffset` in die Server-Zeitzone bringen.
- **Umgebungsvariablen aus der Shell** (z. B. ein früher exportiertes `SPRING_AI_MODEL_CHAT`) gelten auch in Tests
  und überschreiben die `application.yml`. Tests von `andy` setzen daher `spring.ai.model.chat=none` in den
  `@SpringBootTest`-Properties (ein `DynamicPropertyRegistrar` greift für Auto-Konfigurationen zu spät). Die
  KI-Anbieter liefert in Tests `ChatModelTestConfig` (ein gemocktes `ChatModel` für alle Bereiche).
- **Zeitzone:** Tests dürfen nicht von der Zeitzone des Rechners abhängen (der Laptop läuft auf Europe/Berlin, CI und
  Container oft auf UTC). Erwartete Zeitpunkte in der Server-Zeitzone berechnen (`ZoneId.systemDefault()`) oder als
  Instant vergleichen; prüfen mit `JAVA_TOOL_OPTIONS=-Duser.timezone=Europe/Berlin ./mvnw -pl <service> -am verify`.
- Jeder Test folgt den drei Sektionen **given / when / then**, jeweils als Kommentar markiert:

```java
@Test
void thatCreatingATaskShouldResultIntoAPersistedTask() {
    // given
    ...
    // when
    ...
    // then
    ...
}
```


# CaféLocaté — Stage 6: Accounts and sessions

Graduate distributed software engineering application. This is the **sixth incremental source snapshot**, not the finished application. No Docker is used.

## Requirements

- Windows, JDK 19.0.1 (`JAVA_HOME` should point to this JDK).
- Maven 3.6.3 or later (Maven 3.9.x recommended).
- Network access to Maven Central for first dependency resolution.
- Spring Boot 3.5.8, pinned within the requested 3.5.x line; dependencies managed by its parent POM.

## Build and test (PowerShell or Command Prompt)

Extract the ZIP and open a terminal in the `cafelocate` folder (where `pom.xml` is located).

```powershell
java -version
mvn -version
mvn clean verify
```

Check that both Java commands report Java 19.0.1. The full build is intended to compile the reactor, run shared JUnit 5 tests, and package the two Boot applications. To run only the shared contract tests:

```powershell
mvn -pl shared-contracts test
```

The reports are under `shared-contracts/target/surefire-reports/`. Expected artifacts after a successful full build:

- `shared-contracts/target/shared-contracts-0.1.0-SNAPSHOT.jar` (ordinary library)
- `application-service/target/application-service-0.1.0-SNAPSHOT.jar` (executable)
- `cafe-discovery-service/target/cafe-discovery-service-0.1.0-SNAPSHOT.jar` (executable)

No separately installed Kafka server is needed for tests: the integration tests start embedded KRaft brokers on random ports. The Stage 4 runtime consumer is enabled and wired to the discovery facade. Cafe search/discovery REST controllers are implemented in Stage 5. Account management and session security are implemented in Stage 6; the frontend is implemented in Stage 7. Full browser and two-service demonstration verification is still pending.

## Architecture

Application Service (8082) will own frontend, café retrieval and account persistence (embedded H2). It will use a synchronous Spring Observer to publish the café event to Apache Kafka (9092), returning 202 only after broker acknowledgement. Café Discovery Service (8081) will consume, filter, sort and cache results for 30 minutes. The browser will retrieve results directly from its REST endpoints. Shared contracts is not a running service. No cross-service Java dependencies or shared database.

## Foundation and retrieval (Stages 1–2)

- Parent POM, separate application modules, independent entry points and layered package skeletons.
- `Cafe`, `GeoPoint`, `MapBounds`, `Keyword`, `SortOrder`, `CafeSearchRequest` and `CafesRetrievedEvent`.
- Builder design pattern with search defaults, mutually exclusive radius/bounds, validation and immutable collections.
- JUnit 5 contract tests (including Jackson JSON round trips), original UML source extracted from the submitted specification, approved decisions and API inventory.
- Provider and Overpass properties are bound; Kafka transport is now configured in Stage 3. Cache configuration is now bound in Stage 4.

Records provide immutable Java 19 data contracts and Jackson-compatible property names. The request's canonical constructor validates both Builder construction and deserialization. Missing required object references are rejected; controllers will map invalid input to HTTP 400. The adapter will skip unnamed records before creating Cafe objects.

## Stage 2: retrieval

- `CafeProvider` is the common Adapter target. `OverpassAdapter` converts OSM JSON and `MockCafeAdapter` exposes fixed fictional data.
- `CafeProviderFactory` and its two concrete subclasses implement Factory Method; `ApplicationConfig` chooses one singleton provider at startup.
- Overpass uses a single form-encoded POST, radius in metres or map bounds, and a configurable 10-second HTTP deadline including the body. `out center` supplies representative coordinates for ways and relations.
- Eligible tags: `amenity=cafe` or `shop=bakery`. Named establishments only, approved keyword mappings, optional missing details, OSM type-ID identifiers. Malformed or incomplete upstream responses are failures, not empty successes.
- The mock returns seven candidates around the fictional reference location 34.05, -117.75. The Discovery Service will perform authoritative distance/bounds/keyword filtering and sorting; neither adapter implements those operations.

Default provider: `cafelocate.provider=overpass`. To select the mock, activate the `mock` Spring profile (`--spring.profiles.active=mock`) or set `cafelocate.provider=mock` before startup. No automatic fallback. Unknown provider names fail startup. Provider selection is used by the Stage 5 search endpoints.

Run the retrieval tests along with their shared-module dependencies:

```powershell
mvn -pl application-service -am test
```

Stage 2 tests use local HTTP stubs, mock data, or a minimal Spring test context. Stage 3 tests additionally use embedded Kafka. No public API calls or Docker are needed. Test reports are in `application-service/target/surefire-reports/`.

## Stage 3: Kafka and Observer communication

- `CafeRetrievalService.submitSearch` retrieves candidates, creates a unique UUID and `CafesRetrievedEvent`, and publishes the Spring event. An upstream error prevents publication. The returned UUID is available only after the synchronous observer returns successfully.
- `CafesRetrievedListener` uses `@EventListener` with Spring's default synchronous multicaster; no asynchronous executor or account events. It delegates to `CafeEventProducer`.
- Producer sends UTF-8 JSON as a String with key `searchId.toString()`, topic `cafe.search.retrieved`, `acks=all`, idempotence enabled and no Java type headers. It waits for acknowledgement within the configured publication budget (default 10 seconds; Kafka's metadata/buffer blocking limit is also configured from this budget). Failures raise `BrokerUnavailableException` for the Stage 5 503 mapping. An acknowledgement timeout is ambiguous: the broker may have accepted the record even though the caller cannot report success. No application-level automatic republish.
- Discovery's `CafeEventConsumer` deserializes the shared contract, verifies that the message key matches the event UUID, then calls the local `SearchEventProcessor` interface. Stage 4's facade implements it. Record acknowledgement follows successful processing; auto-commit is disabled. Consumer failures retry after a configurable 1-second delay without acknowledging the failed event; persistent failures, including malformed records, can block the affected partition and need operator correction. No extra retry/dead-letter topics.
- **Runtime consumer enabled in Stage 4** (`cafelocate.kafka.consumer.enabled=true`). It now delegates to the real facade. The isolated Stage 3 integration test still uses a test processor. The new Stage 4 integration test uses the production discovery context.
- Spring Boot 3.5.8 manages Spring Kafka 3.3.11 and Kafka 3.9.1. POMs are unchanged. A matching standalone Kafka 3.9.1 distribution is recommended for the eventual Windows demonstration; provision the single topic locally before running the finished application. No Docker.

### Run Stage 3 tests

```powershell
mvn clean verify
```

To run just the two new broker integration tests from the root (also builds shared contracts):

```powershell
mvn -pl application-service,cafe-discovery-service -am "-Dtest=KafkaPublicationTest,KafkaConsumptionTest" "-Dsurefire.failIfNoSpecifiedTests=false" test
```

The embedded brokers require available loopback ports and a writable Windows temporary directory. Tests verify publication and consumption independently against real embedded brokers; they do not yet run both deployed services together. Reports are in each service's `target/surefire-reports/`. A separate standalone broker is unnecessary for these tests.

## Stage 4: discovery processing

- `CafeDiscoveryFacade` implements the local `SearchEventProcessor` handoff and exposes `processSearch`, `getResults` and `getDetails`. No upstream calls, account data or extra Kafka topics.
- Linked `DistanceFilter -> KeywordFilter -> MapBoundsFilter` handlers implement Chain of Responsibility. Radius is inclusive and skipped in map mode; bounds are inclusive and skipped in radius mode; all selected keywords must match. Haversine distance is calculated from the original search center using a mean Earth radius of 3958.7613 miles.
- `NearestSortStrategy` and `AlphabeticalSortStrategy` implement Strategy. Nearest ties use case-insensitive name then OSM ID; alphabetical ties use ID. Immutable sorted copies prevent cache mutation. Omitted sort uses the original search sort.
- `SearchCache` synchronizes completed snapshots and in-flight claims under one monitor, stamps expiration at successful insertion, caches empty lists, and releases failed claims. The 30-minute TTL is checked on access and a scheduled cleanup runs every 60000 ms. No persistence. Expired IDs may be processed again if Kafka redelivers them; the duplicate protection is only within the live cache window (plus in-flight processing).
- Pending/unknown/expired result searches throw `SearchNotFoundException`; missing cafe or search on details throws `CafeNotFoundException`. HTTP status mapping is implemented in Stage 5.
- `KafkaDiscoveryProcessingTest` starts the actual Discovery Service context with an embedded broker, and verifies filtered results, duplicate preservation and completed empty results with committed offsets. It does not start the Application Service or exercise HTTP.

Run the whole build (`mvn clean verify`) or focus on the Discovery Service:

```powershell
mvn -pl cafe-discovery-service -am test
```

Run just the new broker integration test (from the root):

```powershell
mvn -pl cafe-discovery-service -am "-Dtest=KafkaDiscoveryProcessingTest" "-Dsurefire.failIfNoSpecifiedTests=false" test
```

## Stage 5: REST API

Search endpoints are public and accept JSON. HTTP 202 is returned only after `CafeRetrievalService.submitSearch` returns following the synchronous Kafka acknowledgement. The Discovery Service reads only its existing cache.

| Method | Path | Success |
|---|---|---|
| POST | `/api/cafes/nearby` | 202 |
| POST | `/api/cafes/search` | 202 |
| POST | `/api/cafes/map-search` | 202 |
| GET | `/api/searches/{searchId}` | 200 |
| GET | `/api/searches/{searchId}?sort=ALPHABETICAL` | 200 |
| GET | `/api/searches/{searchId}/cafes/{cafeId}` | 200 |

Nearby JSON: `{"latitude":34.05,"longitude":-117.75}`. Radius JSON: `{"location":{"latitude":34.05,"longitude":-117.75},"radiusMiles":5,"keywords":["WIFI"],"sortOrder":"NEAREST"}`. Map JSON: `{"location":{"latitude":34.05,"longitude":-117.75},"mapBounds":{"north":34.2,"south":33.9,"east":-117.6,"west":-117.9},"keywords":["WIFI"]}`. `radiusMiles` is ignored in map mode. Missing required coordinates/bounds, unknown keywords/sorts, invalid radius or conflicting radius-mode bounds return 400 `INVALID_SEARCH_CRITERIA` before retrieval.

All POST successes return `{"searchId":"<uuid>"}`. GET results return a JSON array of `CafeResult` objects (`cafe` and `distanceMiles`); details return a single object. Pending/unknown/expired search results return 404 `SEARCH_NOT_FOUND`, while a completed empty search returns HTTP 200 `[]`. Details missing return 404 `CAFE_NOT_FOUND`. Upstream and broker failures return 502 `UPSTREAM_UNAVAILABLE` and 503 `BROKER_UNAVAILABLE`, respectively. Controller errors have `code` and `message`. CORS only allows the configured Application Service origin on Discovery GET requests, without cookies. The three public JSON search POST endpoints remain exempt from CSRF; Stage 6 permits the planned static frontend pages and protects all three account POST endpoints with CSRF. Other routes are denied. Discovery responses use no-store to preserve polling and expiry behavior.

### Verify Stage 5 locally

```powershell
mvn clean verify
mvn -pl application-service,cafe-discovery-service -am "-Dtest=SearchControllerTest,CafeControllerTest" "-Dsurefire.failIfNoSpecifiedTests=false" test
```

The new MVC tests do not need a public API or standalone broker. Existing embedded-Kafka tests still run in the full suite.

### Optional two-service REST smoke test (requires a standalone local Kafka broker)

Once the build succeeds, start Kafka locally on port 9092 and create topic `cafe.search.retrieved` (one partition, replication factor one for a local single broker). From the project root, use two PowerShell terminals:

```powershell
java -jar cafe-discovery-service/target/cafe-discovery-service-0.1.0-SNAPSHOT.jar
```

```powershell
java -jar application-service/target/application-service-0.1.0-SNAPSHOT.jar --spring.profiles.active=mock
```

In a third terminal, submit a mock nearby search and inspect the response:

```powershell
$response = Invoke-WebRequest -UseBasicParsing -Method Post -Uri 'http://localhost:8082/api/cafes/nearby' -ContentType 'application/json' -Body '{"latitude":34.05,"longitude":-117.75}'
$response.StatusCode
$id = ($response.Content | ConvertFrom-Json).searchId
```

Expected: 202 and a UUID. Poll once per second up to 10 seconds; stop on HTTP 200 even if the body is `[]`. For PowerShell 5.1+ use the following (non-404 errors are rethrown):

```powershell
$results = $null
$ready = $false
$deadline = (Get-Date).AddSeconds(10)
while ((Get-Date) -lt $deadline) {
    Start-Sleep -Seconds 1
    if ((Get-Date) -gt $deadline) { break }
    try {
        $result = Invoke-WebRequest -UseBasicParsing -Uri "http://localhost:8081/api/searches/$id" -TimeoutSec 1
        $results = $result.Content
        $ready = $true
        break
    } catch {
        if ($null -eq $_.Exception.Response -or [int]$_.Exception.Response.StatusCode -ne 404) { throw }
    }
}
if ($ready) { $results } else { Write-Warning 'Results unavailable; retry search.' }
```

With the mock fixture expect seven results. Then retrieve alphabetical results and one detail using the ID from the array:

```powershell
Invoke-RestMethod "http://localhost:8081/api/searches/${id}?sort=ALPHABETICAL"
$cafeId = ($results | ConvertFrom-Json)[0].cafe.id
Invoke-RestMethod "http://localhost:8081/api/searches/$id/cafes/$cafeId"
```

Do not run the final two commands if polling failed. This is a manual optional smoke test, not a substitute for the automated tests. Stage 7 provides the browser frontend; see the instructions below.

## Stage 6: Account management and session security

The three approved account POST endpoints now work in the Application Service. The Discovery Service, shared contracts, Kafka topic and original UML remain unchanged. Accounts never cross Kafka. There is no profile, preference or account-status endpoint.

| Method | Path | Success |
|---|---|---|
| POST | `/api/accounts` | 201 (register and sign in) |
| POST | `/api/accounts/login` | 200 (sign in) |
| POST | `/api/accounts/logout` | 204 (empty body) |

Registration JSON: `{"firstName":"Jo","lastName":"Lee","email":"jo@example.test","username":"jo_user","password":"Coffee!123"}`. Login JSON: `{"identifier":"JO@EXAMPLE.TEST","password":"Coffee!123"}` (email or username). Successful registration and login return `userId`, `firstName`, `lastName`, `email`, `username`; never the raw password or hash. The authenticated session is saved by Spring Security in the server's HTTP session. No JWT, remember-me, Basic authentication or generated default user. Logout invalidates the session, clears authentication and expires JSESSIONID. A valid-CSRF logout without an active session returns 204 as well.

Validation: first and last names are required, trimmed and limited to 100 characters without control characters; email uses a basic syntactic check and a 254-character limit; username uses 3–64 ASCII letters, numbers, periods, underscores or hyphens (no @). Email and username are trimmed and stored in canonical lowercase. Passwords are not trimmed or normalized; registration requires at least 8 characters, not all whitespace, no NUL, and at most 72 UTF-8 bytes (BCrypt limit). Login missing fields return 400; wrong credentials return 401. Email verification/password resets are not part of the scope.

| Status | Error code | Behavior |
|---|---|---|
| 400 | `INVALID_ACCOUNT_INPUT` | Invalid/missing input; validation includes `fieldErrors` where available |
| 401 | `INVALID_CREDENTIALS` | Generic incorrect credential message |
| 409 | `ACCOUNT_ALREADY_EXISTS` | Email already registered; UI should direct to login |
| 409 | `USERNAME_ALREADY_EXISTS` | Username taken; field error |
| 403 | `ACCESS_DENIED` | Missing/invalid CSRF token or forbidden route |

H2 is file-based at `jdbc:h2:file:./data/cafelocate-accounts`, relative to the launch directory. Use the same launch directory on each restart to retain accounts. Hibernate creates/updates the `cafe_users` table, UUID primary key and unique email and username constraints. BCrypt hashes are salted. Preliminary duplicate checks are backed by unique database constraints; a constraint race is translated after the repository transaction rolls back. Tests use in-memory H2 except an isolated temporary-directory file persistence test. The 30-minute idle session timeout is configurable (`server.servlet.session.timeout`); restarting the Application Service retains accounts but not HTTP sessions.

### CSRF and frontend integration

Every account POST requires the browser's `XSRF-TOKEN` cookie and matching `X-XSRF-TOKEN` header. The JavaScript-readable cookie is only a CSRF token, not an authentication credential; JSESSIONID is HttpOnly, SameSite=Lax, cookie-only. The CSRF handler issues a token on a permitted page GET and accepts the raw header while keeping Spring's masked request attribute behavior. On successful registration/login/logout, the response rotates the CSRF cookie; read it again before the next POST. Session IDs are changed on sign-in when there is an existing valid session. The three public search POSTs remain exempt and no account information is sent to Discovery. For production beyond local HTTP, HTTPS and deployment-specific secure cookie configuration would be required; this stage targets the specified local Windows environment.

Stage 7 serves the actual HTML page at `/index.html` and other existing page routes. A page GET issues a CSRF cookie and provides an escaped authoritative session username; no new REST endpoint. Do not store the password, hash or a client-side authentication flag as proof of identity.

### Verify Stage 6 locally

```powershell
mvn clean verify
mvn -pl application-service -am "-Dtest=AccountValidationTest,AccountAcceptanceTest,AccountFilePersistenceTest" "-Dsurefire.failIfNoSpecifiedTests=false" test
```

`AccountAcceptanceTest` uses real Spring MVC, security, BCrypt and H2, with the search retrieval/producer mocked. It exercises the real cookie/header CSRF flow, session restoration on public search, registration/login/logout, case-insensitive duplicates and database constraints. `AccountFilePersistenceTest` closes/reopens an isolated file-backed H2 JPA context. `AccountValidationTest` checks pure validation rules. No standalone Kafka or Docker is required for these three tests. The full suite also includes the earlier embedded-Kafka tests.

## Verification status

Stages 1–5 full builds and tests passed on the user's Windows environment (user-reported). Stage 6 dependency-free validation checks passed in the authoring environment; dependency-backed Maven/JUnit, MVC, BCrypt and H2 execution remain unverified here. See `docs/verification.md`. Run `mvn clean verify` locally before proceeding.

## Documentation

- `docs/architecture.md` — planned service responsibilities, API inventory and constraints.
- `docs/design-patterns.md` — all seven implemented patterns and stage status.
- `docs/acceptance-criteria.md` — acceptance baseline and stage coverage.
- `docs/approved-decisions.md` — approved clarification baseline and implementation decisions.
- `docs/ai-development-prompts.md` — summary of AI-assisted development instructions.
- `docs/uml/` — original PlantUML sources, preserved without changes.

Next stage: final acceptance testing and submission documentation.

## Stage 7: Responsive frontend

The actual application UI is now in `application-service/src/main/resources/pages/frontend.html`, `static/css/styles.css`, and `static/js/` (`app.js`, `core.js`, `maps.js`, `icons.js`). `FrontendPageController` serves the approved HTML URLs (`/`, `/index.html`, `/map.html`, `/search.html`, `/cafe-details.html`, `/login.html`, `/register.html`) using a shared page shell. Static CSS and JS remain served by Spring Boot. No new REST endpoint or Maven dependency is introduced. No npm install/build is needed.

- Home: edge-to-edge indigo header, 50/50 desktop map and list; mobile list/map switcher; approved white cards and raspberry keyword pills.
- Search: browser geolocation or manual map selection, one raspberry radius slider + number input (1–50 mi), eight multi-select icon cards, explicit Search and Cancel. A successful 202 starts polling every second for at most 10 seconds. Completed 200 `[]` stops polling. Failure preserves previous results. Sorting and details use cache reads only.
- Map: Leaflet 1.9.4 loaded on demand from a pinned CDN with SRI, OSM attribution and no bulk downloads. The horizontal span is approximately twice the radius (subject to Mercator/zoom limits); panning and zooming do not submit a search. Search This Area uses visible bounds and retains selected keywords. Manual coordinates are displayed rather than adding a new geocoding API.
- Accounts: a floating, non-layout-shifting menu checks the current page's server-authoritative session marker; login/registration have centered cards and field errors. Account POSTs use the current CSRF cookie/header. No local authentication flag, password, account data or saved search preferences in storage. Tab-scoped sessionStorage retains only active search navigation; actual results are fetched from Discovery.

### Build and run the browser application (Windows)

1. From the root, run `mvn clean verify` with JDK 19.0.1. The new `FrontendPageControllerTest` is part of the JUnit suite. Standalone Kafka is not needed for the Maven tests.
2. Start your local Kafka broker on port 9092 and ensure `cafe.search.retrieved` exists. The recommended standalone Kafka 3.9.1 KRaft setup is still to be verified in your environment. Do not use Docker.
3. In two PowerShell terminals from the project root, start the packaged services:

```powershell
java -jar cafe-discovery-service/target/cafe-discovery-service-0.1.0-SNAPSHOT.jar
```

```powershell
java -jar application-service/target/application-service-0.1.0-SNAPSHOT.jar --spring.profiles.active=mock
```

4. Open **http://localhost:8082** in a modern browser (use localhost, not a different hostname unless CORS is reconfigured). Internet access is required for Leaflet CDN and OSM tiles even in mock mode. A real phone connecting over LAN requires matching discovery origin/CORS and secure-context geolocation; use desktop browser mobile emulation for local testing.
5. For deterministic mock results, set the browser's location override to latitude **34.05**, longitude **-117.75** before opening the page, or choose that area manually. A manual map click may be approximate; the seven-record assertions use the exact fixture center. Allow geolocation on localhost. Mock cafes are fictional.

`cafelocate.frontend.discovery-origin=http://localhost:8081` and `cafelocate.frontend.tile-url=https://tile.openstreetmap.org/{z}/{x}/{y}.png` are configurable. Keep Discovery's `cafelocate.cors.allowed-origin` aligned with the frontend origin. Use a modern browser supporting ES modules, ResizeObserver and dialog.

### Browser verification checklist (not yet executed)

- [ ] Initial default search gives 7 mock cafes, nearest first; Network shows POST 202, then GET 200. Pending 404 may or may not be observable. Check map coordinates, seven markers, marker popup and details.
- [ ] Sort A–Z; only GET with sort parameter, no additional search POST. Select details and return; missing fields show Not available. Address link opens external map.
- [ ] Filter radius 5 mi: 4 results with no keywords. Wi-Fi + Outdoor Seating at 20 mi: 2 results; at 5 mi: 1. Wi-Fi + Baked Goods: 0 results (HTTP 200, empty). Cancel preserves previous criteria/results without POST.
- [ ] Change slider and numeric input; verify only one slider and correct fill, map horizontal coverage around twice radius, resize and manual panning. Pan/zoom does not submit; Search This Area sends bounds and keywords, no radius. Return from criteria to selected mobile view.
- [ ] Deny geolocation in a fresh tab; select a location on the map and search. Verify no unintended search during criteria editing or cancel.
- [ ] Desktop: flush header, equal columns, list scrolling, floating account menu with no layout movement. Mobile emulation at 390px and 320px: switch list/map, no horizontal overflow, icon cards and forms accessible.
- [ ] Register a fictional account, automatic sign-in; reload and reopen account menu (server session); duplicate email redirects to login, duplicate username gives inline error; required-field and invalid-credential errors; logout and login via email/username. Search remains public. Verify CSRF cookie/header and rotated token in Network.
- [ ] Exercise unavailable API/broker and polling timeout via controlled tests; verify prior results remain. Expired cached search prompts a new search. Restart Application Service: accounts persist, sessions do not. Restart Discovery: cache is lost.
- [ ] Restart Application Service without mock profile for live Overpass demonstration; real results and available metadata vary. Do not equate mock data with a live API call.

Optional pure browser helper tests (Node 22, no dependencies; not required for Maven):

```powershell
node --experimental-default-type=module application-service/src/test/frontend/core.test.mjs
```

Stage 7 verification in the authoring environment: JS syntax and helper tests passed; CSS syntax and archive/POM checks passed. Managed Chromium blocked local navigation, CDN DNS failed, and Maven/dependency jars were unavailable, so full visual/browser/Spring/JUnit/Leaflet runtime verification is pending. See `docs/verification.md` and the updated development/demo notebook. Final Selenium/JUnit browser acceptance and complete distributed end-to-end tests are planned for the next stage.

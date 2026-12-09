# CaféLocaté — Development and demo notes

**Course:** CS 5800, Advanced Software Engineering  
**Baseline:** Stage 7 frontend implementation, December 8, 2026  
**Purpose:** A consolidated project notebook, architectural explanation, decision record, and demonstration guide.

> Status convention: **implemented** means present in the Stage 7 source archive; **locally verified** means the user confirmed Maven build/tests on Windows (Stages 1–5). The user authorized Stage 7 after Stage 6, but no separate Stage 6 test logs were supplied. **Planned** means not yet implemented or not yet demonstrated end to end. No test logs were supplied for independent inspection. Frontend source is implemented; actual browser and full distributed demo verification are pending.

## 1. Project overview and assignment fit

CaféLocaté is a distributed café and bakery finder. Users can discover nearby establishments, search with location/radius/keyword criteria, explore a map, sort results, and inspect available details. Account creation, login, and logout are optional; finding cafés does not require an account.

The assignment requires a distributed application with seven design patterns, at least one open public API, a custom REST API, Kafka or RabbitMQ, explicit service boundaries, communication and data responsibilities, unit and acceptance tests, and justification for pattern selection. The application uses OpenStreetMap Overpass, custom Spring REST endpoints, and Apache Kafka. Each of the seven patterns has a concrete responsibility rather than being introduced merely to satisfy a count.

**Scope exclusions:** ratings, prices, photos, reviews, visit history, user profiles, saved preferences, favorites, recommendations, account events through Kafka, new microservices, gateways, JWT, Docker, and containerization. No additional functionality or architectural changes without approval.

## 2. Environment and project layout

| Component | Choice |
|---|---|
| Development environment | Windows, JDK 19.0.1, Maven, JUnit 5 |
| Backend | Spring Boot 3.5.8 (approved 3.5.x line); Spring Web, Spring Kafka, Spring Security, Spring Data JPA |
| Kafka libraries | Boot-managed Spring Kafka 3.3.11, Kafka 3.9.1; matching standalone Kafka 3.9.1 recommended, not yet verified for the user's local deployment |
| Frontend | Plain HTML/CSS/JavaScript, Leaflet.js, OpenStreetMap tiles with attribution |
| Database | Embedded, file-based H2; account data only |
| Test infrastructure | JUnit 5, MockMvc, embedded KRaft Kafka, mock provider, in-memory H2 and file persistence test; Selenium planned for browser tests |
| Local runtime | Application Service 8082, Discovery Service 8081, Kafka 9092; independent processes, no Docker |

```text
cafelocate/
├── pom.xml                         # parent/aggregator, Java 19 and dependency management
├── shared-contracts/               # plain JAR; no process
│   └── src/{main,test}/java/...
├── application-service/            # independent Spring Boot executable JAR
│   └── src/{main,test}/...
├── cafe-discovery-service/         # independent Spring Boot executable JAR
│   └── src/{main,test}/...
├── README.md
└── docs/
    ├── architecture.md
    ├── design-patterns.md
    ├── acceptance-criteria.md
    ├── approved-decisions.md
    ├── ai-development-prompts.md
    ├── verification.md
    └── uml/                       # original PlantUML sources
```

Base package: `edu.cpp.cafelocate`. Each service has `web`, `application`, `domain`, and `infrastructure` layers. The shared library contains only common contracts: `Cafe`, `GeoPoint`, `MapBounds`, `Keyword`, `SortOrder`, `CafeSearchRequest`, `CafesRetrievedEvent`. Both services depend on it, never on each other's internal Java classes. The shared contracts are immutable Java records with defensive collection copies. The request Builder provides validated defaults.

## 3. Architecture and reasoning

The Application Service owns public API retrieval, the frontend, account operations and session security. The Café Discovery Service owns filtering, distance calculations, sorting and temporary café data. The Kafka message boundary separates submission from processing. The browser retrieves cached results directly from Discovery via REST; CORS is configured rather than adding a gateway.

```mermaid
flowchart TB
    U[User] --> B[Browser: HTML, CSS, JS, Leaflet]
    subgraph A[Application Service :8082]
        W[FrontendPageController / HTML and assets]
        S[SearchController] --> R[CafeRetrievalService]
        R --> P[Factory-selected CafeProvider / Adapter]
        R --> O[Spring synchronous Observer]
        O --> KP[CafeEventProducer]
        AC[AccountController] --> AS[AccountService / AuthenticationService]
        AS --> H[(Embedded H2: cafe_users)]
        AS --> SS[Server-side HTTP session]
    end
    B -->|Load pages| W
    B -->|POST search| S
    B -->|POST accounts| AC
    P -->|HTTP| OP[OpenStreetMap Overpass API]
    B -->|Map tiles| T[OpenStreetMap Tile Service]
    KP -->|JSON event, key = searchId| K[Apache Kafka :9092]
    K -.->|Broker ACK| KP
    subgraph D[Discovery Service :8081]
        C[CafeEventConsumer] --> F[CafeDiscoveryFacade]
        F --> FC[Linked filters / Haversine]
        F --> ST[Sorting strategies]
        F --> SC[(In-memory cache: 30 min)]
        CC[CafeController] --> F
    end
    K -->|Asynchronous delivery| C
    B -->|GET results, sort, details| CC
```

**Why this design:** separate responsibilities and deployable processes; asynchronous processing using a broker; independently managed account and cache data; stable serialized contracts; no repeated upstream requests for cached sorting/details. The shared Maven module is compile-time reuse, not runtime coupling or a third service.

**Trade-offs to explain:** network calls and eventual availability create failure and polling states; cache contents disappear on restart; broker acknowledgement is not processing completion; current in-memory cache and single local broker are appropriate to the assignment, not evidence of multi-instance high availability. A persistent consumer processing failure can block its partition. Account authentication is server-session based and local, not a cross-service identity system.

## 4. Development history and approved changes

| Stage | Implementation and decisions |
|---|---|
| Requirements review | Read 23-page spec, one-page assignment, seven use cases, 16 original acceptance criteria, and eight UML source diagrams before writing code. Identified contradictory account event/preference requirements and clarified REST semantics. |
| 1 — Maven and contracts | Three Maven modules, layered packages, independent application entry points, immutable records and Builder, original UML extracted, five JUnit classes. |
| 2 — Retrieval | Adapter and Factory Method, real/mock providers, Overpass HTTP client, café/bakery and keyword mapping, named-only data, stable type-ID keys, local HTTP tests. Nine cumulative test classes. |
| 3 — Communication | Synchronous Spring Observer, acknowledged Kafka publication, JSON consumer, retry/offset handling, embedded broker tests. Production consumer temporarily disabled to avoid acknowledging/discarding events before real processing. Four of seven patterns. Fourteen cumulative test classes. |
| 4 — Discovery | Facade, Chain of Responsibility, Strategy, Haversine, cache expiration/atomic claims, activated real consumer, discovery tests. All seven patterns implemented. Twenty cumulative test classes. |
| 5 — REST | Search and Discovery controllers, DTOs, validation, HTTP errors, no-store, cross-origin GET and public search access. Twenty-two cumulative test classes. |
| 6 — Accounts | H2 entity/repository, BCrypt, duplicate protection, registration/login/logout, explicit session security and CSRF. Twenty-five cumulative JUnit test classes. |
| 7 — Frontend | Current design-review stage. Approve screen options, then implement responsive pages and API integration. |
| Final acceptance/documentation | Planned complete two-service HTTP/Kafka flow, actual browser tests, live public API demonstration, documentation and submission checks. |

The staged approach kept a backup ZIP for each locally verified milestone and added tests alongside implementation. The authoring environment could perform Java 19-targeted dependency-free checks but lacked Maven/dependency access; the user performed the full Maven verification locally. Do not equate those smoke checks with JUnit execution.

### Corrections to original requirements

- **C-01:** AC-14 and AC-15 originally referred to account-created events and user preferences, contradicting the explicit scope exclusions and Kafka data restrictions. User updated them to search publication/processing and duplicate café event protection.
- **C-02:** Page 23's Observer entry was stale. The user instructed us to follow the UML: `CafesRetrievedEvent`, not `AccountCreatedEvent`.
- **C-03 / AC-4:** HTTP 202 is successful submission; HTTP 200 with an empty array is successful *completed retrieval*. Pending search gives 404. This is already consistent with the sequence diagram.
- **C-04:** Duplicate email and duplicate username have separate 409 error codes and different frontend behavior.
- **C-05:** UML pattern-specific packages are nested under the required four architectural layers. Original UML sources remain unmodified.
- **Data clarification:** Include bakeries, exclude blank/unnamed establishments (user labeled this Q-04, corresponding to the earlier unnamed-data question), and add `amenity=cafe` and `coffee=yes` to Coffee mapping. Bakery status alone does not imply Baked Goods.
- **Geography:** Radius 1–50 miles inclusive, default 20. Map searches use visible bounds instead of radius. User approved map zoom to approximately twice the radius horizontally.
- **Security and testing:** Persistent embedded H2, BCrypt, case-insensitive identifiers, CORS, bounded Kafka acknowledgement, embedded Kafka tests, planned Selenium. No added account-status REST endpoint.

## 5. Seven design patterns — what to show and why

| Pattern | Participants | Why it fits / demo explanation |
|---|---|---|
| Builder | `CafeSearchRequest.Builder` | Construct validated search criteria with optional parameters and defaults. Show 20-mile/no-keyword/nearest defaults; map and radius are alternative modes. |
| Adapter | `CafeProvider`, `OverpassAdapter`, `MockCafeAdapter`, `OverpassClient`, `MockCafeDataSource` | Convert an external JSON representation or fixed test data into the same `List<Cafe>` contract. Retrieval is independent of provider details. |
| Factory Method | Abstract `CafeProviderFactory`; `OverpassProviderFactory`, `MockProviderFactory`; `ApplicationConfig` selects | Concrete factory subclasses create providers; choose at startup without changing retrieval logic. Not just a static factory helper. |
| Observer | `CafeRetrievalService`, Spring `ApplicationEventPublisher`, `CafesRetrievedListener`, `CafeEventProducer` | Retrieval publishes a domain event rather than directly calling Kafka. Synchronous observer lets submission wait for ACK and propagate failures. |
| Facade | `CafeDiscoveryFacade` | One interface for `processSearch`, `getResults`, `getDetails`; hides filters, strategies and cache. |
| Chain of Responsibility | Abstract `CafeFilter`, linked `DistanceFilter`, `KeywordFilter`, `MapBoundsFilter` | Each handler decides whether to pass the café to the next handler; short-circuit rejection and mode-specific bypass. |
| Strategy | `CafeSortStrategy`, `NearestSortStrategy`, `AlphabeticalSortStrategy` | Swap sorting algorithms against cached data without external retrieval or changes to filters. |

```mermaid
flowchart LR
    Builder[CafeSearchRequest.Builder] --> Retrieval[CafeRetrievalService]
    Factory[Concrete provider factories] -.->|create| Adapter[OverpassAdapter or MockCafeAdapter]
    Retrieval -->|CafeProvider| Adapter
    Retrieval -->|publish Spring event| Observer[CafesRetrievedListener]
    Observer --> Producer[CafeEventProducer]
    Producer --> Kafka[Kafka]
    Kafka --> Consumer[CafeEventConsumer]
    Consumer --> Facade[CafeDiscoveryFacade]
    Facade --> Chain[DistanceFilter to KeywordFilter to MapBoundsFilter]
    Facade --> Strategy[Nearest or Alphabetical Strategy]
    Facade --> Cache[SearchCache]
```

Useful source locations: `shared-contracts/.../shared/request`, `application-service/.../infrastructure/{adapter,factory,event}`, `application-service/.../application/event`, and `cafe-discovery-service/.../{application,domain/filter,domain/strategy,infrastructure/cache}`. Pattern comments and `docs/design-patterns.md` explain participant roles.

## 6. Search logic and data mapping

Overpass queries include `amenity=cafe` OR `shop=bakery` for nodes, ways and relations (`nwr`). Use node coordinates or `out center` representative coordinates for ways/relations. Skip invalid IDs/coordinates and blank names. Deduplicate by OSM element type and ID (`node-123`, `way-123`, `relation-123`). Address uses `addr:full` or available address components; phone uses `phone` then `contact:phone`. Missing details remain null/unknown; no geocoding or extra details request. Malformed or incomplete upstream responses fail rather than pretending to be an empty successful search.

| Keyword | Positive evidence (OR within each row) |
|---|---|
| Coffee | `drink:coffee=yes`, `amenity=cafe`, `coffee=yes` |
| Tea | `drink:tea=yes` |
| Baked Goods | `pastry=yes`, `food:cake=yes`, `food:bagel=yes` |
| Wheelchair Accessible | `wheelchair=yes` |
| Dog Friendly | `dog=yes` |
| Wi-Fi | `internet_access=wlan` |
| Indoor Seating | `indoor_seating=yes` |
| Outdoor Seating | `outdoor_seating=yes` |

AND across selected keywords. Unknown/unconfirmed attributes do not match. An empty keyword set accepts all otherwise eligible candidates. One active provider at startup; real API default, mock selected explicitly; no silent fallback. The mock returns seven fixed fictional candidates independently of criteria, so Discovery performs real filtering.

| Search mode | Radius | Bounds | Search center |
|---|---|---|---|
| Nearby | 20 miles | none | current/manual location |
| Criteria | 1–50 miles, inclusive | none | selected location |
| Search This Area | ignored | current visible map rectangle | current map center |

Map bounds use inclusive edges and support antimeridian crossing; zero-area bounds rejected. Radius mode rejects simultaneous bounds. Geographic filtering takes place in Discovery even though the upstream query narrows candidates.

### Distance, filter chain and sorting

Haversine straight-line distance, not driving distance:

```text
a = sin²(Δlatitude/2) + cos(latitude1) × cos(latitude2) × sin²(Δlongitude/2)
d = 2 × R × asin(sqrt(a)), R = 3958.7613 miles
```

Use radians, clamp the floating-point intermediate to its valid range, and retain full precision until display. Radius boundary is inclusive. Nearest sorts by distance, then case-insensitive name and ID; alphabetical sorts case-insensitively by name then ID. Sorting returns immutable copies, preserves the original default, and never calls Overpass or Kafka again.

```mermaid
flowchart TD
    A[Candidate Cafe] --> B{Radius mode?}
    B -->|Yes| C{Within radius?}
    B -->|No: skip distance filter| D{All selected keywords match?}
    C -->|Yes| D
    C -->|No| X[Reject]
    D -->|No| X
    D -->|Yes| E{Map mode?}
    E -->|Yes| F{Within visible bounds?}
    E -->|No: skip map filter| G[Accept]
    F -->|Yes| G
    F -->|No| X
    G --> H[Calculate distance and apply selected Strategy]
```

## 7. Distributed communication and search lifecycle

Topic: `cafe.search.retrieved`. Message key: search UUID string. Value: JSON `CafesRetrievedEvent` with `searchId`, `createdAt`, request, café list. No accounts, passwords or credentials in the event. Kafka producer uses `acks=all`, idempotence, and bounded blocking/ACK wait. Consumer validates UUID key against payload, auto-commit disabled, record acknowledgement after processing; configurable 1-second retry delay. No extra topic. The synchronous Spring event is *within* one JVM; Kafka is *between* JVMs.

```mermaid
sequenceDiagram
    actor U as Browser / REST client
    participant A as Application Service
    participant O as Overpass or Mock
    participant K as Kafka
    participant D as Discovery Service
    participant C as SearchCache
    U->>A: POST search criteria
    A->>A: Validate and build request
    A->>O: Retrieve candidate cafes
    O-->>A: Cafe data
    A->>A: Publish Spring event / synchronous Observer
    A->>K: Publish JSON with search UUID
    K-->>A: Broker acknowledgement
    A-->>U: HTTP 202 + searchId
    par Asynchronous discovery
        K->>D: Deliver event
        D->>C: Atomic claim(searchId)
        D->>D: Filter, distance, sort
        D->>C: Save immutable results (including empty)
        D-->>K: Acknowledge processing
    and Result polling
        loop Once per second, up to 10 seconds after 202
            U->>D: GET /api/searches/{searchId}
            D->>C: Lookup
            alt Not ready
                D-->>U: 404 SEARCH_NOT_FOUND
            else Completed, including zero matches
                D-->>U: 200 + result array
            end
        end
    end
    U->>D: GET results with sort or cafe details
    D-->>U: 200 from cache (no upstream call)
```

The diagram illustrates the success path; polling stops immediately on HTTP 200 (including `[]`). If 10-second polling deadline expires, show retry prompt. The upstream 10-second deadline, broker 10-second publication budget, and browser 10-second polling window are distinct; the latter begins *after* 202. An upstream failure prevents publication. A broker timeout is ambiguous: the event may have arrived even if the ACK was not confirmed, so the Application Service cannot report 202. ACK alone never guarantees processing completion.

### Cache and concurrency

- `SearchCache` uses synchronized maps/sets and atomic `claim` operations; filtering runs outside the cache monitor. Cache completed immutable results (including empty lists), keyed by UUID.
- Cache TTL starts on successful save, 30 minutes; check expiration on access, scheduled cleanup every 60 seconds. No disk persistence. Do not extend expiration on duplicate or read.
- An in-flight or cached ID is ignored on duplicate delivery. Failure releases the claim to allow consumer retry. Expired IDs can be processed again if redelivered. This is scoped duplicate protection, not a claim of universal exactly-once processing.
- A cache miss returns 404 `SEARCH_NOT_FOUND` for result retrieval; missing café or search returns 404 `CAFE_NOT_FOUND` for details.

```mermaid
flowchart TD
    E[Event arrives] --> Q{Search ID cached or claimed?}
    Q -->|Yes| I[Ignore duplicate; preserve data and expiry]
    Q -->|No| A[Atomically claim ID]
    A --> P[Filter, calculate distances, sort]
    P -->|Success| S[Save completed snapshot; acknowledge]
    P -->|Failure| R[Release claim; retry]
    S --> T[Expire after 30 minutes]
```

## 8. REST API and errors

| Service | Method/path | Success |
|---|---|---|
| Application :8082 | POST `/api/cafes/nearby` | 202 |
| Application | POST `/api/cafes/search` | 202 |
| Application | POST `/api/cafes/map-search` | 202 |
| Discovery :8081 | GET `/api/searches/{searchId}` | 200 |
| Discovery | GET `/api/searches/{searchId}?sort=ALPHABETICAL` (or NEAREST) | 200 |
| Discovery | GET `/api/searches/{searchId}/cafes/{cafeId}` | 200 |
| Application | POST `/api/accounts` | 201 |
| Application | POST `/api/accounts/login` | 200 |
| Application | POST `/api/accounts/logout` | 204 |

Nearby input: `{"latitude":34.05,"longitude":-117.75}`. Criteria input: nested `location`, `radiusMiles`, `keywords`, `sortOrder`. Map input supplies `mapBounds` (north/south/east/west), location and keywords, ignores radius. Search response `{"searchId":"<uuid>"}`; result array contains `{"cafe":{...},"distanceMiles":0.7}` entries; details returns one entry. Boxed input coordinates avoid missing JSON fields silently becoming zero. Enum values must be names, not numeric ordinals.

| Status | Error code / meaning |
|---|---|
| 400 | `INVALID_SEARCH_CRITERIA`, `INVALID_ACCOUNT_INPUT` |
| 401 | `INVALID_CREDENTIALS` |
| 403 | `ACCESS_DENIED` (CSRF/forbidden requests) |
| 404 | `SEARCH_NOT_FOUND` (pending/unknown/expired), `CAFE_NOT_FOUND` |
| 409 | `ACCOUNT_ALREADY_EXISTS`, `USERNAME_ALREADY_EXISTS` |
| 502 | `UPSTREAM_UNAVAILABLE` |
| 503 | `BROKER_UNAVAILABLE` |

Consistent application JSON `code`/`message`, with optional `fieldErrors` for account input. Unexpected MVC errors do not expose stack traces. Discovery responses use `Cache-Control: no-store`. Discovery allows GET from configured `http://localhost:8082`, without account credentials. Framework-level CORS rejections may differ from controller JSON errors.

**AC-4 wording:** Given a café search has been successfully processed and no cafés satisfy its criteria; when the user retrieves completed results using the search ID; then HTTP 200 with an empty list is returned and an empty list/map is displayed. Do not return 404 merely because a completed list is empty.

## 9. Account management and security

The `cafe_users` table holds UUID user ID, first/last name, unique email, unique username and BCrypt password hash. Database URL: `jdbc:h2:file:./data/cafelocate-accounts`; launch from the same working directory to preserve data. Hibernate creates/updates the schema. In-memory H2 for most tests; isolated file for persistence test. The Discovery Service has no access to accounts.

Registration validates fields, checks duplicates, hashes password, saves with database-enforced unique constraints, automatically signs in, returns 201. Concurrent uniqueness races are checked after rollback. Login finds canonical email or username, checks BCrypt, establishes session, returns 200; wrong credentials give generic 401. Logout invalidates session, clears authentication and expires session cookie, returns 204 (even for expired sessions if CSRF is valid).

Implementation defaults: names required/trimmed/max 100, no control characters; email basic syntax/max 254; username 3–64 ASCII letters/digits/periods/underscores/hyphens, no `@`; identifiers normalized lowercase; password at least 8 characters, nonblank/no NUL, max 72 UTF-8 bytes, not trimmed. BCrypt strength 10 with per-password salts. These exact limits were implementation choices, not originally specified numeric requirements.

```mermaid
sequenceDiagram
    actor B as Browser
    participant S as Spring Security / AccountController
    participant A as AccountService / AuthenticationService
    participant H as H2
    B->>S: GET permitted page (CSRF cookie)
    B->>S: POST registration + CSRF header
    S->>A: Validate and create account
    A->>H: Save user with BCrypt hash and uniqueness
    H-->>A: Saved account
    A->>S: Sign in; rotate session ID and CSRF token
    S-->>B: 201 + safe account response
    B->>S: POST logout + current CSRF header
    S->>A: Invalidate session and clear context
    S-->>B: 204; expire session cookie
    B->>S: POST login + current CSRF header
    S->>A: Verify email or username and password
    A->>H: Retrieve credentials and verify BCrypt
    A->>S: Save authenticated context
    S-->>B: 200 + safe account response
```

Explicit SecurityContextRepository save; session stores username principal and role, no password/hash. HttpOnly SameSite=Lax JSESSIONID, cookie-only tracking, 30-minute idle timeout, session ID rotation on sign-in; sessions disappear on restart, accounts persist. `XSRF-TOKEN` cookie is readable by JavaScript and copied to `X-XSRF-TOKEN` header for all account POSTs; tokens rotate on successful authentication/logout. Three public search POSTs are CSRF-exempt (no account/session mutation). Do not use local storage flags as authentication proof. Stage 7 must restore auth state from server on page reload using approved page-serving mechanism; no new account-status REST endpoint without approval. Local HTTP setup is not production HTTPS hardening.

## 10. Frontend design record (Stage 7 — not yet implemented)

### Approved visual direction

| Element | Latest decision |
|---|---|
| Overall page | Very light gray `#F5F6F8` (replaces cream page background) |
| Top navigation | Full-width solid indigo `#3E3C6E`; flush to top, left and right of viewport; no exterior margin or rounded outer corners; internal padding retained |
| Brand and account icon | Light text/icons on indigo, CaféLocaté title |
| Location toolbar | Approved hybrid: Option B white outlined rounded location control (pin, location label, downward chevron) paired with Option A standalone indigo sliders/filter icon; no filled filter button or visible Filters label. Retain an accessible label and touch-friendly hit area. |
| Cafe cards | White `#FFFFFF`, 1px neutral `#E1E3E8` border, rounded corners, existing compact layout |
| List heading | Minimal uppercase, medium weight, letter-spaced, thin neutral divider |
| Result count | Smaller muted text, right aligned below sort control; generated dynamically |
| Card content | Distance column with divider, name, keyword pills and chevron |
| Keyword pills | Raspberry `#C34F60` background, white semibold (600) text, 999px radius, 4px vertical / 12px horizontal padding; wrap on mobile |
| Main text / controls | Indigo `#3E3C6E`; existing coral `#FE979B`, peach `#FEAE97`, cream `#F6E8DF` available for other screen accents, not card borders or page background |
| Search criteria keyword selection | Approved Option C: two-column icon selection cards, white with neutral borders when unselected; raspberry `#C34F60` with white icon/text when selected. Eight keywords, no default selections, AND logic unchanged. |
| Radius control | User explicitly requests exactly one visible slider track, synchronized with editable numeric miles input (1–50, default 20). Approved Option C: white neutral-bordered panel, map-pin icon, distance label and numeric miles input. The single slider uses raspberry (#C34F60) fill from the left/minimum to the current thumb and neutral gray (#E1E3E8) for the remaining track; raspberry thumb with thin white outline is approved (user confirmed the complete slider styling). Fill updates with either input. |
| Responsive layout | Approved: 50% desktop map on the left / 50% scrollable cafe list on the right; mobile Cafe List/Map switcher; CSS Flexbox/Grid/media queries; no UI framework |
| Cafe details | Approved Option B: minimal open layout; small letter-spaced details label, prominent cafe name, muted distance with raspberry pin, raspberry keyword pills, neutral dividers and white outlined icon tiles for hours/address/phone. Back to results preserves the previous view; address links to an external map. Missing information uses muted Not available text or is omitted, as permitted by UC-4. |
| Account menu | Approved Option A: compact dropdown anchored beneath the account icon, overlaid on the existing page with a subtle shadow; opening or closing it must not shift page content or resize the map. White surface, neutral border, rounded corners. Signed out: Log in / Create an account; signed in: greeting / Log out. |
| Login and registration | Approved Option B: centered white card with neutral border, rounded corners, centered heading and outlined account icon; indigo primary action, raspberry secondary link and inline validation. Responsive width and accessible labels. |

Earlier visual decisions have been superseded: no cream full-page background, no bright coral/peach/lavender card borders, no indigo keyword backgrounds, no serif/banner list heading. User selected neutral border 1px and Minimal uppercase. Reference images were inspiration for visual design only, not additional features.

### Required UI workflows

- UC-1: Geolocation on open; if unavailable, select a location on an interactive map. Default nearby list: 20 miles, no keywords, nearest first.
- UC-2: Search criteria form: selectable location, synchronized radius slider/numeric input, eight selectable keywords, Search and Cancel. Cancel preserves prior results. Starting from map returns to map after successful criteria update.
- UC-3: Leaflet markers, name/keyword popup, selectable popup to details. Pan/zoom is not a new search. Search This Area uses visible bounds, map center and preserves selected keywords.
- UC-4: Details show name, distance, available hours/address/phone/keywords. Click address to open external map. Omit unknown details or label unknown. Use cached results only.
- UC-5: Account menu → registration → validation/field messages → automatic sign-in/home. Duplicate email directs to login, duplicate username stays in form.
- UC-6: Login via email or username; show invalid credential/missing-field errors; return home signed in.
- UC-7: Logout/expired session → signed-out home; discovery remains public.

### Radius-to-map zoom

For a radius of `r` miles, target approximately `2r` miles of horizontal geographic coverage around selected center (20 mi radius → 40 mi width). Compute from the real map container width and latitude; allow fractional zoom if useful. Recalculate when sizing/orientation changes while preserving the user's ability to pan/zoom. A wide map may clip the north/south portion of a circular search, so not every returned marker is necessarily visible at once; radius results are not changed by viewport fitting. Pan/zoom/resize must not automatically call Overpass. Only explicit Search This Area triggers a bounds search. OSM attribution is required.

### Completed design reviews

All eight visual design decisions are approved. The final account review selected Option A dropdown with an overlay (no layout shift) and a very small shadow, and Option B centered white login/registration forms. Implement the anchored menu out of normal document flow and above page content (including Leaflet controls), with keyboard dismissal, accessible expanded state, and a touch-friendly trigger. Exact CSS shadow, responsive breakpoint, and page-serving implementation remain implementation details, not new user functionality. Preserve UC-5/6/7 and the existing three account POST endpoints; no profile, preference, password-reset or account-status endpoint is authorized. The Stage 7 frontend implements the approved design; local browser and runtime verification remain pending.

Stage 7 must also handle loading, empty/error states, 1-second polling/10-second deadline, preserving search state across navigation, field validation, CSRF token rotation, and authoritative account state restoration. The exact page-serving/session-state mechanism remains to be implemented; no new REST endpoint is authorized.

## 11. Acceptance criteria and evidence plan

Original acceptance IDs retained, corrected AC-4/14/15. AC-17–22 were proposed for approved clarifications and included in the project acceptance baseline. Keep formal submitted spec synchronized with approved changes; the original attached document and original UML source files were not edited by the assistant.

| ID | Testable expected behavior | Evidence to show / remaining gap |
|---|---|---|
| AC-1 | All seven valid cafes within 20 mi, nearest first | Discovery tests + final UI/mock demo |
| AC-2 | Only cafes within 5 mi | Filter/processing tests + demo of four fixtures |
| AC-3 | Wi-Fi AND Outdoor Seating | Filter tests + UI selection, two at 20 mi |
| AC-4 | Completed no-match search returns 200 `[]`; display empty list/map | REST test + frontend empty state |
| AC-5 | Overpass timeout returns 502 `UPSTREAM_UNAVAILABLE` | Local HTTP timeout test + REST mapping; optional UI error demonstration |
| AC-6 | Three returned cafés create three correct map markers | Browser/Selenium pending |
| AC-7 | Click marker displays popup | Browser/Selenium pending |
| AC-8 | Click popup opens correct detail page | Browser/Selenium pending |
| AC-9 | Missing café or cached search gives 404 `CAFE_NOT_FOUND` | REST/facade tests |
| AC-10 | Unknown opening hours omitted or unknown | Data/REST tests + UI pending |
| AC-11 | Valid registration persisted; 201 | Account tests + UI auto-sign-in demo |
| AC-12 | Duplicate email; 409 `ACCOUNT_ALREADY_EXISTS` | Account tests + UI login redirect |
| AC-13 | Missing registration fields; 400, no account created | Account tests + UI field errors |
| AC-14 | ACK before 202; processed results within polling deadline | Separate embedded broker/REST tests; full two-service test and browser timing pending |
| AC-15 | Duplicate `CafesRetrievedEvent` ignored while cached | Cache and real consumer/facade tests; show original results/expiry unchanged |
| AC-16 | Alphabetical sorting | Strategy/REST tests + UI; no new POST/API/broker event |
| AC-17 | Named cafés and bakeries eligible | Provider tests |
| AC-18 | Unnamed establishments excluded | Provider tests |
| AC-19 | Any approved Coffee tag qualifies | Provider tests |
| AC-20 | Radius outside 1–50 mi rejected, HTTP 400 | Builder/REST tests |
| AC-21 | 20 mi radius produces about 40 mi horizontal map width | Browser/map verification pending |
| AC-22 | Desktop/mobile controls usable, no unintended horizontal scroll | Browser responsive tests pending |

Also cover login via both identifiers, logout/expired session, duplicate username, automatic sign-in, H2 restart persistence, anonymous discovery, cancel/manual location, map bounds override radius, no upstream calls for sorting/details, 30-minute cache expiry, broker 503, invalid input and polling deadline. No acceptance coverage should be inferred solely from passing a unit test.

### Test inventory (25 classes in Stage 6)

| Stage | Test classes |
|---|---|
| 1 | `CafeSearchRequestTest`, `GeoPointTest`, `MapBoundsTest`, `CafeTest`, `EventSerializationTest` |
| 2 | `OverpassAdapterTest`, `ProviderFactoryTest`, `ProviderConfigurationTest`, `OverpassClientTest` |
| 3 | `CafeEventProducerTest`, `CafeObserverTest`, `KafkaPublicationTest`, `CafeEventConsumerTest`, `KafkaConsumptionTest` |
| 4 | `DistanceCalculatorTest`, `CafeFilterTest`, `CafeSortStrategyTest`, `SearchCacheTest`, `DiscoveryProcessingTest`, `KafkaDiscoveryProcessingTest` |
| 5 | `SearchControllerTest`, `CafeControllerTest` |
| 6 | `AccountValidationTest`, `AccountAcceptanceTest`, `AccountFilePersistenceTest` |

Unit tests cover individual logic; integration tests exercise MVC, broker communication, security and database behavior; acceptance tests assert requirements. Embedded Kafka runs real brokers in tests but does not replace the final demonstration with two independently deployed applications and standalone broker. Test output locations: each Maven module's `target/surefire-reports/`.

## 12. Demo preparation and walkthrough

### Before the presentation

1. Keep a verified source snapshot and build from the root `pom.xml`. Confirm both Java and Maven use JDK 19.0.1.
2. Start local standalone Kafka (9092) and provision `cafe.search.retrieved` (one partition, replication factor one for a local single broker). Standalone version/setup must be verified on Windows before the demo. No Docker.
3. Start Discovery Service on 8081 and Application Service on 8082 from the project root. Use mock profile for deterministic evidence; later restart with real Overpass provider to demonstrate the required public API.
4. Confirm ports free, browser geolocation/manual selection works, external API/tile connectivity, mock reference coordinates and test account credentials. Run only with fictional test accounts; do not expose personal credentials, hashes or cookies during a presentation.
5. Open `http://localhost:8082` after building Stage 7 and starting the three local processes. Use the REST smoke commands as an independent check.

```powershell
java -version
mvn -version
mvn clean verify
```

Start the services in separate PowerShell windows (after starting Kafka):

```powershell
java -jar cafe-discovery-service/target/cafe-discovery-service-0.1.0-SNAPSHOT.jar
```

```powershell
java -jar application-service/target/application-service-0.1.0-SNAPSHOT.jar --spring.profiles.active=mock
```

### Deterministic demo dataset

Mock reference center: **34.05, -117.75**. These are fictional records, not actual café recommendations. Use this exact center instead of the presenter's real location.

| Name (actual source) | Approx. distance | Keywords |
|---|---:|---|
| Morning Brew | 0.7 mi | Coffee, Wi-Fi, Outdoor Seating |
| The Cozy Cup | 2.1 mi | Coffee, Tea, Indoor Seating |
| Butter and Bloom Bakery | 2.8 mi | Baked Goods |
| Sunday Cafe | 4.1 mi | Coffee, Wi-Fi |
| Little Bean | 6.9 mi | Coffee, Dog Friendly, Outdoor Seating |
| Almond Bakery | 11.7 mi | Baked Goods, Wheelchair Accessible |
| Westwood Cafe | 17.3 mi | Coffee, Wi-Fi, Outdoor Seating |

Expected mock results: 20 miles with no filters = 7; 5 miles with no filters = 4; Wi-Fi AND Outdoor Seating at 20 miles = 2 (Morning Brew, Westwood Cafe); at 5 miles with those same keywords = 1; Wi-Fi AND Baked Goods = 0. Alphabetical sorting at 20 miles: Almond Bakery, Butter and Bloom Bakery, Little Bean, Morning Brew, Sunday Cafe, The Cozy Cup, Westwood Cafe. Distances are approximate and the frontend may round differently; the backend filters with full precision. All mock hours/address/phone fields are null, so demonstrate graceful handling of unavailable details.

### REST-only smoke test (can be attempted now)

```powershell
$response = Invoke-WebRequest -UseBasicParsing -Method Post `
  -Uri 'http://localhost:8082/api/cafes/nearby' `
  -ContentType 'application/json' `
  -Body '{"latitude":34.05,"longitude":-117.75}'
$response.StatusCode
$id = ($response.Content | ConvertFrom-Json).searchId
```

Expected 202 and UUID. After 202, poll once per second for at most 10 seconds; a pending 404 is normal, stop on 200 even if empty. See the complete bounded PowerShell loop in the Stage 6 README. Once 200 is obtained, demonstrate cached results, sorting and one details request:

```powershell
$results = Invoke-RestMethod "http://localhost:8081/api/searches/$id"
$results | Format-Table distanceMiles, cafe
Invoke-RestMethod "http://localhost:8081/api/searches/${id}?sort=ALPHABETICAL"
$cafeId = $results[0].cafe.id
Invoke-RestMethod "http://localhost:8081/api/searches/$id/cafes/$cafeId"
```

The last commands assume the nonempty mock search succeeded. Do not run them if polling failed. Use the README for the account endpoint CSRF flow; browser integration is implemented; runtime verification is pending.

### Suggested 8–10 minute presentation (after Stage 7 and final verification)

| Time | Demonstrate | Talking point |
|---|---|---|
| 0:00–1:00 | Purpose, component diagram, three local processes | Two deployable services, broker, public API, custom REST, separate data ownership. |
| 1:00–2:15 | Anonymous mock nearby search and Network tab | POST 202 + UUID after ACK; GET 200 after processing; Builder, Adapter, Factory Method, Observer. |
| 2:15–3:15 | Five-mile search and multi-keyword search | Chain of Responsibility; Haversine, AND logic and named café/bakery inclusion. |
| 3:15–4:15 | Change sort and inspect details | Strategy and Facade; same search ID, no new upstream call or event. Show null hours handling. |
| 4:15–5:30 | Map, marker, popup, details, pan/zoom then Search This Area | Leaflet, map bounds instead of radius, horizontal radius zoom, responsive behavior. |
| 5:30–6:45 | Register fictional account, logout, login by email or username, duplicate error | H2 uniqueness, BCrypt, session and CSRF; no Kafka account data. |
| 6:45–7:45 | Empty search and tests for timeout/broker failure/duplicate events | 200 [] differs from pending 404; 502 vs 503; cache claims/TTL; test determinism. |
| 7:45–9:00 | Real provider, then tests and code locations | Restart Application Service without mock profile for actual Overpass call; show test reports and pattern implementations. Internet-dependent results may vary. |
| 9:00–10:00 | Summary and limitations | All seven patterns, requirements traceability, local deployment, remaining scalability/security trade-offs. |

If presentation time is shorter, prioritize one complete distributed search, cached sorting, one account flow, the architecture/pattern diagram, and the public API evidence. If Overpass is unavailable, explain the failure behavior and use deterministic mock for the rest; do not claim the mock is a live public API call. Save verified real-API evidence in advance if permitted. Show failure paths using controlled tests rather than risking a live demo interruption.

### Likely questions and concise answers

- **Why Kafka instead of just REST?** The assignment requires a broker; Kafka decouples event transport and discovery processing. REST handles submission and cached reads; the broker carries serialized candidate data. No service reads the other's internals.
- **Why 202 instead of 200?** Publication is acknowledged, but processing is not necessarily complete. The UUID correlates later reads with the search. Completed empty results are still 200.
- **Is Observer asynchronous?** No, Spring Observer is synchronous here so errors/ACK propagate; Kafka delivery and processing are asynchronous relative to submission.
- **Why two adapters and a factory?** Same interface for real and mock data, deterministic tests, provider selected once at startup. No fallback hiding real API failures.
- **Why Chain rather than separate conditionals?** Linked handlers isolate independent criteria and short-circuit failures; mode-specific handlers bypass irrelevant rules.
- **Why Strategy if sorting is only two choices?** Algorithms can be selected at runtime and operate on cached snapshots; no new retrieval or filtering.
- **How do you handle duplicates?** Atomic search-ID claim and completed-cache lookup. Producer idempotence and consumer duplicate detection are separate mechanisms. No general exactly-once guarantee after restart or expiry.
- **Why H2 only in Application Service?** Accounts have persistent ownership; café results are temporary, anonymous and never stored with accounts. Restart behavior demonstrates the difference.
- **What does a Wi-Fi filter mean?** Confirmed OSM evidence only; lack of tagging is not proof that a venue lacks Wi-Fi. AND logic across chosen filters.
- **How did you verify distributed behavior?** JUnit unit tests, real embedded Kafka integration, REST and account tests; final two-process and browser acceptance evidence must be added after implementation. Distinguish test results from architectural claims.

## 13. Diagrams and submission checklist

The Mermaid diagrams in this notebook are simplified explanatory views derived from the approved UML and Stage 6 code, not replacements for the formal source diagrams. Markdown renderers with Mermaid support (e.g., compatible IDE extensions or repository viewers) display them; plain editors show the source. Original PlantUML files in `docs/uml/`:

| File | Purpose |
|---|---|
| `distributed-class-diagram.puml` | Full participants, packages, class relationships and design patterns |
| `distributed-component-diagram.puml` | Runtime boundaries, broker, external APIs, data ownership |
| `01-cafe-search-sequence.puml` | UC-1/2/3, ACK and asynchronous processing, polling |
| `02-sorting-sequence.puml` | Cache-only sorting |
| `03-cafe-details-sequence.puml` | Cached details and map selection |
| `04-registration-sequence.puml` | Validation, uniqueness, hashing and automatic login |
| `05-login-sequence.puml` | Identifier lookup, credential verification and session |
| `06-logout-sequence.puml` | Session invalidation |

Before submission:

- [x] Finish frontend review and implementation; retain approved colors/layout and edge-to-edge header.
- [ ] Verify all UI use cases, responsive layouts, radius-to-map zoom, polling and error states.
- [ ] Run full Maven build on Windows, retain actual JUnit reports and acceptance traceability.
- [ ] Run complete two-service end-to-end REST/Kafka tests and Selenium browser acceptance tests; demonstrate live Overpass and map tiles.
- [ ] Confirm standalone Kafka setup, startup/shutdown instructions, configuration and clean demo dataset.
- [ ] Review original UML against actual implementation, document local helper classes and any approved differences; do not silently alter requirements.
- [ ] Final README covers setup, architecture rationale, endpoints, pattern locations/why chosen, tests, and AI-assisted prompts.
- [ ] Keep secrets, H2 demo data, generated build files and local logs out of source submission as appropriate.
- [ ] Prepare slides/demo using architecture, sequence, pattern summary, test evidence and limitations.

## 14. Source and decision trail

This notebook consolidates the conversation from initial review through the latest Stage 7 styling request, the original `cs5800_cafeApplication_distributed.docx` (Specifications 1–31; UC-1–7; AC-1–16; UML and pattern table), `CS_2026_Assignment.docx`, and the Stage 6 cumulative ZIP's README, source classes, configuration, `docs/approved-decisions.md`, `docs/architecture.md`, `docs/design-patterns.md`, `docs/acceptance-criteria.md`, `docs/verification.md`, and `docs/ai-development-prompts.md`. It is a summary, not a verbatim AI transcript. Refer to the original assignment and approved spec for formal requirements. Proposed demo timings, review order, and simplified diagrams are presentation aids, not additional functional requirements.

**Historical design review conclusion:** Stage 7 frontend implementation authorized. The user approved account popup Option A with a true overlay and very small shadow (no page-content movement) and login/registration Option B. All eight frontend visual decisions are now approved, including cafe details Option B, radius Option C with a single raspberry-filled slider, keyword cards Option C, hybrid toolbar, balanced 50/50 desktop map/list, and mobile Cafe List/Map switcher. Stage 6 archive is retained unchanged as the backend baseline. Update this notebook at each development milestone, including actual verification outcomes through final submission.


## 15. Stage 7 implementation and verification update

**Status:** Stage 7 source is implemented. All eight frontend design decisions have been carried into HTML/CSS/JavaScript. Full Maven build, browser visual inspection, Selenium acceptance, actual Leaflet map and complete runtime demonstration are pending.

| File | Responsibility |
|---|---|
| `FrontendPageController.java` | Existing HTML GET routes; no-store HTML and escaped server session username, discovery origin and tile URL. |
| `resources/pages/frontend.html` | Shared shell: full-width header, account menu anchor, main content, location picker dialog. |
| `static/css/styles.css` | Approved palette, equal map/list columns, responsive breakpoint at 720 px, floating dropdown, cards and one filled radius slider. |
| `static/js/app.js` | View rendering, location picker, API orchestration, search state, sorting, details, account forms and session-aware menu. |
| `static/js/core.js` | Keyword labels, validation, radius zoom math, API/CSRF request helper, bounded polling. |
| `static/js/maps.js` | Lazy Leaflet 1.9.4 load (pinned SRI), OpenStreetMap tiles, map bounds, marker and zoom operations. |
| `static/js/icons.js` | Inline SVG icons; no icon package dependency. |

### Implementation decisions

- The same shell serves all approved HTML paths, avoiding repeated markup while retaining distinct page URLs. No new REST API or dependency. The page carries only the escaped authoritative username, never account credentials. The menu requests the existing page again on interaction to detect session expiry and bootstrap current CSRF; no background session heartbeat keeps the session artificially alive. Login/registration/logout still use the three approved POST endpoints.
- Tab-scoped sessionStorage contains current search ID, applied criteria and view state only. It is not account-linked or saved preferences, and no result list or authentication flag is persisted. Navigation reads the server cache, including back/cancel and sorting. Failed new searches preserve previous results; initial location is retained for retry.
- Manual map selection displays coordinates (no additional reverse-geocoding API). Radius fit uses Haversine-derived longitude width in Web Mercator; exact horizontal coverage is approximate near projection/zoom limits. Manual panning/zooming remains user-controlled. No search is triggered by panning/resizing; explicit Search This Area sends bounds and existing keywords, not radius.
- Map library and tile access need internet even with the mock provider. Use the default localhost origins for local demo; mobile emulation is supported without configuring LAN or HTTPS. A real phone requires reachable discovery origin, CORS and a secure geolocation context.

```mermaid
sequenceDiagram
    actor U as Browser user
    participant B as Frontend JS
    participant A as Application :8082
    participant D as Discovery :8081
    U->>B: Submit radius/keywords or visible bounds
    B->>A: POST approved search endpoint
    A-->>B: 202 + searchId after Kafka ACK
    loop Every second, bounded to 10 seconds
        B->>D: GET /api/searches/{searchId}
        alt Pending
            D-->>B: 404 SEARCH_NOT_FOUND
        else Complete (including empty)
            D-->>B: 200 + results
            B->>B: Commit active search ID and render list/map
        end
    end
    U->>B: Change sort or select details
    B->>D: GET cached results or details
    D-->>B: 200 cached data
    Note over B,D: No additional Overpass request or Kafka event
```

### Verification and demo update

- PASS: JavaScript ES module syntax; dependency-free Node assertions for radius/coordinates, antimeridian bounds, zoom math, pending/empty/non-pending error polling and polling deadline. CSS syntax parsed; POMs and ZIP checked.
- New JUnit `FrontendPageControllerTest` covers existing HTML routes, CSRF bootstrap, no-store, escaping and public assets. Existing account acceptance test also checks actual session username in the page. These tests are authored but not run here (Maven and dependency jars unavailable).
- Browser test attempt: managed Chromium blocked local navigation (`ERR_BLOCKED_BY_ADMINISTRATOR`). No actual browser assertions or visual inspection completed. CDN DNS unavailable. Do not present visual or live map testing as passed.
- Run `mvn clean verify`, start standalone Kafka and both services (mock profile for deterministic data), open localhost:8082. Follow the README checklist. Test 7/4/2/1/0 fixture scenarios, dropdown no movement, mobile switcher, single slider, sorting/details with no new POST, map search bounds, registration/session and error states.
- During demo, show the same architecture and seven patterns from prior stages; use Network panel to distinguish search 202, polling 404/200, cached reads, and account POSTs with CSRF. Use browser location override at 34.05, -117.75 before first load. Live Overpass demonstration requires restarting Application Service without mock profile.

**Current next action:** local Stage 7 Maven and browser verification, then final Stage 8 acceptance tests (including Selenium), full two-service end-to-end test, standalone Kafka setup verification, documentation and submission/demo readiness. No architecture or feature-scope change.

## 16. Stage 7 extension — Geoapify provider, city autocomplete and favicon (2026-12-08)

### Why the requirements changed

During Stage 7 live testing, the user reported that the original Overpass endpoint returned a permanent-ban error and an alternative returned an internal database error. A direct PowerShell call to Geoapify Places returned HTTP 200 with real OSM-derived café records and raw OSM tags. This was the user's standalone API test, not yet an end-to-end test of our new adapter. They approved adding Geoapify as a third provider and city autocomplete, not replacing the architecture or relaxing the keyword rules.

### Architecture and pattern demonstration

The Application Service remains the sole owner of live API access. Factory Method selects `OverpassProviderFactory`, `MockProviderFactory` or `GeoapifyProviderFactory` at startup; each creates a `CafeProvider` adapter. `GeoapifyAdapter` normalizes raw OSM-tag evidence and coordinates from GeoJSON into the original `Cafe` model. `OsmCafeTags` consolidates the old Overpass mapping without changing its rules. Discovery Service, Kafka topic/event, Builder, Observer, Facade, Chain and Strategy stay unchanged. A standalone city lookup endpoint, `GET /api/locations/autocomplete?q=...`, is owned by the Application Service and does not use Kafka or Discovery. It returns city, state if available, country and coordinates only. The same GeoapifyClient transports both live Geoapify requests; the API key is read from `GEOAPIFY_API_KEY` in the Application Service process only.

```mermaid
flowchart TD
    B[Browser] -->|POST existing cafe search| A[Application Service :8082]
    A --> F{Configured Factory Method}
    F --> O[OverpassAdapter]
    F --> M[MockCafeAdapter]
    F --> G[GeoapifyAdapter]
    O --> OS[Overpass API]
    M --> FIX[Deterministic fixture]
    G --> C[GeoapifyClient]
    C --> GP[Geoapify Places API]
    O --> T[Shared exact OSM tag rules]
    G --> T
    T --> E[Existing Cafe list / Observer]
    M --> E
    E --> K[Kafka cafe.search.retrieved]
    K --> D[Discovery Service :8081]
    D --> FC[Filter AND / Haversine or bounds / sort / cache]
    B -->|GET cached results or details| D
    B -->|GET city autocomplete| L[LocationController / CityAutocompleteService]
    L --> C
    C --> GC[Geoapify Address Autocomplete API]
    ENV[GEOAPIFY_API_KEY server environment] -.-> C
```

Geoapify uses Places categories `catering.cafe,commercial.food_and_drink.bakery` as candidate selectors, not as keyword proof. Raw OSM tags still determine eligibility and positive keyword evidence; OSM ID and element type preserve the existing identifier format. Normalized Geoapify name/address/hours/contact can fill optional fields, but never infer keywords. Radius is converted to metres; map rectangles use visible bounds, splitting antimeridian crossings. Page size is 500 and offset increments by 500 until a short/empty page. The 20-page total guard and single 10-second deadline apply across all pages and rectangles; deduplicate by OSM ID. Do not publish incomplete results if page retrieval fails, deadline/cap is reached, or the response is malformed. Actual provider coverage, quotas and existing Kafka message limits mean the system is not an exhaustive regional export. No fallback or retries have been introduced.

### Frontend workflow

The existing location control opens the same styled picker, now with a city input, suggestion dropdown and current-location option. Type two or more characters (max 120), debounce 400 ms, cancel superseded requests, ignore late results, and show at most five city/state/country suggestions. Selecting a city sets draft coordinates and centers the interactive picker map immediately. Use location confirms draft; when entered from home, the browser opens Search Criteria with the city selected, preserving radius, keywords and sorting. Only Search submits the café request. Cancel returns to the previous search and view. Initial automatic geolocation and existing manual map behavior outside the city path remain as before. Missing/no-match results do not disable current/manual selection. Browser favicon uses the exact `icons.js` coffee path, transparent background and #3E3C6E. Small Geoapify and OSM attribution links are shown when required.

```mermaid
sequenceDiagram
    actor U as User
    participant B as Browser picker
    participant A as Application Service :8082
    participant G as Geoapify
    U->>B: Type city name
    B->>B: Debounce 400 ms and cancel stale request
    B->>A: GET /api/locations/autocomplete?q=...
    A->>G: HTTPS city lookup (server key; limit 5)
    alt Success
        G-->>A: GeoJSON city features
        A-->>B: 200 bounded city suggestions
        U->>B: Select city
        B->>B: Update draft coordinates; center picker map
        U->>B: Use location
        B->>B: Preserve radius / keywords / sort
        alt User presses Search
            B->>A: POST /api/cafes/search
            Note over A: Normal provider / Observer / Kafka flow
        else User cancels
            B->>B: Preserve previous completed search
        end
    else Missing key, failure, or no matches
        A-->>B: 502 or empty 200
        B-->>U: Offer current location or manual map
    end
    Note over B,G: No cafe search or Kafka event from typing or city selection
```

### Specifications, implementation and tests

- Current numbered specification amendment: `docs/specifications-stage7-geoapify.md` (original Word document remains the baseline; amendment supersedes affected clauses). AC-5 generalized to either live provider; AC-23–30 appended. Updated three affected original PlantUML files (class, component, search sequence) and added `07-city-autocomplete-sequence.puml`; remaining five original diagrams unchanged.
- New Java files: `GeoapifyClient`, `GeoapifyAdapter`, `GeoapifyProviderFactory`, `OsmCafeTags`, `CityAutocompleteService`, `LocationController`, `CitySuggestion`. Existing `ApplicationConfig`, `SecurityConfig`, `OverpassAdapter`, `FrontendPageController` modified narrowly. No POM, discovery-service, shared-contracts, Kafka or account changes.
- New frontend files: `autocomplete.js`, `favicon.svg`; existing shell/CSS/app.js extend location picker and attribution. Updated JavaScript tests exercise debounce, max suggestions, stale response cancellation and outage. JUnit fixture-based `GeoapifyAdapterTest`, `GeoapifyClientTest` loopback HTTP and `LocationControllerTest` MVC; existing provider and frontend tests extended. Fixtures are synthetic and do not require a real key.
- Implementation choices: keep Overpass default for backward compatibility; Geoapify recommended for live demo. Selected Geoapify without key fails startup; other providers still run, lookup unavailable without key. City lookup accepts 2–120 characters. The 500-page size and 20-page cap are protective limits, not a new product search filter. No retry, silent fallback or partial publication. City navigation temporarily carries selected public city label/coordinates in criteria URL; not a saved preference. Existing visual design retained.

### Demo talking points and verification

1. Show the same original architecture. Explain the live Overpass failure motivated extension at the Adapter/Factory seam, not a redesign. Show `ApplicationConfig` choosing one factory, raw tags mapping and original Discovery AND logic. Emphasize one overall 10-second deadline and deduplication, not 10 seconds per page. Overpass and mock remain available.
2. Run the full Maven regression, then Kafka and both services. In the Application Service terminal load the key via the secure PowerShell prompt in README and launch with `--cafelocate.provider=geoapify`. Never display the key during the demo. Open http://localhost:8082 and show the favicon. The browser Network panel should show same-origin city GET, not a direct Geoapify URL.
3. Type a city, show up to five results, select and show map recenter, preserve radius and keywords. Use location then Search. Demonstrate no POST/Kafka before Search, and that explicit Search uses the unchanged 202/poll/200 flow. Sort and open details with cached GETs only. Compare radius and map bounds. Show unavailable lookup fallback, no new account functionality. Use mock for known deterministic fixture counts; live Geoapify results vary by location and tags.
4. Review all AC-1–30. New Java tests authored, optional Node tests executed; full Maven/JUnit and browser/live verification still require Windows local execution. Original reported standalone HTTP 200 is evidence of Geoapify availability at that time, not evidence that the new integration passes.

External docs reviewed: https://apidocs.geoapify.com/docs/places/ ; https://apidocs.geoapify.com/how-to/place-discovery/paginate-place-results/ ; https://apidocs.geoapify.com/docs/geocoding/address-autocomplete/ ; https://www.geoapify.com/pricing/ .

**Current next action:** build this Stage 7 extended snapshot and test live Geoapify plus city selection locally before Stage 8. Keep updating this notebook through final acceptance and demo preparation.

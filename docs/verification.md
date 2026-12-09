# Stage 1 verification

Actual checks in the authoring environment:

- PASS: all 7 shared production Java source files compiled with OpenJDK 21 using `javac --release 19`; class-file major version 63 (Java 19).
- PASS: 46 dependency-free checks executed on JDK 21 against the compiled shared classes (defaults, valid/invalid radii, map bounds, required location, coordinate validation, named café and ID validation, immutable keyword/event collections).
- PASS: all four Maven POMs parsed as XML. This does not establish Maven dependency resolution or packaging.
- PASS: eight UML source files match original document content (apart from surrounding whitespace).
- NOT RUN: five JUnit 5 test classes, Jackson JSON round trips, full Maven reactor, Spring Boot startup, or integration/acceptance tests. Maven is not installed here and Maven Central DNS resolution failed. JDK 19.0.1 is not installed here.

Run `mvn clean verify` using your Windows JDK 19.0.1 before continuing. Kafka is not required for these stage 1 tests.

## Stage 2 verification

- Stage 1: user confirmed successful build and passing tests on Windows.
- PASS: 7 shared and 7 dependency-free new production classes compiled using JDK 21 `javac --release 19`.
- PASS: 8 independent smoke checks: mock count, determinism, unique IDs, unfiltered candidates, immutability, encoded local POST/JSON response, HTTP 503 failure, slow response body bounded by configured deadline.
- NOT RUN: new JUnit tests, Jackson adapter conversion, Spring configuration test, Maven reactor, public Overpass call. No Maven or dependency jars available locally.
- Verify with `mvn clean verify` on Windows. No Kafka or public API needed for this test suite.

## Stage 3 verification

- Stage 2: user confirmed successful build and all tests passing on Windows.
- PASS: all seven shared Java sources, new dependency-free `BrokerUnavailableException` and `SearchEventProcessor` compile with JDK 21 `javac --release 19`; shared event class-file major version 63.
- PASS: all 54 Stage 2 Java, POM and UML files are byte-for-byte unchanged; all four POMs parse as XML.
- REVIEW: Spring Boot 3.5.8 dependency BOM (Spring Kafka 3.3.11, Kafka 3.9.1); Spring Kafka 3.3 documentation for embedded KRaft, record acknowledgement and retry APIs.
- NOT RUN: dependency-backed compilation, five new JUnit test classes (14 new test methods), actual embedded Kafka startup, Spring Observer integration, and full Maven reactor. Maven and dependency jars are unavailable; Maven Central DNS resolution fails. JDK 19.0.1 is not installed here.
- Producer/consumer tests use separate embedded brokers; full two-service end-to-end acceptance tests remain future work. Stage 3 runtime consumer intentionally disabled pending Stage 4 facade.
- Verify `mvn clean verify` on Windows; no standalone Kafka, Docker or public API needed.

## Stage 4 verification

- Stage 3: user confirmed successful build and passing tests on Windows.
- PASS: shared contracts and dependency-free discovery production sources compile under JDK 21 with `javac --release 19`.
- PASS: 19 framework-independent test methods executed using temporary minimal JUnit annotation/assertion stubs and a reflection harness, not the JUnit engine. These include all new distance, chain, sorting, cache and facade processing methods. Stubs and harness are not distributed or added to Maven dependencies.
- NOT RUN: real Maven/JUnit suite, dependency-backed Spring configuration compilation, new embedded Kafka processing test, standalone Kafka and full two-service runtime. Maven/dependency JARs and JDK 19.0.1 are unavailable here.
- Verify `mvn clean verify` on Windows. No Docker, separate broker or external API required by these tests.

## Stage 5 verification

- Stage 4: user confirmed all tests pass on Windows.
- PASS: 28 dependency-free production sources (shared contracts, discovery core, new HTTP DTOs and validation exception) compiled with JDK 21 `javac --release 19`; new DTO bytecode major version 63. 18 dependency-free smoke checks passed (boxed missing coordinates/bounds, valid zero, out-of-range/non-finite coordinates, reversed/zero-area bounds, Builder defaults/map mode, DTO accessors). These are not actual JUnit or Spring MVC tests.
- New JUnit 5 classes: `SearchControllerTest` (8 methods, including 3 parameterized methods: 21 total invocations) and `CafeControllerTest` (6 methods). The former uses a mocked retrieval service, real MVC/Jackson and Spring Security; the latter imports the real DiscoveryConfig, facade/cache and CORS. Existing embedded Kafka tests remain unchanged.
- NOT RUN: full Maven reactor, new JUnit/MockMvc/Spring Security tests, dependency-backed Java compilation, or standalone broker/two-service smoke test. Maven and dependency jars are unavailable here; Maven Central DNS resolution fails; JDK 19.0.1 is not installed here.
- Verify with `mvn clean verify` on Windows; the new tests do not require a standalone Kafka broker, Docker or a public API connection. Full runtime smoke test is optional and uses a separate local broker and mock provider; see README.
- PASS: all 88 existing Java, Maven POM and original UML files preserved byte-for-byte; all four POMs parsed as XML.

## Stage 6 verification

- Stage 5: user confirmed all builds/tests pass on Windows.
- PASS: six new dependency-free account validation/error classes and seven shared contracts compiled with JDK 21 `javac --release 19`; 16 independent account validation checks passed (normalization, field errors, blank input, UTF-8 BCrypt byte limit, login required fields). Not actual JUnit execution.
- PASS: all four POMs parse as XML; 99 of 101 prior Java/POM/UML files are byte-for-byte unchanged. Only Application Service SecurityConfig and ApplicationExceptionHandler intentionally changed among those files. No dependency, shared contract, Discovery Service or original UML changes.
- New tests: AccountValidationTest (5 methods), AccountAcceptanceTest (10 methods), AccountFilePersistenceTest (1 method). 25 cumulative JUnit test classes.
- REVIEW: Spring Security 6.5 reference for explicit session context save and browser CSRF token handling: https://docs.spring.io/spring-security/reference/6.5/servlet/authentication/session-management.html and https://docs.spring.io/spring-security/reference/6.5/servlet/exploits/csrf.html .
- NOT RUN: actual Maven reactor, dependency-backed compilation, JUnit engine, Spring MVC/security sessions, BCrypt, JPA/H2 constraints or restart test. Maven and dependency jars unavailable; Maven Central DNS failed; JDK 19.0.1 not present. Verify using `mvn clean verify` locally. No separate Kafka broker, Docker or public API needed for new account tests.

## Stage 7 verification

- Stages 1–5: successful Maven builds and tests reported by user. User authorized Stage 7 after Stage 6; no independent Stage 6 logs provided.
- PASS: all four browser ES modules pass `node --check`; optional `core.test.mjs` assertions pass (radius, coordinate validation, antimeridian bounds, Haversine-based zoom and bounded polling). CSS parsed with tinycss2; four Maven POMs parse as XML; archive integrity checked.
- REVIEW: Leaflet 1.9.4 quick start / API and OSM tile usage policy (https://leafletjs.com/examples-v1/quick-start/, https://leafletjs.com/reference-1.9.4.html, https://operations.osmfoundation.org/policies/tiles/).
- NOT RUN: Maven/Spring compilation, JUnit page/real-session tests, actual Chromium/Leaflet/visual/fixture checks, live tiles, full two-service and Selenium acceptance tests. Browser launch worked but managed Chromium blocked local navigation (`ERR_BLOCKED_BY_ADMINISTRATOR`); no browser assertions or screenshots completed. CDN DNS also unavailable. Maven/dependency jars unavailable, JDK 21 rather than 19.0.1.
- Verify on Windows with `mvn clean verify`, then the README's local browser checklist. New JUnit class: FrontendPageControllerTest (3 methods). Existing AccountAcceptanceTest gains a real-session HTML assertion. Total 26 JUnit classes. No new Maven dependencies. Optional Node 22 command is not required by Java build/run.


## Stage 7 Geoapify extension verification

- User reported live Overpass failures and direct standalone Geoapify HTTP 200. This does not verify the new adapter or the integrated browser search.
- PASS: JDK compiler parser with `--release 19` parsed all 118 Java source files without syntax errors (syntax only; no dependency type resolution). All five frontend JS files pass `node --check`; existing `core.test.mjs` and new `autocomplete.test.mjs` pass. SVG path is exactly the existing coffee icon; purple stroke and transparent fill verified. Shared shell favicon and new picker inputs checked; CSS, fixture JSON and POM XML parsed. All nine UML source files have matching start/end markers (not rendered). Byte comparison confirms Discovery Service, shared contracts, all POMs and five unaffected original UML files unchanged. ZIP integrity verified before delivery.
- Authored: three new JUnit classes (GeoapifyAdapterTest, GeoapifyClientTest, LocationControllerTest), two existing test classes extended; 29 cumulative JUnit test classes. Covers raw OSM tags, ID and optional fields, radius/bounds, offset pagination/deduplication, incomplete-page failure/no publication, page cap, loopback HTTP, city limit/encoding, timeout and sanitized errors, factory configuration, public autocomplete REST, favicon and static asset availability. Synthetic sample JSON and fake test token only. No actual external API request in automated tests.
- NOT RUN: Maven reactor/JUnit, dependency-backed Java compilation, Spring context/HTTP tests, live Geoapify calls, browser visual and user-flow tests, PlantUML rendering, Selenium and full distributed integration. Maven/dependency jars unavailable and Maven Central DNS resolution failed. No real Geoapify key provided (not requested). Run README commands locally, then verify AC-23–30 before Stage 8. Prior Stage 7 browser limitation remains; Node tests are not proof of complete browser behavior.

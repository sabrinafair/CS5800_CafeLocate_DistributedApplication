# Acceptance criteria baseline

The criteria below preserve the original IDs and approved clarifications. No end-to-end acceptance criterion is claimed passed through Stage 3.

| ID | Expected behavior |
|---|---|
| AC-1 | Seven valid cafés within 20 miles listed nearest first |
| AC-2 | Five-mile radius excludes cafés farther away |
| AC-3 | Wi-Fi AND outdoor seating required |
| AC-4 | Completed search with no matching cafés: retrieving by search ID returns HTTP 200 and an empty list; empty list/map displayed |
| AC-5 | Overpass deadline: 502 UPSTREAM_UNAVAILABLE |
| AC-6 | Three cafés render three correctly positioned markers |
| AC-7 | Selecting marker displays café popup |
| AC-8 | Selecting popup displays café details |
| AC-9 | Missing café: 404 CAFE_NOT_FOUND |
| AC-10 | Missing opening hours omitted or unknown |
| AC-11 | Valid account creation: HTTP 201 |
| AC-12 | Duplicate email: HTTP 409 ACCOUNT_ALREADY_EXISTS |
| AC-13 | Missing registration fields: HTTP 400, no account created |
| AC-14 | Search accepted (202) after broker acknowledgement; results available by polling deadline |
| AC-15 | Duplicate CafesRetrievedEvent ignored while search results remain cached |
| AC-16 | Alphabetical sorting by café name |
| AC-17 | Named cafés and bakeries eligible without filters |
| AC-18 | Unnamed establishments excluded |
| AC-19 | Any approved Coffee tag qualifies for Coffee keyword |
| AC-20 | Radius outside 1–50 miles: HTTP 400 INVALID_SEARCH_CRITERIA |
| AC-21 | Radius 20 miles: map approximately 40 miles horizontal coverage |
| AC-22 | Required controls usable on desktop/mobile without unintended horizontal scrolling |

Additional existing requirements to cover: login, invalid credentials, logout/expired session, automatic registration sign-in, duplicate username, manual location, cancel search, map search ignores radius/preserves keywords, no extra upstream calls on sorting/details, cache expiry/restart, 503 broker failure, polling deadline, anonymous searches and invalid input. Unit tests do not substitute for acceptance tests.

Stage 1 unit test classes cover search defaults/validation, map bounds, named cafe contract, immutable data and event serialization. Provider and REST tests for AC-18/AC-20 remain pending, as do all other acceptance tests.

Stage 2 adds provider-level tests for AC-5 (upstream failure/deadline), AC-10 (missing hours), AC-17 (café/bakery eligibility), AC-18 (unnamed exclusion), and AC-19 (Coffee mapping). These are partial coverage only; REST status and UI acceptance assertions remain pending.

Stage 3 adds partial AC-14 coverage: real embedded-broker publication after acknowledgement, synchronous Observer and shared-event consumption with a test processor. Tests also cover upstream failure preventing publication, broker errors/timeouts, key validation and retry on processing failure. HTTP 202/503, polling, real facade processing and duplicate cache protection (AC-15) remain pending.

Stage 4 covers AC-1, AC-2, AC-3, AC-4 (completed empty versus pending), AC-9 (missing details), AC-10 (missing hours retained), AC-15 (duplicate result and expiry unchanged) and AC-16 at the discovery processing level. Tests also cover map bounds, original sorting, immutable results, cache expiry, concurrent claims and failure release. A new embedded Kafka test covers the real consumer/facade/cache path for AC-14 and AC-15. HTTP, browser and full two-service end-to-end acceptance assertions remain pending. No new acceptance criteria or functionality introduced.

Stage 5 adds HTTP contract tests for public nearby/radius/map submissions, valid 202 responses and criteria forwarding, invalid input (AC-20 and Specification 25), AC-5 status mapping, broker 503 mapping, AC-4 pending 404 then completed 200 [], AC-9 details 404, AC-10 missing hours, AC-16 cached sorting and CORS. Existing Stage 3 and Stage 4 tests cover actual broker transport and facade processing; new HTTP tests are separate from those integration tests. AC-14 full two-service HTTP-to-Kafka-to-HTTP acceptance and browser polling deadline remain pending. Account and browser criteria remain pending. No new acceptance criteria.

Stage 6 adds `AccountAcceptanceTest` for AC-11 (201, persisted hash and automatic sign-in), AC-12 (case-insensitive duplicate email 409), AC-13 (missing/malformed input 400, no account), duplicate username, login via either identifier, invalid credentials, session fixation protection, logout and expired-session logout, CSRF, public search access, both database uniqueness constraints and concurrent registration. `AccountValidationTest` covers validation limits; `AccountFilePersistenceTest` checks persistence across JPA context restart. Browser navigation/field-error presentation and full acceptance suite execution remain pending. No account preferences or events.

Stage 7 implements the browser behavior for UC-1 through UC-7, including one-second bounded polling, empty list/map display, cache-only sorting/details, map markers and popup navigation, manual location selection, icon filters, radius zoom, responsive list/map switcher, account forms and floating menu. `FrontendPageControllerTest` adds page/CSRF/asset tests; `AccountAcceptanceTest` also checks the actual registered session on the HTML page. Optional dependency-free JavaScript tests check radius validation, geographic bounds, zoom math and pending/empty/error/deadline polling. Actual browser AC-6/7/8/21/22 and full two-service REST/Kafka/browser acceptance verification remain pending. The UI is implemented but not yet verified by Selenium or live browser tests.

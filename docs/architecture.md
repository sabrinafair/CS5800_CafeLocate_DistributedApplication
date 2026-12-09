# Architecture and REST inventory

Two independent Spring Boot services isolate public API retrieval and account ownership from asynchronous discovery processing. The Kafka broker provides the service boundary for café data; REST permits the browser to request cached results without another upstream call. The shared module contains only data contracts.

| Service | Method | Path | Success |
|---|---|---|---|
| Application | POST | `/api/cafes/nearby` | 202 |
| Application | POST | `/api/cafes/search` | 202 |
| Application | POST | `/api/cafes/map-search` | 202 |
| Discovery | GET | `/api/searches/{searchId}` | 200 |
| Discovery | GET | `/api/searches/{searchId}?sort=...` | 200 |
| Discovery | GET | `/api/searches/{searchId}/cafes/{cafeId}` | 200 |
| Application | POST | `/api/accounts` | 201 |
| Application | POST | `/api/accounts/login` | 200 |
| Application | POST | `/api/accounts/logout` | 204 |
| Application | GET | `/api/locations/autocomplete?q=...` | 200 |

Stage 5 implements the three search POST endpoints and the discovery GET endpoints (including sorting). Stage 6 implements the three account POST endpoints with file-based H2 and Spring Security sessions. Kafka topic: `cafe.search.retrieved`; key: search UUID. No account data crosses Kafka. Overpass deadline 10 seconds; HTTP 502 on upstream failure, HTTP 503 on broker failure. Poll once per second for up to 10 seconds after 202. Pending or expired search returns 404 SEARCH_NOT_FOUND; completed empty results return 200 and `[]`. Café details missing returns 404 CAFE_NOT_FOUND. See original sequence diagrams for remaining errors. CORS permits browser GET requests from localhost:8082. No new gateway or service.

Stage 3 implements the Observer and broker transport. Stage 4 enables the consumer and connects it to the actual discovery facade; the Stage 3 isolated transport test still uses a test processor. Acknowledgement of publication is distinct from successful consumption.

Stage 5 JSON contract: `POST /api/cafes/nearby` accepts `{ "latitude": 34.05, "longitude": -117.75 }`. Radius and map requests use `{ "location": { "latitude": 34.05, "longitude": -117.75 }, "radiusMiles": 5, "keywords": ["WIFI"], "sortOrder": "NEAREST" }`; map requests supply `mapBounds` with north, south, east and west instead of a radius (a supplied radius is ignored). Search response: `{ "searchId": "<uuid>" }`. Results: array of `{ "cafe": { ... }, "distanceMiles": 0.7 }`; details: a single such object. Missing optional cafe information is JSON null or omitted. Errors: `{ "code": "SEARCH_NOT_FOUND", "message": "Search results are not available." }`. GET responses use no-store; browser polls until completed, not until nonempty.

Stage 6: account information is stored only in the Application Service `cafe_users` table. `AccountService` validates and hashes credentials; `AuthenticationService` verifies BCrypt hashes, explicitly saves a Spring Security context in the HTTP session, rotates session IDs and CSRF tokens, and invalidates sessions on logout. `AccountController` exposes only the three approved POST endpoints. Account input errors use 400 INVALID_ACCOUNT_INPUT, duplicate email 409 ACCOUNT_ALREADY_EXISTS, duplicate username 409 USERNAME_ALREADY_EXISTS, invalid credentials 401 INVALID_CREDENTIALS. Field-level validation messages supplement code/message. No account events or shared account classes.

Stage 7: the Application Service serves the approved page routes through `FrontendPageController` and static CSS/ES modules. The page controller adds escaped session metadata to the HTML shell; account REST endpoints and session ownership are unchanged. The browser POSTs searches/accounts to port 8082, polls and reads cached results directly on port 8081 with no credentials, and uses Leaflet to load OpenStreetMap tiles. Active search navigation uses tab-scoped sessionStorage only, with no user preferences or account data. The browser computes map zoom from radius for display only; the Discovery Service still enforces Haversine and geographic filters. No new runtime service.


## Stage 7 extension: configurable Geoapify provider and city lookup

The selected provider is now `overpass`, `mock` or `geoapify`; ApplicationConfig chooses the corresponding Factory Method creator. GeoapifyClient is Application-owned, reads `GEOAPIFY_API_KEY` from process environment and queries Places/Autocomplete over HTTPS. Its shared tag mapping is local to the two live adapters; the `Cafe` contract and Kafka event are unchanged. One 10-second deadline per Places retrieval covers pages (500 per page, maximum 20 total page requests, stop on short page) and split geographic rectangles. Failure/cap aborts the complete retrieval, 502, no event. The external provider's completeness is not guaranteed.

City autocomplete has its own GET endpoint and service; it sends only text to Geoapify and returns a bounded list of `CitySuggestion` records. No credentials, raw provider body, account info, search IDs or Kafka event cross that lookup boundary. Browser selects draft coordinates and preserves current criteria until explicit search submission. Favicon is a static SVG served on all existing page routes. No additional deployable service, database, broker topic, shared contract or runtime dependency. See `specifications-stage7-geoapify.md`.

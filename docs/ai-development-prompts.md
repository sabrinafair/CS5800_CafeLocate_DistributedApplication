# AI-assisted development record

The following is a summary (not a verbatim transcript) of the user instructions used to create this stage.

1. Review the finalized CaféLocaté specifications and assignment guidelines; identify contradictions and propose project structure before code. Do not introduce new functionality or change architecture without approval. Use Java 19.0.1, Windows, Maven and JUnit; no Docker.
2. Replace AC-14 and AC-15 with proposed café Kafka criteria, follow UML Observer, include bakeries, use specified OSM keyword mapping plus café/coffee=yes, exclude unnamed establishments, recommend radius limits, fit map zoom horizontally and use responsive design references. Adopt remaining proposed implementations. Clarify AC-4.
3. Approve proceeding with the Maven foundation, shared contracts and Builder pattern.

Stage 1 generated source, tests and project documents. The source documents were not changed. Full Maven and JUnit execution remains to be done on the user's environment.

4. User confirmed Stage 1 builds and tests pass. Continue with the already approved retrieval implementation, preserving package and service boundaries.

Stage 2 generated the two adapters, data source, HTTP client, factory hierarchy, startup configuration and retrieval tests. No changes to original UML, shared contracts or dependencies.

5. User confirmed Stage 2 builds and tests pass; explicitly approved Stage 3: Kafka and Observer communication. User also asked to refine keyword chips with more rounded edges, darker background, light slightly bolder text and more horizontal padding, preserving the cafe list style.

Stage 3 adds the synchronous observer, Kafka producer/consumer transport, acknowledgement and failure handling, embedded-broker integration tests and records the frontend styling instruction. Real discovery processing, cache, REST and frontend remain later work.

6. User confirmed Stage 3 verifications passed and approved Stage 4. They also requested a very light gray page background and options for thin bright borders on each cafe card, preserving the approved layout and keyword pills.

Stage 4 implements the remaining three patterns, Haversine, thread-safe expiration and duplicate protection, consumer activation, tests and documentation. Frontend border choice remains pending.

7. User selected neutral 1px #E1E3E8 borders and #C34F60 keyword backgrounds, then approved Minimal uppercase title and requested smaller right-aligned result count. User confirmed Stage 4 builds and all tests pass, and requested proceeding to Stage 5.

Stage 5 exposes the approved cafe search and discovery REST endpoints, centralized JSON errors, CORS and HTTP tests. Styling choices recorded for frontend stage; no account or frontend implementation yet.

8. User confirmed Stage 5 builds and all tests pass; explicitly requested Stage 6: account management, H2 persistence, registration, login/logout and Spring Security authentication.

Stage 6 implements the three existing account endpoints, real H2 uniqueness, BCrypt, server sessions, CSRF, account tests and documentation. No new service or endpoint. Exact field limits and session timeout are documented implementation choices. The frontend remains the next stage.

## Stage 7

User requested a full-width top navigation bar, design review before coding, and continuing development/demo notes. User selected outlined location control plus standalone filter icon; equal map/list desktop and mobile tabs; icon keyword selection cards; one white-panel radius slider with raspberry filled track/dial; open cafe details; floating account dropdown (no layout shift, subtle shadow); centered white login/registration forms. Final instruction: "All frontend design choices are approved. Proceed with Stage 7 frontend implementation using the approved styling and functionality. Continue updating the development and demo notes." No new backend API, runtime service or design pattern.


## Stage 7 extension — user-approved Geoapify integration

User reported original Overpass permanent ban and alternative Overpass database error; direct Geoapify Places PowerShell request returned 200. User requested third configurable adapter/client/factory, exact keyword semantics, radius/bounds, 10-second timeout, pagination, environment-only key and deterministic JUnit tests; favicon using exact existing coffee icon; 400 ms city autocomplete, at most five suggestions, map recentering, explicit Search, fallback to current/manual location, no unrelated changes; update specifications, UML, acceptance criteria, tests and README.

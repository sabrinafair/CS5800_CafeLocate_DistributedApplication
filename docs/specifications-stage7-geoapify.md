# CaféLocaté — Stage 7 specification amendment: Geoapify and city lookup

**Approved scope:** Stage 7 live API testing and user-requested provider/frontend extension (December 8, 2026). This is the current specification amendment to `cs5800_cafeApplication_distributed.docx`, sections I and II. The original Word document is retained as the historical baseline; where a clause conflicts, the approved amendment and `approved-decisions.md` govern. Original unaffected requirements continue to apply.

## I. Replacement and extended specifications

| Original specification | Updated requirement |
|---|---|
| 1. Architecture; 2. Distributed Communication | Keep two independent Spring Boot applications and Kafka. The Application Service uses the selected `CafeProvider` to retrieve candidates and create `Cafe` objects. The existing synchronous Observer publishes the same `CafesRetrievedEvent` and returns 202 only after Kafka ACK. Discovery continues to filter, sort, cache and expose existing REST reads. City lookup is an independent Application Service GET; it does not publish events. |
| 3. Frontend | Retain the approved HTML/CSS/JS/Leaflet styling and OSM tiles. All existing page routes include the same transparent indigo coffee-cup favicon. Extend the existing location picker with a city text field, a suggestion dropdown and an explicit current-location button; keep the interactive map. Include OSM attribution and Geoapify attribution near city lookup and Geoapify-provided café results. |
| 4. API Provider | At startup select one of `overpass`, `mock`, `geoapify` with Factory Method. Overpass remains the default; mock remains deterministic; Geoapify is the recommended live demo option after the reported Overpass failures. No automatic failover. `GeoapifyAdapter` uses `GeoapifyClient` and `GeoapifyProviderFactory`. |
| 5. Keywords; 24. Café Identification | Retain the eight exact positive OSM tag rules and AND across selected keywords. Geoapify categories only select candidates; raw OSM tags determine eligibility and keywords. Accept named `amenity=cafe` or `shop=bakery`; preserve node/way/relation IDs from `datasource.raw`. Use raw name or the normalized place name; exclude unnamed and invalid records. Missing evidence never implies a positive keyword. |
| 6. Location | Initial browser geolocation continues as before. City text (2–120 characters) calls the same-origin Application Service after about 400 ms of inactivity. Return at most five city suggestions with city, state when available, country and valid coordinates. Selecting a suggestion centers the picker map and sets draft coordinates. Confirm with Use location; Search is the only action that submits a new café search for a city. Preserve radius, keyword and sort choices. Cancel preserves the previous completed search. Current location and manual map remain usable when autocomplete is unavailable. |
| 7. Radius; 8. Map Searching | Geoapify circle radius is converted from miles to metres (rounded up to avoid excluding boundary candidates). Rectangle uses west,north,east,south; antimeridian-crossing bounds split into two rectangles. Discovery's Haversine/radius and inclusive geographic bounds checks remain authoritative. Search This Area continues to ignore the radius and preserve keywords. |
| 16. API Timeout | A single 10-second upstream deadline covers all Geoapify Places pages, both antimeridian rectangles, response body and conversion checks. Geoapify Autocomplete has a separate 10-second deadline per lookup. Existing Overpass timeout unchanged. Geoapify Places non-200, timeout, malformed response or incomplete pagination returns 502 UPSTREAM_UNAVAILABLE and no Kafka event. Autocomplete failure returns 502 AUTOCOMPLETE_UNAVAILABLE without changing the active search. |
| 25. Validation; 26. Error Handling | Validate city queries and returned coordinates. Short/empty city query returns 200 []; >120 chars or control characters returns 400 INVALID_LOCATION_QUERY. Valid no-match query returns 200 []. Errors do not expose the upstream response, URI or API key. |
| 28. Testing | Add deterministic JUnit 5 fixture, loopback HTTP, provider selection and REST tests; keep prior JUnit tests. Test autocomplete debounce, five-item limit, stale responses and outage fallback with optional dependency-free Node tests; verify full UI behavior locally and in Stage 8 Selenium acceptance tests. |
| 29. Design Patterns | Three concrete adapters and three concrete factories; Overpass and Geoapify share `OsmCafeTags`. No additional pattern or service introduced. |
| 30. Configuration | `cafelocate.provider=geoapify` selects live Geoapify; `GEOAPIFY_API_KEY` is an environment variable in the Application Service process only. Do not commit secrets, place them in a command-line argument, JavaScript, HTML, Kafka, logs or the repository. Geoapify selected without key fails startup clearly; Overpass/mock still start without the key, with autocomplete unavailable. |
| 31. Documentation | Update README, architecture, design-pattern inventory, acceptance criteria, PlantUML class/component/search diagrams and separate city-lookup sequence, development notes and AI prompt history. |

### Pagination and result limits (implementation policy)

- Query `/v2/places` using `catering.cafe,commercial.food_and_drink.bakery`, a circle or rectangle filter, `limit=500`, zero-based `offset`, no inferred conditions. Pages with 500 features continue; short/empty pages terminate. Deduplicate across pages and rectangles by OSM type/ID. A maximum of 20 page requests total (up to 10,000 raw features) protects quota and bounded processing. If a further page is needed, or any page fails or the deadline expires, discard the incomplete retrieval and return 502. No retry, provider failover, partial-success publication or exhaustive regional export guarantee. Broad/dense regions may hit provider optimization limits or existing Kafka message size; use a smaller area if needed. The existing broker error policy remains unchanged.
- Raw tag rules are unchanged: Coffee (`drink:coffee=yes` OR `amenity=cafe` OR `coffee=yes`); Tea (`drink:tea=yes`); Baked Goods (`pastry=yes` OR `food:cake=yes` OR `food:bagel=yes`); Wheelchair Accessible (`wheelchair=yes`); Dog Friendly (`dog=yes`); Wi-Fi (`internet_access=wlan`); Indoor Seating (`indoor_seating=yes`); Outdoor Seating (`outdoor_seating=yes`). Bakery classification alone is not proof of Baked Goods. Optional details prefer raw tags, then available normalized address, opening-hours or contact fields. Unknown remains null.

### New public REST contract (Application Service only)

`GET /api/locations/autocomplete?q=Pomona`

```json
[
  {
    "city": "Pomona",
    "state": "California",
    "country": "United States",
    "location": { "latitude": 34.055, "longitude": -117.75 }
  }
]
```

Illustrative response; state may be null for places without a state. No-store. No authentication required (public location selection); no CSRF requirement for GET, no cross-origin allowance added, no API key in browser response. `200 []` for no suggestions, `400 INVALID_LOCATION_QUERY` for invalid text, `502 AUTOCOMPLETE_UNAVAILABLE` for missing key/upstream failure. Request only city text; no browser geolocation, account or search ID is sent to autocomplete. The lookup is not a search and does not affect the cache or Kafka.

## II. Use case amendments

- **UC-1 List nearby cafés:** supporting actor becomes selected live café API (Overpass or Geoapify Places). Initial geolocation unchanged. When the user opens location selection, city lookup, current location and manual map are available. If a city is selected, center selection map, confirm location and show criteria for explicit Search; do not automatically submit nearby search for a city. If initial geolocation is denied, the same picker remains available. Manual/current-location behavior otherwise remains as before.
- **UC-2 Search cafés based on criteria:** city field in the location selection dialog accepts text, displays suggestions after the debounce, and sets the selected city label/coordinates. Map recenters on selection. Confirm Use location; criteria remain editable with existing radius and keywords. Search submits the radius request; Cancel leaves existing results unchanged. If no city suggestions or API failure, retain current-location/manual map paths.
- **UC-3 Search & select café using map:** same city-picker flow from the map's location control; preserve mobile map/list view and existing criteria. Press Search to apply city and render new centered radius map. Search This Area remains an independent explicit bounds search.
- **UC-4 through UC-7:** no functional change; shared shell adds favicon. Cached details and sorting do not call either Geoapify or Overpass.

See `acceptance-criteria.md` AC-1 through AC-30 and `uml/` for current PlantUML. No change to the assignment's seven design patterns, separate deployment, data ownership or account scope.

## External API reference

- Geoapify Places API: https://apidocs.geoapify.com/docs/places/
- Pagination: https://apidocs.geoapify.com/how-to/place-discovery/paginate-place-results/
- Address Autocomplete: https://apidocs.geoapify.com/docs/geocoding/address-autocomplete/
- Geoapify attribution and plan limits: https://www.geoapify.com/pricing/

The fixture JSON is synthetic and based on documented response structures, not a captured live result or API-key test.

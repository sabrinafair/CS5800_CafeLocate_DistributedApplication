# Seven required design patterns

| Pattern | Location / participants | Rationale | Status |
|---|---|---|---|
| Builder | shared-contracts: `CafeSearchRequest.Builder` | Stepwise construction of search criteria with validated defaults | Implemented; tests authored |
| Adapter | application: `CafeProvider`, `OverpassAdapter`, `MockCafeAdapter`, `GeoapifyAdapter` | Common contract for external and deterministic data | Implemented; tests authored |
| Factory Method | application: `CafeProviderFactory`, `OverpassProviderFactory`, `MockProviderFactory`, `GeoapifyProviderFactory` | Concrete factories choose provider at startup | Implemented; tests authored |
| Observer | application: `ApplicationEventPublisher`, `CafesRetrievedListener`, `CafeEventProducer` | Decouples retrieval from Kafka publication while waiting for acknowledgement | Implemented; tests authored |
| Facade | discovery: `CafeDiscoveryFacade` | Simplifies discovery processing and retrieval | Implemented; tests authored |
| Chain of Responsibility | discovery: `CafeFilter`, `DistanceFilter`, `KeywordFilter`, `MapBoundsFilter` | Composable linked filters | Implemented; tests authored |
| Strategy | discovery: `CafeSortStrategy`, `NearestSortStrategy`, `AlphabeticalSortStrategy` | Swappable cached result sorting | Implemented; tests authored |

All seven required design patterns are implemented through Stage 4. No additional design pattern is introduced.


Stage 7 extension demonstrates the original Adapter and Factory Method patterns in practice: `GeoapifyProviderFactory` constructs `GeoapifyAdapter` using `GeoapifyClient`; `ApplicationConfig` selects one concrete creator at startup. The new adapter translates Geoapify GeoJSON/OSM identifiers into the exact existing Cafe model. `OsmCafeTags` is shared with Overpass to keep eligibility and keyword evidence consistent. No changes are required to Discovery's Facade, Chain, Strategy, or the shared Builder and Observer event contracts. Autocomplete is a separate Application-owned lookup, not a fourth provider or additional design pattern.

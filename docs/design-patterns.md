# Seven required design patterns

| Pattern | Location / participants | Rationale | Status |
|---|---|---|---|
| Builder | shared-contracts: `CafeSearchRequest.Builder` | Stepwise construction of search criteria with validated defaults | Implemented; tests authored |
| Adapter | application: `CafeProvider`, `OverpassAdapter`, `MockCafeAdapter` | Common contract for external and deterministic data | Implemented; tests authored |
| Factory Method | application: `CafeProviderFactory`, `OverpassProviderFactory`, `MockProviderFactory` | Concrete factories choose provider at startup | Implemented; tests authored |
| Observer | application: `ApplicationEventPublisher`, `CafesRetrievedListener`, `CafeEventProducer` | Decouples retrieval from Kafka publication while waiting for acknowledgement | Implemented; tests authored |
| Facade | discovery: `CafeDiscoveryFacade` | Simplifies discovery processing and retrieval | Implemented; tests authored |
| Chain of Responsibility | discovery: `CafeFilter`, `DistanceFilter`, `KeywordFilter`, `MapBoundsFilter` | Composable linked filters | Implemented; tests authored |
| Strategy | discovery: `CafeSortStrategy`, `NearestSortStrategy`, `AlphabeticalSortStrategy` | Swappable cached result sorting | Implemented; tests authored |

All seven required design patterns are implemented through Stage 4. No additional design pattern is introduced.

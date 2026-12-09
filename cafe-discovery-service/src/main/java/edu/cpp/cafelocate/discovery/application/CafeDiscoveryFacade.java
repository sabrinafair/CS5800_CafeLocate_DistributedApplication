package edu.cpp.cafelocate.discovery.application;

import edu.cpp.cafelocate.discovery.domain.exception.*;
import edu.cpp.cafelocate.discovery.domain.filter.*;
import edu.cpp.cafelocate.discovery.domain.model.CafeResult;
import edu.cpp.cafelocate.discovery.domain.strategy.CafeSortStrategy;
import edu.cpp.cafelocate.discovery.infrastructure.cache.SearchCache;
import edu.cpp.cafelocate.shared.event.CafesRetrievedEvent;
import edu.cpp.cafelocate.shared.model.SortOrder;
import java.util.*;

/** DESIGN PATTERN: Facade (UC-1 through UC-4).
 * One entry point hides filtering, distance calculation, strategy selection and caching
 * from Kafka transport and future REST controllers. No upstream calls or account data.
 */
public class CafeDiscoveryFacade implements SearchEventProcessor {
    private final CafeFilter filterChain;
    private final Map<SortOrder, CafeSortStrategy> sortStrategies;
    private final SearchCache cache;
    private final DistanceCalculator distanceCalculator;

    public CafeDiscoveryFacade(CafeFilter filterChain, Map<SortOrder, CafeSortStrategy> sortStrategies,
                               SearchCache cache, DistanceCalculator distanceCalculator) {
        this.filterChain = Objects.requireNonNull(filterChain);
        this.sortStrategies = Map.copyOf(sortStrategies);
        for (SortOrder order : SortOrder.values()) {
            if (!this.sortStrategies.containsKey(order)) throw new IllegalArgumentException("Missing sort: " + order);
        }
        this.cache = Objects.requireNonNull(cache);
        this.distanceCalculator = Objects.requireNonNull(distanceCalculator);
    }

    @Override public void processSearch(CafesRetrievedEvent event) {
        UUID searchId = event.searchId();
        if (!cache.claim(searchId)) return;
        try {
            var request = event.request();
            var eligible = event.cafes().stream()
                    .filter(cafe -> filterChain.filter(cafe, request))
                    .map(cafe -> new CafeResult(cafe, distanceCalculator.calculateMiles(request.location(), cafe.location())))
                    .toList();
            var sorted = sortStrategies.get(request.sortOrder()).sort(eligible);
            cache.save(searchId, request.sortOrder(), sorted);
        } catch (RuntimeException | Error failure) {
            cache.release(searchId);
            throw failure;
        }
    }

    public List<CafeResult> getResults(UUID searchId, SortOrder sort) {
        var search = cache.get(searchId).orElseThrow(() -> new SearchNotFoundException(searchId.toString()));
        if (sort == null || sort == search.defaultSort()) return search.results();
        return sortStrategies.get(sort).sort(search.results());
    }

    public CafeResult getDetails(UUID searchId, String cafeId) {
        return cache.get(searchId).flatMap(search -> search.results().stream()
                .filter(result -> result.cafe().id().equals(cafeId)).findFirst())
                .orElseThrow(() -> new CafeNotFoundException(cafeId));
    }
}

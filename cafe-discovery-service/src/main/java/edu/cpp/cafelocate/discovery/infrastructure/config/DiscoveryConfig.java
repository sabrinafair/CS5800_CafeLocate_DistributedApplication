package edu.cpp.cafelocate.discovery.infrastructure.config;

import edu.cpp.cafelocate.discovery.application.CafeDiscoveryFacade;
import edu.cpp.cafelocate.discovery.domain.filter.*;
import edu.cpp.cafelocate.discovery.domain.strategy.*;
import edu.cpp.cafelocate.discovery.infrastructure.cache.SearchCache;
import edu.cpp.cafelocate.shared.model.SortOrder;
import java.time.Clock;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Assembles the UML filter chain and concrete sorting strategies. */
@Configuration
@EnableScheduling
public class DiscoveryConfig {
    @Bean public DistanceCalculator distanceCalculator() { return new DistanceCalculator(); }

    @Bean public CafeFilter filterChain(DistanceCalculator calculator) {
        return new DistanceFilter(new KeywordFilter(new MapBoundsFilter(null)), calculator);
    }

    @Bean public Map<SortOrder, CafeSortStrategy> sortStrategies() {
        return Map.of(SortOrder.NEAREST, new NearestSortStrategy(),
                SortOrder.ALPHABETICAL, new AlphabeticalSortStrategy());
    }

    @Bean public SearchCache searchCache(@Value("${cafelocate.cache.expiration:30m}") String expiration) {
        return new SearchCache(DurationStyle.detectAndParse(expiration), Clock.systemUTC());
    }

    @Bean public CafeDiscoveryFacade cafeDiscoveryFacade(CafeFilter filterChain, SearchCache cache,
                                                          DistanceCalculator calculator) {
        return new CafeDiscoveryFacade(filterChain, sortStrategies(), cache, calculator);
    }

    @Bean CacheCleanup cacheCleanup(SearchCache cache) { return new CacheCleanup(cache); }

    static class CacheCleanup {
        private final SearchCache cache;
        CacheCleanup(SearchCache cache) { this.cache = cache; }
        @Scheduled(fixedDelayString = "${cafelocate.cache.cleanup-interval-ms:60000}")
        public void removeExpired() { cache.removeExpired(); }
    }
}

package edu.cpp.cafelocate.discovery.infrastructure.cache;

import edu.cpp.cafelocate.discovery.domain.model.CachedSearch;
import edu.cpp.cafelocate.discovery.domain.model.CafeResult;
import edu.cpp.cafelocate.shared.model.SortOrder;
import java.time.Clock;
import java.time.Duration;
import java.util.*;

/** Process-local cache. One monitor protects both completed searches and in-flight claims.
 * The check and claim, as well as the save and claim removal, are atomic together.
 * The caller performs expensive discovery work outside the monitor.
 */
public class SearchCache {
    private final Map<UUID, CachedSearch> searches = new HashMap<>();
    private final Set<UUID> processingIds = new HashSet<>();
    private final Duration expiration;
    private final Clock clock;

    public SearchCache(Duration expiration, Clock clock) {
        this.expiration = Objects.requireNonNull(expiration);
        this.clock = Objects.requireNonNull(clock);
        if (expiration.isNegative() || expiration.isZero()) {
            throw new IllegalArgumentException("Positive cache expiration required.");
        }
    }

    public synchronized boolean claim(UUID searchId) {
        Objects.requireNonNull(searchId);
        return get(searchId).isEmpty() && processingIds.add(searchId);
    }

    /** Stamp creation and expiry at successful cache insertion, not event creation. */
    public synchronized void save(UUID searchId, SortOrder defaultSort, List<CafeResult> results) {
        var now = clock.instant();
        save(new CachedSearch(searchId, now, now.plus(expiration), defaultSort, results));
    }

    /** A successful claim is required before publication of a completed snapshot. */
    public synchronized void save(CachedSearch search) {
        Objects.requireNonNull(search);
        if (!processingIds.contains(search.searchId())) {
            throw new IllegalStateException("Search must be claimed before saving.");
        }
        searches.put(search.searchId(), search);
        processingIds.remove(search.searchId());
    }

    public synchronized Optional<CachedSearch> get(UUID searchId) {
        var search = searches.get(Objects.requireNonNull(searchId));
        if (search != null && !clock.instant().isBefore(search.expiresAt())) {
            searches.remove(searchId);
            return Optional.empty();
        }
        return Optional.ofNullable(search);
    }

    /** Release a failed in-flight claim so Kafka can retry. */
    public synchronized void release(UUID searchId) { processingIds.remove(searchId); }

    public synchronized void removeExpired() {
        var now = clock.instant();
        searches.values().removeIf(search -> !now.isBefore(search.expiresAt()));
    }
}

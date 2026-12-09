package edu.cpp.cafelocate.discovery.domain.model;

import edu.cpp.cafelocate.shared.model.SortOrder;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Immutable completed search snapshot; an empty list is a valid completed search. */
public record CachedSearch(UUID searchId, Instant createdAt, Instant expiresAt,
                           SortOrder defaultSort, List<CafeResult> results) {
    public CachedSearch {
        Objects.requireNonNull(searchId);
        Objects.requireNonNull(createdAt);
        Objects.requireNonNull(expiresAt);
        Objects.requireNonNull(defaultSort);
        if (!expiresAt.isAfter(createdAt)) throw new IllegalArgumentException("Expiry must follow creation.");
        results = List.copyOf(results);
    }
}

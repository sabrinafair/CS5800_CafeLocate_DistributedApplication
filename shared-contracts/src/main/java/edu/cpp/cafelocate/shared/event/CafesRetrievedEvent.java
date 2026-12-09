package edu.cpp.cafelocate.shared.event;

import edu.cpp.cafelocate.shared.model.Cafe;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Serialized cafe.search.retrieved message; no account or authentication data. */
public record CafesRetrievedEvent(UUID searchId, Instant createdAt,
                                  CafeSearchRequest request, List<Cafe> cafes) {
    public CafesRetrievedEvent {
        Objects.requireNonNull(searchId, "searchId");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(request, "request");
        cafes = List.copyOf(Objects.requireNonNull(cafes, "cafes"));
    }
}

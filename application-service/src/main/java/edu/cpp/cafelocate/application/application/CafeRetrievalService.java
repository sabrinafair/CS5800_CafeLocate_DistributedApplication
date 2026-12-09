package edu.cpp.cafelocate.application.application;

import edu.cpp.cafelocate.application.domain.provider.CafeProvider;
import edu.cpp.cafelocate.shared.event.CafesRetrievedEvent;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/** Retrieves candidates and notifies the Observer. No discovery filtering here. */
@Service
public class CafeRetrievalService {
    private final CafeProvider provider;
    private final ApplicationEventPublisher eventPublisher;

    public CafeRetrievalService(CafeProvider provider, ApplicationEventPublisher eventPublisher) {
        this.provider = provider;
        this.eventPublisher = eventPublisher;
    }

    public UUID submitSearch(CafeSearchRequest request) {
        Objects.requireNonNull(request, "request");
        var cafes = provider.retrieve(request); // Failure must not publish an event.
        UUID searchId = UUID.randomUUID();
        eventPublisher.publishEvent(new CafesRetrievedEvent(searchId, Instant.now(), request, cafes));
        // Synchronous Observer returns only after Kafka acknowledges; errors propagate.
        return searchId;
    }
}

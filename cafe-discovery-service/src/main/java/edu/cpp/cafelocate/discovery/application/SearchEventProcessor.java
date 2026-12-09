package edu.cpp.cafelocate.discovery.application;

import edu.cpp.cafelocate.shared.event.CafesRetrievedEvent;

/** Local handoff to discovery processing. Implemented by CafeDiscoveryFacade. */
@FunctionalInterface
public interface SearchEventProcessor {
    void processSearch(CafesRetrievedEvent event);
}

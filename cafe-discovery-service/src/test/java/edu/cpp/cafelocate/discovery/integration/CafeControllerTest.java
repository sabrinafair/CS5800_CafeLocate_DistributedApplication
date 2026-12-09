package edu.cpp.cafelocate.discovery.integration;

import edu.cpp.cafelocate.discovery.application.CafeDiscoveryFacade;
import edu.cpp.cafelocate.discovery.infrastructure.config.CorsConfig;
import edu.cpp.cafelocate.discovery.infrastructure.config.DiscoveryConfig;
import edu.cpp.cafelocate.discovery.web.CafeController;
import edu.cpp.cafelocate.shared.event.CafesRetrievedEvent;
import edu.cpp.cafelocate.shared.model.*;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real facade/cache and HTTP serialization; broker delivery is tested separately. */
@WebMvcTest(CafeController.class)
@Import({DiscoveryConfig.class,CorsConfig.class})
class CafeControllerTest {
    @Autowired MockMvc mvc;
    @Autowired CafeDiscoveryFacade facade;
    private final GeoPoint origin=new GeoPoint(34,-117);
    private final Cafe nearby=new Cafe("node-1","Z Cafe",origin,null,null,null,Set.of(Keyword.COFFEE));
    private final Cafe farther=new Cafe("way-2","A Bakery",new GeoPoint(34.02,-117),null,null,null,Set.of(Keyword.BAKED_GOODS));

    @Test void pendingAndCompletedEmptyAreDifferentAndNotBrowserCached() throws Exception {
        UUID id=UUID.randomUUID();
        mvc.perform(get("/api/searches/{id}",id)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SEARCH_NOT_FOUND"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL,"no-store"));
        complete(id, List.of(), SortOrder.NEAREST);
        mvc.perform(get("/api/searches/{id}",id)).andExpect(status().isOk())
                .andExpect(content().json("[]")).andExpect(header().string(HttpHeaders.CACHE_CONTROL,"no-store"));
    }

    @Test void cachedResultsCanBeSortedWithoutChangingDefault() throws Exception {
        UUID id=UUID.randomUUID(); complete(id,List.of(farther,nearby),SortOrder.NEAREST);
        mvc.perform(get("/api/searches/{id}",id)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cafe.id").value("node-1"))
                .andExpect(jsonPath("$[0].distanceMiles").value(0.0));
        mvc.perform(get("/api/searches/{id}",id).param("sort","ALPHABETICAL"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].cafe.id").value("way-2"));
        mvc.perform(get("/api/searches/{id}",id)).andExpect(jsonPath("$[0].cafe.id").value("node-1"));
    }

    @Test void cachedDefaultSortAndDetailsAreReturned() throws Exception {
        UUID id=UUID.randomUUID(); complete(id,List.of(nearby,farther),SortOrder.ALPHABETICAL);
        mvc.perform(get("/api/searches/{id}",id)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cafe.id").value("way-2"));
        mvc.perform(get("/api/searches/{id}/cafes/{cafeId}",id,"node-1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.cafe.name").value("Z Cafe"))
                .andExpect(jsonPath("$.cafe.openingHours").doesNotExist())
                .andExpect(jsonPath("$.distanceMiles").value(0.0));
    }

    @Test void missingCafeAndMissingSearchForDetailsBothReturnCafeNotFound() throws Exception {
        UUID id=UUID.randomUUID();
        mvc.perform(get("/api/searches/{id}/cafes/{cafeId}",id,"node-1"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("CAFE_NOT_FOUND"));
        complete(id,List.of(nearby),SortOrder.NEAREST);
        mvc.perform(get("/api/searches/{id}/cafes/{cafeId}",id,"node-99"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("CAFE_NOT_FOUND"));
    }

    @Test void malformedUuidAndSortReturn400() throws Exception {
        mvc.perform(get("/api/searches/not-a-uuid")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SEARCH_CRITERIA"));
        mvc.perform(get("/api/searches/{id}",UUID.randomUUID()).param("sort","NOT_A_SORT"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_SEARCH_CRITERIA"));
    }

    @Test void corsAllowsOnlyConfiguredFrontendOriginIncludingPendingResults() throws Exception {
        UUID id=UUID.randomUUID();
        mvc.perform(get("/api/searches/{id}",id).header(HttpHeaders.ORIGIN,"http://localhost:8082"))
                .andExpect(status().isNotFound())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN,"http://localhost:8082"))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
        mvc.perform(options("/api/searches/{id}",id).header(HttpHeaders.ORIGIN,"http://localhost:8082")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD,"GET"))
                .andExpect(status().isOk()).andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN,"http://localhost:8082"));
        mvc.perform(get("/api/searches/{id}",id).header(HttpHeaders.ORIGIN,"http://other.example"))
                .andExpect(status().isForbidden()).andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    private void complete(UUID id,List<Cafe> cafes,SortOrder sort) {
        var request=new CafeSearchRequest.Builder().location(origin).sortOrder(sort).build();
        facade.processSearch(new CafesRetrievedEvent(id,Instant.now(),request,cafes));
    }
}

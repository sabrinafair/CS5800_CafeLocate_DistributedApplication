package edu.cpp.cafelocate.discovery.acceptance;

import edu.cpp.cafelocate.discovery.application.CafeDiscoveryFacade;
import edu.cpp.cafelocate.discovery.domain.exception.*;
import edu.cpp.cafelocate.discovery.domain.filter.*;
import edu.cpp.cafelocate.discovery.domain.model.CafeResult;
import edu.cpp.cafelocate.discovery.domain.strategy.*;
import edu.cpp.cafelocate.discovery.infrastructure.cache.SearchCache;
import edu.cpp.cafelocate.shared.event.CafesRetrievedEvent;
import edu.cpp.cafelocate.shared.model.*;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Domain-level acceptance assertions; HTTP and browser assertions follow in later stages. */
class DiscoveryProcessingTest {
    private final GeoPoint origin = new GeoPoint(34.05,-117.75);
    private final SearchCache cache = new SearchCache(Duration.ofMinutes(30),Clock.systemUTC());
    private final DistanceCalculator calculator = new DistanceCalculator();
    private final CafeFilter chain = new DistanceFilter(new KeywordFilter(new MapBoundsFilter(null)),calculator);
    private final Map<SortOrder,CafeSortStrategy> sorts = Map.of(SortOrder.NEAREST,new NearestSortStrategy(),SortOrder.ALPHABETICAL,new AlphabeticalSortStrategy());
    private final CafeDiscoveryFacade facade = new CafeDiscoveryFacade(chain,sorts,cache,calculator);
    // Independent fixture mirrors the seven approved fictional candidates, without a service dependency.
    private final List<Cafe> cafes = List.of(
        cafe(7,"Westwood Cafe",34.30,Keyword.COFFEE,Keyword.WIFI,Keyword.OUTDOOR_SEATING),
        cafe(3,"Butter and Bloom Bakery",34.09,Keyword.BAKED_GOODS),
        cafe(5,"Little Bean",34.15,Keyword.COFFEE,Keyword.DOG_FRIENDLY,Keyword.OUTDOOR_SEATING),
        cafe(1,"Morning Brew",34.06,Keyword.COFFEE,Keyword.WIFI,Keyword.OUTDOOR_SEATING),
        cafe(6,"Almond Bakery",34.22,Keyword.BAKED_GOODS,Keyword.WHEELCHAIR_ACCESSIBLE),
        cafe(4,"Sunday Cafe",34.11,Keyword.COFFEE,Keyword.WIFI),
        cafe(2,"The Cozy Cup",34.08,Keyword.COFFEE,Keyword.TEA,Keyword.INDOOR_SEATING));
    private Cafe cafe(int id,String name,double lat,Keyword... keys) {
        return new Cafe("node-"+id,name,new GeoPoint(lat,-117.75),null,null,null,Set.of(keys));
    }
    private CafeSearchRequest.Builder request() {return new CafeSearchRequest.Builder().location(origin);}
    private CafesRetrievedEvent event(CafeSearchRequest request) {return new CafesRetrievedEvent(UUID.randomUUID(),Instant.now(),request,cafes);}
    private List<String> ids(UUID id,SortOrder sort) {return facade.getResults(id,sort).stream().map(r->r.cafe().id()).toList();}
    @Test void ac1SevenNearestFirstAndAc16ResortWithoutMutation() {
        var event=event(request().build()); facade.processSearch(event); var id=event.searchId();
        assertEquals(List.of("node-1","node-2","node-3","node-4","node-5","node-6","node-7"),ids(id,null));
        assertEquals(List.of("node-6","node-3","node-5","node-1","node-4","node-2","node-7"),ids(id,SortOrder.ALPHABETICAL));
        assertEquals("node-1",ids(id,null).get(0)); assertEquals(SortOrder.NEAREST,cache.get(id).orElseThrow().defaultSort());
        assertThrows(UnsupportedOperationException.class,()->facade.getResults(id,null).clear());
    }
    @Test void ac2FiveMilesAndAc3KeywordAndLogic() {
        var radius=event(request().radiusMiles(5).build()); facade.processSearch(radius);
        assertEquals(List.of("node-1","node-2","node-3","node-4"),ids(radius.searchId(),null));
        var keywords=event(request().keywords(Set.of(Keyword.WIFI,Keyword.OUTDOOR_SEATING)).build()); facade.processSearch(keywords);
        assertEquals(List.of("node-1","node-7"),ids(keywords.searchId(),null));
    }
    @Test void ac4CompletedEmptyDistinctFromPendingAndAc9MissingDetails() {
        var event=event(request().keywords(Set.of(Keyword.TEA,Keyword.BAKED_GOODS)).build()); var id=event.searchId();
        assertThrows(SearchNotFoundException.class,()->facade.getResults(id,null));
        facade.processSearch(event); assertEquals(List.of(),facade.getResults(id,null));
        assertThrows(CafeNotFoundException.class,()->facade.getDetails(id,"node-1"));
        assertThrows(CafeNotFoundException.class,()->facade.getDetails(UUID.randomUUID(),"node-1"));
    }
    @Test void ac15DuplicateDoesNotReplaceOrRefreshCompletedResults() {
        var event=event(request().build()); facade.processSearch(event); var before=cache.get(event.searchId()).orElseThrow();
        facade.processSearch(new CafesRetrievedEvent(event.searchId(),Instant.now(),event.request(),List.of()));
        assertSame(before,cache.get(event.searchId()).orElseThrow());
    }
    @Test void mapModeAndDetailsUseCachedSearchCenterAndOriginalSort() {
        var event=event(request().mapBounds(new MapBounds(34.3,34.14,-117.7,-117.8))
                .keywords(Set.of(Keyword.COFFEE)).sortOrder(SortOrder.ALPHABETICAL).build()); facade.processSearch(event);
        assertEquals(List.of("node-5","node-7"),ids(event.searchId(),null));
        CafeResult details=facade.getDetails(event.searchId(),"node-7"); assertEquals(17.27,details.distanceMiles(),0.05);
        assertNull(details.cafe().openingHours());
        assertThrows(CafeNotFoundException.class,()->facade.getDetails(event.searchId(),"node-1"));
    }
    @Test void failureReleasesClaimForRedelivery() {
        var attempts=new AtomicInteger(); CafeFilter failsOnce=new CafeFilter(chain) {
            @Override protected boolean matches(Cafe cafe,CafeSearchRequest request) {
                if(attempts.incrementAndGet()==1) throw new IllegalStateException("transient"); return true;
            }
        };
        var retryable=new CafeDiscoveryFacade(failsOnce,sorts,cache,calculator); var event=event(request().build());
        assertThrows(IllegalStateException.class,()->retryable.processSearch(event));
        assertTrue(cache.get(event.searchId()).isEmpty()); retryable.processSearch(event);
        assertEquals(7,retryable.getResults(event.searchId(),null).size());
    }
}

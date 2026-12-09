package edu.cpp.cafelocate.discovery.unit;

import edu.cpp.cafelocate.discovery.domain.filter.*;
import edu.cpp.cafelocate.shared.model.*;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CafeFilterTest {
    private final GeoPoint origin = new GeoPoint(34, -117);
    private final DistanceCalculator calculator = new DistanceCalculator();
    private final CafeFilter chain = new DistanceFilter(new KeywordFilter(new MapBoundsFilter(null)), calculator);
    private Cafe cafe(double lat, Set<Keyword> keys) {
        return new Cafe("node-1", "Cafe", new GeoPoint(lat,-117),null,null,null,keys);
    }
    @Test void radiusInclusiveAndOutsideRejected() {
        var target = cafe(34.05, Set.of());
        double radius = calculator.calculateMiles(origin,target.location());
        assertTrue(chain.filter(target,new CafeSearchRequest.Builder().location(origin).radiusMiles(radius).build()));
        assertFalse(chain.filter(target,new CafeSearchRequest.Builder().location(origin).radiusMiles(radius-0.01).build()));
    }
    @Test void allSelectedKeywordsRequiredAndEmptySelectionAcceptsAll() {
        var request = new CafeSearchRequest.Builder().location(origin).keywords(Set.of(Keyword.WIFI, Keyword.OUTDOOR_SEATING)).build();
        assertTrue(chain.filter(cafe(34, Set.of(Keyword.WIFI, Keyword.OUTDOOR_SEATING, Keyword.COFFEE)),request));
        assertFalse(chain.filter(cafe(34, Set.of(Keyword.WIFI)),request));
        assertFalse(chain.filter(cafe(34, Set.of()),request));
        assertTrue(chain.filter(cafe(34, Set.of()),new CafeSearchRequest.Builder().location(origin).build()));
    }
    @Test void mapModeIgnoresRadiusButRequiresBoundsAndKeywords() {
        var request = new CafeSearchRequest.Builder().location(origin)
                .mapBounds(new MapBounds(35,33,-116,-118)).keywords(Set.of(Keyword.WIFI)).build();
        assertTrue(chain.filter(cafe(35,Set.of(Keyword.WIFI)),request)); // >50 miles, on edge
        assertFalse(chain.filter(cafe(35.01,Set.of(Keyword.WIFI)),request));
        assertFalse(chain.filter(cafe(35,Set.of()),request));
    }
    @Test void rejectionShortCircuitsNextHandler() {
        var calls = new AtomicInteger();
        CafeFilter tail = new CafeFilter(null) {
            @Override protected boolean matches(Cafe c,CafeSearchRequest r) { calls.incrementAndGet(); return true; }
        };
        var head = new KeywordFilter(tail);
        var request = new CafeSearchRequest.Builder().location(origin).keywords(Set.of(Keyword.WIFI)).build();
        assertFalse(head.filter(cafe(34,Set.of()),request)); assertEquals(0,calls.get());
        assertTrue(head.filter(cafe(34,Set.of(Keyword.WIFI)),request)); assertEquals(1,calls.get());
    }
}

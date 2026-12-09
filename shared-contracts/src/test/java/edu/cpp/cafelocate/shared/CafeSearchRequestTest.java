package edu.cpp.cafelocate.shared;

import edu.cpp.cafelocate.shared.model.*;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.util.HashSet;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class CafeSearchRequestTest {
    private final GeoPoint center = new GeoPoint(34.05, -117.75);

    @Test void defaultsMatchNearbyUseCase() {
        var request = new CafeSearchRequest.Builder().location(center).build();
        assertEquals(center, request.location());
        assertEquals(20.0, request.radiusMiles().doubleValue());
        assertEquals(Set.of(), request.keywords());
        assertEquals(SortOrder.NEAREST, request.sortOrder());
        assertNull(request.mapBounds());
    }

    @ParameterizedTest
    @ValueSource(doubles = {1.0, 5.0, 20.0, 50.0, 2.5})
    void validRadius(double radius) {
        var request = new CafeSearchRequest.Builder().location(center).radiusMiles(radius).build();
        assertEquals(radius, request.radiusMiles().doubleValue());
    }

    @ParameterizedTest
    @ValueSource(doubles = {-1, 0, 0.99, 50.01, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    void invalidRadius(double radius) {
        assertThrows(IllegalArgumentException.class, () ->
                new CafeSearchRequest.Builder().location(center).radiusMiles(radius).build());
    }

    @Test void mapModeHasNoRadiusAndPreservesKeywords() {
        var bounds = new MapBounds(35, 33, -117, -118);
        var request = new CafeSearchRequest.Builder().location(center).mapBounds(bounds)
                .keywords(Set.of(Keyword.WIFI)).sortOrder(SortOrder.ALPHABETICAL).build();
        assertNull(request.radiusMiles());
        assertEquals(bounds, request.mapBounds());
        assertEquals(Set.of(Keyword.WIFI), request.keywords());
        assertEquals(SortOrder.ALPHABETICAL, request.sortOrder());
    }

    @Test void conflictingModesRejected() {
        assertThrows(IllegalArgumentException.class, () -> new CafeSearchRequest.Builder()
                .location(center).radiusMiles(20).mapBounds(new MapBounds(35, 33, -117, -118)).build());
    }

    @Test void locationRequired() {
        assertThrows(NullPointerException.class, () -> new CafeSearchRequest.Builder().build());
    }

    @Test void keywordsAreDefensivelyCopied() {
        var input = new HashSet<>(Set.of(Keyword.COFFEE));
        var builder = new CafeSearchRequest.Builder().location(center).keywords(input);
        input.add(Keyword.TEA);
        var request = builder.build();
        assertEquals(Set.of(Keyword.COFFEE), request.keywords());
        assertThrows(UnsupportedOperationException.class, () -> request.keywords().add(Keyword.TEA));
    }
}

package edu.cpp.cafelocate.shared;

import edu.cpp.cafelocate.shared.model.GeoPoint;
import edu.cpp.cafelocate.shared.model.MapBounds;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapBoundsTest {
    @Test void ordinaryBoundsIncludeEdges() {
        var bounds = new MapBounds(35, 33, -117, -118);
        assertTrue(bounds.contains(new GeoPoint(34, -117.5)));
        assertTrue(bounds.contains(new GeoPoint(35, -118)));
        assertTrue(bounds.contains(new GeoPoint(33, -117)));
        assertFalse(bounds.contains(new GeoPoint(36, -117.5)));
        assertFalse(bounds.contains(new GeoPoint(34, -119)));
    }

    @Test void antimeridianBounds() {
        var bounds = new MapBounds(10, -10, -170, 170);
        assertTrue(bounds.contains(new GeoPoint(0, 179)));
        assertTrue(bounds.contains(new GeoPoint(0, -179)));
        assertFalse(bounds.contains(new GeoPoint(0, 0)));
    }

    @Test void longitudeEndpointsReferToSameMeridian() {
        var bounds = new MapBounds(10, -10, -170, -180);
        assertTrue(bounds.contains(new GeoPoint(0, 180)));
    }

    @Test void invalidBoundsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new MapBounds(33, 35, -117, -118));
        assertThrows(IllegalArgumentException.class, () -> new MapBounds(35, 35, -117, -118));
        assertThrows(IllegalArgumentException.class, () -> new MapBounds(35, 33, -118, -118));
        assertThrows(IllegalArgumentException.class, () -> new MapBounds(91, 33, -117, -118));
        assertThrows(IllegalArgumentException.class, () -> new MapBounds(10, -10, -180, 180));
    }
}

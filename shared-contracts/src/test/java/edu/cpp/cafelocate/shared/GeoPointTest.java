package edu.cpp.cafelocate.shared;

import edu.cpp.cafelocate.shared.model.GeoPoint;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GeoPointTest {
    @Test void validBoundaryCoordinates() {
        assertDoesNotThrow(() -> new GeoPoint(90, 180));
        assertDoesNotThrow(() -> new GeoPoint(-90, -180));
    }
    @Test void invalidCoordinates() {
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(91, 0));
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(-91, 0));
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(0, 181));
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(0, -181));
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(Double.NaN, 0));
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(0, Double.POSITIVE_INFINITY));
    }
}

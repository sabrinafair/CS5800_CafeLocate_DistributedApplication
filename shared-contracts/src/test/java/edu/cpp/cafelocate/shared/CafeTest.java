package edu.cpp.cafelocate.shared;

import edu.cpp.cafelocate.shared.model.*;
import org.junit.jupiter.api.Test;
import java.util.HashSet;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class CafeTest {
    private final GeoPoint location = new GeoPoint(34, -117);

    @Test void namedCafeAllowsUnknownOptionalDetails() {
        var cafe = new Cafe("node-1", " Cafe One ", location, null, null, null, null);
        assertEquals("Cafe One", cafe.name());
        assertNull(cafe.openingHours());
        assertTrue(cafe.keywords().isEmpty());
    }
    @Test void unnamedCafeRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Cafe("node-1", "  ", location, null, null, null, null));
        assertThrows(IllegalArgumentException.class, () -> new Cafe("node-1", null, location, null, null, null, null));
    }
    @Test void osmElementTypeDistinguishesIds() {
        var a = new Cafe("node-1", "Cafe One", location, null, null, null, null);
        var b = new Cafe("way-1", "Cafe Two", location, null, null, null, null);
        assertNotEquals(a.id(), b.id());
        assertThrows(IllegalArgumentException.class, () -> new Cafe("1", "Cafe", location, null, null, null, null));
    }
    @Test void keywordsCannotBeMutated() {
        var input = new HashSet<>(Set.of(Keyword.COFFEE));
        var cafe = new Cafe("node-1", "Cafe", location, null, null, null, input);
        input.clear();
        assertEquals(Set.of(Keyword.COFFEE), cafe.keywords());
        assertThrows(UnsupportedOperationException.class, () -> cafe.keywords().clear());
    }
}

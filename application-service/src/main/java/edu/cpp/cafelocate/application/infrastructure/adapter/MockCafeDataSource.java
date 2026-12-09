package edu.cpp.cafelocate.application.infrastructure.adapter;

import edu.cpp.cafelocate.shared.model.*;
import java.util.List;
import java.util.Set;

/** Fixed fictional data for deterministic tests. Reference location: (34.05, -117.75).
 * Seven named candidates within 20 miles of that point, with mixed distances and keywords.
 */
public class MockCafeDataSource {
    private final List<Cafe> cafes = List.of(
        cafe(1, "Morning Brew", 34.06, Set.of(Keyword.COFFEE, Keyword.WIFI, Keyword.OUTDOOR_SEATING)),
        cafe(2, "The Cozy Cup", 34.08, Set.of(Keyword.COFFEE, Keyword.TEA, Keyword.INDOOR_SEATING)),
        cafe(3, "Butter and Bloom Bakery", 34.09, Set.of(Keyword.BAKED_GOODS)),
        cafe(4, "Sunday Cafe", 34.11, Set.of(Keyword.COFFEE, Keyword.WIFI)),
        cafe(5, "Little Bean", 34.15, Set.of(Keyword.COFFEE, Keyword.DOG_FRIENDLY, Keyword.OUTDOOR_SEATING)),
        cafe(6, "Almond Bakery", 34.22, Set.of(Keyword.BAKED_GOODS, Keyword.WHEELCHAIR_ACCESSIBLE)),
        cafe(7, "Westwood Cafe", 34.30, Set.of(Keyword.COFFEE, Keyword.WIFI, Keyword.OUTDOOR_SEATING))
    );
    public List<Cafe> getCafes() { return cafes; }
    private static Cafe cafe(long id, String name, double latitude, Set<Keyword> keywords) {
        return new Cafe("node-" + id, name, new GeoPoint(latitude, -117.75), null, null, null, keywords);
    }
}

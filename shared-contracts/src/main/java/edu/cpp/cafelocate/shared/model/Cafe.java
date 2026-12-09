package edu.cpp.cafelocate.shared.model;

import java.util.Objects;
import java.util.Set;

/** Shared contract for a named cafe or bakery; optional details may be null. */
public record Cafe(String id, String name, GeoPoint location, String address,
                   String openingHours, String phoneNumber, Set<Keyword> keywords) {
    public Cafe {
        if (id == null || !id.matches("(?:node|way|relation)-[1-9][0-9]*")) {
            throw new IllegalArgumentException("Cafe ID must contain the OSM element type and ID.");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("A cafe or bakery must have a name.");
        }
        name = name.strip();
        Objects.requireNonNull(location, "location");
        keywords = keywords == null ? Set.of() : Set.copyOf(keywords);
    }
}

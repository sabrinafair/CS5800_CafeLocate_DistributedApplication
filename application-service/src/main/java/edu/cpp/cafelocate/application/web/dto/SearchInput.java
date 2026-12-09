package edu.cpp.cafelocate.application.web.dto;

import edu.cpp.cafelocate.shared.model.*;
import java.util.Set;

/** HTTP input uses boxed coordinates so an omitted field cannot silently become zero. */
public record SearchInput(LocationInput location, Double radiusMiles, Set<Keyword> keywords,
                          BoundsInput mapBounds, SortOrder sortOrder) {
    public record LocationInput(Double latitude, Double longitude) {
        public GeoPoint toGeoPoint() {
            if (latitude == null || longitude == null) {
                throw new IllegalArgumentException("Latitude and longitude are required.");
            }
            return new GeoPoint(latitude, longitude);
        }
    }
    public record BoundsInput(Double north, Double south, Double east, Double west) {
        public MapBounds toMapBounds() {
            if (north == null || south == null || east == null || west == null) {
                throw new IllegalArgumentException("All four map boundaries are required.");
            }
            return new MapBounds(north, south, east, west);
        }
    }
}

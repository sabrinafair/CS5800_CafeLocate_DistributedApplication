package edu.cpp.cafelocate.shared.request;

import edu.cpp.cafelocate.shared.model.GeoPoint;
import edu.cpp.cafelocate.shared.model.Keyword;
import edu.cpp.cafelocate.shared.model.MapBounds;
import edu.cpp.cafelocate.shared.model.SortOrder;
import java.util.Objects;
import java.util.Set;

/** Immutable criteria shared through Kafka; radius and bounds are alternative modes. */
public record CafeSearchRequest(GeoPoint location, Double radiusMiles, Set<Keyword> keywords,
                                MapBounds mapBounds, SortOrder sortOrder) {
    public static final double MIN_RADIUS_MILES = 1.0;
    public static final double DEFAULT_RADIUS_MILES = 20.0;
    public static final double MAX_RADIUS_MILES = 50.0;

    public CafeSearchRequest {
        Objects.requireNonNull(location, "Search location is required.");
        keywords = keywords == null ? Set.of() : Set.copyOf(keywords);
        sortOrder = sortOrder == null ? SortOrder.NEAREST : sortOrder;
        if (mapBounds != null) {
            if (radiusMiles != null) {
                throw new IllegalArgumentException("Radius and map bounds are alternative search modes.");
            }
        } else {
            radiusMiles = radiusMiles == null ? DEFAULT_RADIUS_MILES : radiusMiles;
            if (!Double.isFinite(radiusMiles) || radiusMiles < MIN_RADIUS_MILES
                    || radiusMiles > MAX_RADIUS_MILES) {
                throw new IllegalArgumentException("Radius must be between 1 and 50 miles.");
            }
        }
    }

    /**
     * DESIGN PATTERN: Builder (UC-1, UC-2, UC-3).
     * Constructs complex criteria step by step without a long positional constructor
     * at call sites. Defaults and invariants are applied in one place by the product
     * constructor, including when JSON is deserialized. The map controller will
     * intentionally omit any previous radius before building map-mode criteria.
     */
    public static final class Builder {
        private GeoPoint location;
        private Double radiusMiles;
        private Set<Keyword> keywords = Set.of();
        private MapBounds mapBounds;
        private SortOrder sortOrder;

        public Builder location(GeoPoint location) {
            this.location = location;
            return this;
        }

        public Builder radiusMiles(double radius) {
            this.radiusMiles = radius;
            return this;
        }

        public Builder keywords(Set<Keyword> keywords) {
            this.keywords = keywords == null ? Set.of() : Set.copyOf(keywords);
            return this;
        }

        public Builder mapBounds(MapBounds bounds) {
            this.mapBounds = bounds;
            return this;
        }

        public Builder sortOrder(SortOrder order) {
            this.sortOrder = order;
            return this;
        }

        public CafeSearchRequest build() {
            return new CafeSearchRequest(location, radiusMiles, keywords, mapBounds, sortOrder);
        }
    }
}

package edu.cpp.cafelocate.shared.model;

import java.util.Objects;

/** Inclusive geographic rectangle; west > east means crossing the antimeridian. */
public record MapBounds(double north, double south, double east, double west) {
    public MapBounds {
        new GeoPoint(north, east);
        new GeoPoint(south, west);
        if (north <= south || east == west || (west == 180 && east == -180)) {
            throw new IllegalArgumentException("Map bounds must enclose a nonzero area.");
        }
    }

    public boolean contains(GeoPoint location) {
        Objects.requireNonNull(location, "location");
        if (location.latitude() < south || location.latitude() > north) {
            return false;
        }
        double longitude = location.longitude();
        return containsLongitude(longitude)
                || (longitude == 180 && containsLongitude(-180))
                || (longitude == -180 && containsLongitude(180));
    }

    private boolean containsLongitude(double longitude) {
        return west < east ? longitude >= west && longitude <= east
                : longitude >= west || longitude <= east;
    }
}

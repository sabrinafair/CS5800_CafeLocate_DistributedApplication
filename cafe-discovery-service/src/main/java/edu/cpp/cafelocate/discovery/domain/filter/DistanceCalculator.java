package edu.cpp.cafelocate.discovery.domain.filter;

import edu.cpp.cafelocate.shared.model.GeoPoint;

/** Straight-line geographic distance, not a driving distance. */
public class DistanceCalculator {
    private static final double EARTH_RADIUS_MILES = 3958.7613;

    public double calculateMiles(GeoPoint from, GeoPoint to) {
        double lat1 = Math.toRadians(from.latitude());
        double lat2 = Math.toRadians(to.latitude());
        double dLat = lat2 - lat1;
        double dLon = Math.toRadians(to.longitude() - from.longitude());
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.pow(Math.sin(dLon / 2), 2);
        // Roundoff near antipodal points must not produce NaN.
        a = Math.max(0, Math.min(1, a));
        return 2 * EARTH_RADIUS_MILES * Math.asin(Math.sqrt(a));
    }
}

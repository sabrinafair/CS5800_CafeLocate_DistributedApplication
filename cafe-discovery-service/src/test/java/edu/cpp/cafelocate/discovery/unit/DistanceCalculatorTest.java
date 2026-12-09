package edu.cpp.cafelocate.discovery.unit;

import edu.cpp.cafelocate.discovery.domain.filter.DistanceCalculator;
import edu.cpp.cafelocate.shared.model.GeoPoint;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DistanceCalculatorTest {
    private final DistanceCalculator calculator = new DistanceCalculator();
    @Test void coincidentPointsHaveZeroDistance() {
        var point = new GeoPoint(34, -117);
        assertEquals(0.0, calculator.calculateMiles(point, point));
    }
    @Test void oneDegreeAtEquatorIsAbout69MilesAndSymmetric() {
        var a = new GeoPoint(0, 0); var b = new GeoPoint(0, 1);
        assertEquals(69.09, calculator.calculateMiles(a, b), 0.02);
        assertEquals(calculator.calculateMiles(a,b), calculator.calculateMiles(b,a), 1e-10);
    }
    @Test void datelineAndAntipodalDistancesAreFinite() {
        assertEquals(138.19, calculator.calculateMiles(new GeoPoint(0,179), new GeoPoint(0,-179)), 0.03);
        assertEquals(12436.8, calculator.calculateMiles(new GeoPoint(0,0),new GeoPoint(0,180)), 1);
    }
}

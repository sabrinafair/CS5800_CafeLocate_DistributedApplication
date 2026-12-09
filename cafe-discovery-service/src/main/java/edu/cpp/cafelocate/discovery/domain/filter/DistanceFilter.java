package edu.cpp.cafelocate.discovery.domain.filter;

import edu.cpp.cafelocate.shared.model.Cafe;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import java.util.Objects;

/** Chain handler: inclusive radius limit; bypassed for visible-map searches. */
public class DistanceFilter extends CafeFilter {
    private final DistanceCalculator calculator;
    public DistanceFilter(CafeFilter next, DistanceCalculator calculator) {
        super(next);
        this.calculator = Objects.requireNonNull(calculator);
    }
    @Override protected boolean matches(Cafe cafe, CafeSearchRequest request) {
        return request.mapBounds() != null
                || calculator.calculateMiles(request.location(), cafe.location()) <= request.radiusMiles();
    }
}

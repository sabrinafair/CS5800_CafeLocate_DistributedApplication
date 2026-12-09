package edu.cpp.cafelocate.discovery.domain.filter;

import edu.cpp.cafelocate.shared.model.Cafe;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;

/** Chain handler: visible rectangular bounds, including edges; skipped in radius mode. */
public class MapBoundsFilter extends CafeFilter {
    public MapBoundsFilter(CafeFilter next) { super(next); }
    @Override protected boolean matches(Cafe cafe, CafeSearchRequest request) {
        return request.mapBounds() == null || request.mapBounds().contains(cafe.location());
    }
}

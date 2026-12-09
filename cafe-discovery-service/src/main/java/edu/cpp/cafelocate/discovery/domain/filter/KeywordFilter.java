package edu.cpp.cafelocate.discovery.domain.filter;

import edu.cpp.cafelocate.shared.model.Cafe;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;

/** Chain handler: AND semantics. Absent/unconfirmed evidence cannot match. */
public class KeywordFilter extends CafeFilter {
    public KeywordFilter(CafeFilter next) { super(next); }
    @Override protected boolean matches(Cafe cafe, CafeSearchRequest request) {
        return cafe.keywords().containsAll(request.keywords());
    }
}

package edu.cpp.cafelocate.discovery.domain.filter;

import edu.cpp.cafelocate.shared.model.Cafe;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;

/** DESIGN PATTERN: Chain of Responsibility (UC-2, UC-3).
 * Each linked handler owns one criterion. A rejection short-circuits the chain;
 * otherwise the next handler decides whether the cafe remains eligible.
 */
public abstract class CafeFilter {
    private final CafeFilter next;

    protected CafeFilter(CafeFilter next) { this.next = next; }

    public final boolean filter(Cafe cafe, CafeSearchRequest request) {
        return matches(cafe, request) && (next == null || next.filter(cafe, request));
    }

    protected abstract boolean matches(Cafe cafe, CafeSearchRequest request);
}

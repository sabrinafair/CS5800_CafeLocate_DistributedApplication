package edu.cpp.cafelocate.discovery.domain.model;

import edu.cpp.cafelocate.shared.model.Cafe;
import java.util.Objects;

/** Discovery-owned result, including distance from the original search center. */
public record CafeResult(Cafe cafe, double distanceMiles) {
    public CafeResult {
        Objects.requireNonNull(cafe, "cafe");
        if (!Double.isFinite(distanceMiles) || distanceMiles < 0) {
            throw new IllegalArgumentException("Distance must be finite and nonnegative.");
        }
    }
}

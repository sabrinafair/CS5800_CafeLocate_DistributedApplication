package edu.cpp.cafelocate.discovery.domain.strategy;

import edu.cpp.cafelocate.discovery.domain.model.CafeResult;
import java.util.Comparator;
import java.util.List;

/** Concrete Strategy: nearest first; name and ID break ties deterministically. */
public class NearestSortStrategy implements CafeSortStrategy {
    @Override public List<CafeResult> sort(List<CafeResult> cafes) {
        return cafes.stream().sorted(Comparator.comparingDouble(CafeResult::distanceMiles)
                .thenComparing(r -> r.cafe().name(), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(r -> r.cafe().id())).toList();
    }
}

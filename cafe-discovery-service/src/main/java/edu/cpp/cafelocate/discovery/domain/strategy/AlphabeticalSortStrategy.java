package edu.cpp.cafelocate.discovery.domain.strategy;

import edu.cpp.cafelocate.discovery.domain.model.CafeResult;
import java.util.Comparator;
import java.util.List;

/** Concrete Strategy: case-insensitive A-Z; ID breaks equal-name ties. */
public class AlphabeticalSortStrategy implements CafeSortStrategy {
    @Override public List<CafeResult> sort(List<CafeResult> cafes) {
        return cafes.stream().sorted(Comparator.comparing((CafeResult r) -> r.cafe().name(),
                String.CASE_INSENSITIVE_ORDER).thenComparing(r -> r.cafe().id())).toList();
    }
}

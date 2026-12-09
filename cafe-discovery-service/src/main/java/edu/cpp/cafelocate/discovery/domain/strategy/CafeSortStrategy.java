package edu.cpp.cafelocate.discovery.domain.strategy;

import edu.cpp.cafelocate.discovery.domain.model.CafeResult;
import java.util.List;

/** DESIGN PATTERN: Strategy (UC-1, UC-2).
 * Sorting algorithms share this contract and are selected by SortOrder at runtime.
 * Each returns a new immutable ordering; cached results are never mutated.
 */
public interface CafeSortStrategy {
    List<CafeResult> sort(List<CafeResult> cafes);
}

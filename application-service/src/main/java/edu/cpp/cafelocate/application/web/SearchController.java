package edu.cpp.cafelocate.application.web;

import edu.cpp.cafelocate.application.application.CafeRetrievalService;
import edu.cpp.cafelocate.application.web.dto.SearchAccepted;
import edu.cpp.cafelocate.application.web.dto.SearchInput;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** UC-1 to UC-3. Builds validated criteria before invoking retrieval. */
@RestController
@RequestMapping(value = "/api/cafes", produces = MediaType.APPLICATION_JSON_VALUE)
public class SearchController {
    private final CafeRetrievalService retrieval;

    public SearchController(CafeRetrievalService retrieval) { this.retrieval = retrieval; }

    @PostMapping(value = "/nearby", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SearchAccepted> listNearby(@RequestBody SearchInput.LocationInput location) {
        // Builder defaults: 20 miles, no selected keywords, nearest.
        return submit(build(() -> new CafeSearchRequest.Builder().location(location.toGeoPoint()).build()));
    }

    @PostMapping(value = "/search", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SearchAccepted> search(@RequestBody SearchInput input) {
        return submit(build(() -> {
            if (input.mapBounds() != null) {
                throw new IllegalArgumentException("Use map-search for map boundaries.");
            }
            var builder = base(input);
            if (input.radiusMiles() != null) builder.radiusMiles(input.radiusMiles());
            return builder.build();
        }));
    }

    @PostMapping(value = "/map-search", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SearchAccepted> searchMap(@RequestBody SearchInput input) {
        return submit(build(() -> {
            if (input.mapBounds() == null) throw new IllegalArgumentException("Map boundaries are required.");
            // Ignore any previous radius; keep keywords and sorting from the submitted criteria.
            return base(input).mapBounds(input.mapBounds().toMapBounds()).build();
        }));
    }

    private CafeSearchRequest.Builder base(SearchInput input) {
        if (input.location() == null) throw new IllegalArgumentException("Search location is required.");
        if (input.keywords() != null && input.keywords().stream().anyMatch(java.util.Objects::isNull)) {
            throw new IllegalArgumentException("Keywords cannot contain null values.");
        }
        return new CafeSearchRequest.Builder().location(input.location().toGeoPoint())
                .keywords(input.keywords()).sortOrder(input.sortOrder());
    }

    private CafeSearchRequest build(java.util.function.Supplier<CafeSearchRequest> supplier) {
        try { return supplier.get(); }
        catch (IllegalArgumentException ex) { throw new InvalidSearchCriteriaException(ex.getMessage(), ex); }
    }

    private ResponseEntity<SearchAccepted> submit(CafeSearchRequest request) {
        // No catch here: upstream and broker exceptions are mapped by controller advice.
        return ResponseEntity.accepted().body(new SearchAccepted(retrieval.submitSearch(request)));
    }
}

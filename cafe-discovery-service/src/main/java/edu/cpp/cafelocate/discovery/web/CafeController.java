package edu.cpp.cafelocate.discovery.web;

import edu.cpp.cafelocate.discovery.application.CafeDiscoveryFacade;
import edu.cpp.cafelocate.discovery.domain.model.CafeResult;
import edu.cpp.cafelocate.shared.model.SortOrder;
import java.util.List;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** UC-1 to UC-4. All reads are served exclusively from the discovery cache. */
@RestController
@RequestMapping(value = "/api/searches", produces = MediaType.APPLICATION_JSON_VALUE)
public class CafeController {
    private final CafeDiscoveryFacade facade;
    public CafeController(CafeDiscoveryFacade facade) { this.facade = facade; }

    @GetMapping("/{searchId}")
    public ResponseEntity<List<CafeResult>> getResults(@PathVariable("searchId") UUID searchId,
                                      @RequestParam(name = "sort", required = false) SortOrder sort) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(facade.getResults(searchId, sort));
    }

    @GetMapping("/{searchId}/cafes/{cafeId}")
    public ResponseEntity<CafeResult> getDetails(@PathVariable("searchId") UUID searchId,
                                 @PathVariable("cafeId") String cafeId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(facade.getDetails(searchId, cafeId));
    }
}

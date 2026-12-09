package edu.cpp.cafelocate.application.web;

import edu.cpp.cafelocate.application.application.CityAutocompleteService;
import edu.cpp.cafelocate.application.domain.exception.UpstreamUnavailableException;
import edu.cpp.cafelocate.application.web.dto.CitySuggestion;
import edu.cpp.cafelocate.application.web.dto.ErrorResponse;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/** Independent public lookup. Never submits a cafe search or publishes an event. */
@RestController
@RequestMapping("/api/locations")
public class LocationController {
    private final CityAutocompleteService service;
    public LocationController(CityAutocompleteService service) { this.service = service; }
    @GetMapping("/autocomplete")
    public ResponseEntity<?> autocomplete(@RequestParam(name="q", defaultValue="") String query) {
        String q = query.strip();
        if (q.length() > 120 || q.codePoints().anyMatch(Character::isISOControl))
            return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).body(new ErrorResponse("INVALID_LOCATION_QUERY", "Enter a city name of at most 120 characters."));
        if (q.length() < 2) return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(java.util.List.<CitySuggestion>of());
        try { return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.suggest(q)); }
        catch (UpstreamUnavailableException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).cacheControl(CacheControl.noStore()).body(new ErrorResponse("AUTOCOMPLETE_UNAVAILABLE", "City suggestions unavailable. Use current location or select a point on the map."));
        }
    }
}

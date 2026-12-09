package edu.cpp.cafelocate.application.application;

import edu.cpp.cafelocate.application.infrastructure.adapter.GeoapifyClient;
import edu.cpp.cafelocate.application.web.dto.CitySuggestion;
import edu.cpp.cafelocate.shared.model.GeoPoint;
import java.util.*;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;

@Service
public class CityAutocompleteService {
    private final GeoapifyClient client;
    public CityAutocompleteService(GeoapifyClient client) { this.client = client; }
    public List<CitySuggestion> suggest(String query) {
        Set<CitySuggestion> results = new LinkedHashSet<>();
        for (JsonNode feature : client.autocomplete(query)) {
            JsonNode p = feature.path("properties");
            if (!"city".equals(p.path("result_type").asText())) continue;
            String city = text(p,"city"), country = text(p,"country");
            if (city == null || country == null || !p.path("lat").isNumber() || !p.path("lon").isNumber()) continue;
            try {
                results.add(new CitySuggestion(city, text(p,"state"), country, new GeoPoint(p.path("lat").doubleValue(), p.path("lon").doubleValue())));
            } catch (IllegalArgumentException e) { continue; }
            if (results.size() == 5) break;
        }
        return List.copyOf(results);
    }
    private static String text(JsonNode p, String key) {
        JsonNode n = p.path(key); return n.isTextual() && !n.asText().isBlank() ? n.asText().strip() : null;
    }
}

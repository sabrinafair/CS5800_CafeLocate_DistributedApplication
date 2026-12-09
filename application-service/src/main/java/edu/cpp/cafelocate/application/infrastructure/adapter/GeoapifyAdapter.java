package edu.cpp.cafelocate.application.infrastructure.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import edu.cpp.cafelocate.application.domain.exception.UpstreamUnavailableException;
import edu.cpp.cafelocate.application.domain.provider.CafeProvider;
import edu.cpp.cafelocate.shared.model.*;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import java.util.*;
import static edu.cpp.cafelocate.application.infrastructure.adapter.OsmCafeTags.*;

/** Adapter: raw OSM tags, existing Cafe contract, no selected-keyword filtering here. */
public class GeoapifyAdapter implements CafeProvider {
    static final int PAGE_SIZE = 500;
    static final int MAX_PAGES = 20; // total across all rectangles, fail rather than silently truncate
    private final GeoapifyClient client;
    public GeoapifyAdapter(GeoapifyClient client) { this.client = Objects.requireNonNull(client); }

    @Override public List<Cafe> retrieve(CafeSearchRequest request) {
        long deadline = client.deadline();
        Map<String,Cafe> cafes = new LinkedHashMap<>();
        int pages = 0;
        for (String filter : filters(request)) {
            for (int offset = 0; ; offset += PAGE_SIZE) {
                if (++pages > MAX_PAGES) throw new UpstreamUnavailableException("Geoapify result limit reached; narrow the search area.");
                JsonNode features = client.places(filter, PAGE_SIZE, offset, deadline);
                if (features.size() > PAGE_SIZE) throw new UpstreamUnavailableException("Geoapify returned an oversized page.");
                for (JsonNode feature : features) {
                    client.checkDeadline(deadline);
                    Cafe cafe = convert(feature);
                    if (cafe != null) cafes.putIfAbsent(cafe.id(), cafe);
                }
                if (features.size() < PAGE_SIZE) break;
            }
        }
        client.checkDeadline(deadline);
        return List.copyOf(cafes.values());
    }
    private static List<String> filters(CafeSearchRequest request) {
        MapBounds b = request.mapBounds();
        if (b == null) {
            GeoPoint p = request.location();
            return List.of("circle:" + p.longitude() + "," + p.latitude() + "," + Math.ceil(request.radiusMiles()*1609.344));
        }
        if (b.west() < b.east()) return List.of(rect(b.west(), b.north(), b.east(), b.south()));
        List<String> areas = new ArrayList<>();
        if (b.west() < 180) areas.add(rect(b.west(), b.north(), 180, b.south()));
        if (b.east() > -180) areas.add(rect(-180, b.north(), b.east(), b.south()));
        return areas;
    }
    private static String rect(double w, double n, double e, double s) { return "rect:" + w + "," + n + "," + e + "," + s; }
    private static Cafe convert(JsonNode feature) {
        JsonNode p = feature.path("properties"), raw = p.path("datasource").path("raw");
        String name = first(text(raw,"name"), text(p,"name"));
        if (name == null || !eligibleKind(raw)) return null;
        String type = switch (raw.path("osm_type").asText()) {
            case "n", "node" -> "node"; case "w", "way" -> "way"; case "r", "relation" -> "relation"; default -> null;
        };
        if (type == null) return null;
        JsonNode idNode = raw.path("osm_id");
        if (!(idNode.isTextual() || idNode.isIntegralNumber())) return null;
        try {
            long id = Long.parseLong(idNode.asText());
            if (id <= 0) return null;
            JsonNode lat = p.path("lat"), lon = p.path("lon");
            if (!lat.isNumber() || !lon.isNumber()) {
                JsonNode geometry = feature.path("geometry");
                if (!"Point".equals(geometry.path("type").asText())) return null;
                lat = geometry.path("coordinates").path(1); lon = geometry.path("coordinates").path(0);
            }
            if (!lat.isNumber() || !lon.isNumber()) return null;
            return new Cafe(type + "-" + id, name, new GeoPoint(lat.doubleValue(), lon.doubleValue()),
                    first(address(raw), text(p,"formatted")), first(text(raw,"opening_hours"), text(p,"opening_hours")),
                    first(first(text(raw,"phone"), text(raw,"contact:phone")), text(p.path("contact"),"phone")), keywords(raw));
        } catch (IllegalArgumentException e) { return null; }
    }
}

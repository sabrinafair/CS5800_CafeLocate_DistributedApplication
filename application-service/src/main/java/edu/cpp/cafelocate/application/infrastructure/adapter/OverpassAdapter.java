package edu.cpp.cafelocate.application.infrastructure.adapter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.cpp.cafelocate.application.domain.exception.UpstreamUnavailableException;
import edu.cpp.cafelocate.application.domain.provider.CafeProvider;
import edu.cpp.cafelocate.shared.model.*;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import java.util.*;
import static edu.cpp.cafelocate.application.infrastructure.adapter.OsmCafeTags.*;

/** DESIGN PATTERN: Adapter. Translates Overpass queries and OSM JSON into the CafeProvider
 * contract, so retrieval does not depend on external data formats. Discovery owns final
 * radius/bounds and keyword filtering and sorting; this adapter only selects candidates. */
public class OverpassAdapter implements CafeProvider {
    private final OverpassClient client;
    private final ObjectMapper mapper;

    public OverpassAdapter(OverpassClient client, ObjectMapper mapper) {
        this.client = Objects.requireNonNull(client);
        this.mapper = Objects.requireNonNull(mapper);
    }

    @Override
    public List<Cafe> retrieve(CafeSearchRequest request) {
        return convertResponse(client.executeQuery(buildQuery(Objects.requireNonNull(request))));
    }

    private String buildQuery(CafeSearchRequest request) {
        StringBuilder query = new StringBuilder("[out:json][timeout:")
                .append(client.timeoutSeconds()).append("];(");
        MapBounds bounds = request.mapBounds();
        if (bounds == null) {
            GeoPoint point = request.location();
            appendSelectors(query, "(around:" + request.radiusMiles() * 1609.344 + ","
                    + point.latitude() + "," + point.longitude() + ")");
        } else if (bounds.west() > bounds.east()) {
            if (bounds.west() < 180) appendSelectors(query, box(bounds.south(), bounds.west(), bounds.north(), 180));
            if (bounds.east() > -180) appendSelectors(query, box(bounds.south(), -180, bounds.north(), bounds.east()));
        } else {
            appendSelectors(query, box(bounds.south(), bounds.west(), bounds.north(), bounds.east()));
        }
        return query.append(");out center;").toString();
    }

    private static String box(double south, double west, double north, double east) {
        return "(" + south + "," + west + "," + north + "," + east + ")";
    }

    private static void appendSelectors(StringBuilder query, String area) {
        query.append("nwr[\"amenity\"=\"cafe\"][\"name\"]").append(area).append(';')
             .append("nwr[\"shop\"=\"bakery\"][\"name\"]").append(area).append(';');
    }

    private List<Cafe> convertResponse(String json) {
        try {
            JsonNode root = mapper.readTree(json);
            if (root == null || !root.isObject() || root.hasNonNull("remark") || !root.path("elements").isArray()) {
                throw new UpstreamUnavailableException("Overpass returned an incomplete or invalid response.");
            }
            Map<String, Cafe> cafes = new LinkedHashMap<>();
            for (JsonNode element : root.path("elements")) {
                Cafe cafe = convertElement(element);
                if (cafe != null) cafes.putIfAbsent(cafe.id(), cafe);
            }
            return List.copyOf(cafes.values());
        } catch (JsonProcessingException e) {
            throw new UpstreamUnavailableException("Overpass returned malformed JSON.", e);
        }
    }

    private Cafe convertElement(JsonNode element) {
        JsonNode tags = element.path("tags");
        String name = text(tags, "name");
        if (!eligible(tags)) return null;
        String type = element.path("type").asText();
        if (!Set.of("node", "way", "relation").contains(type)) return null;
        JsonNode id = element.path("id");
        if (!id.isIntegralNumber() || !id.canConvertToLong() || id.longValue() <= 0) return null;
        JsonNode coordinates = "node".equals(type) ? element : element.path("center");
        JsonNode lat = coordinates.path("lat"), lon = coordinates.path("lon");
        if (!lat.isNumber() || !lon.isNumber()) return null;
        GeoPoint location;
        try { location = new GeoPoint(lat.doubleValue(), lon.doubleValue()); }
        catch (IllegalArgumentException e) { return null; }
        return new Cafe(type + "-" + id.longValue(), name, location, address(tags),
                text(tags, "opening_hours"), first(text(tags, "phone"), text(tags, "contact:phone")), keywords(tags));
    }

}

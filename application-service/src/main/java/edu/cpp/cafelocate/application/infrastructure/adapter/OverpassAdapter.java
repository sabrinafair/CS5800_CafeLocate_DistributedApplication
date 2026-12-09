package edu.cpp.cafelocate.application.infrastructure.adapter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.cpp.cafelocate.application.domain.exception.UpstreamUnavailableException;
import edu.cpp.cafelocate.application.domain.provider.CafeProvider;
import edu.cpp.cafelocate.shared.model.*;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import java.util.*;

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
        boolean isCafe = has(tags, "amenity", "cafe");
        if (name == null || (!isCafe && !has(tags, "shop", "bakery"))) return null;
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

    private static Set<Keyword> keywords(JsonNode tags) {
        EnumSet<Keyword> result = EnumSet.noneOf(Keyword.class);
        if (has(tags,"drink:coffee","yes") || has(tags,"amenity","cafe") || has(tags,"coffee","yes")) result.add(Keyword.COFFEE);
        if (has(tags,"drink:tea","yes")) result.add(Keyword.TEA);
        if (has(tags,"pastry","yes") || has(tags,"food:cake","yes") || has(tags,"food:bagel","yes")) result.add(Keyword.BAKED_GOODS);
        if (has(tags,"wheelchair","yes")) result.add(Keyword.WHEELCHAIR_ACCESSIBLE);
        if (has(tags,"dog","yes")) result.add(Keyword.DOG_FRIENDLY);
        if (has(tags,"internet_access","wlan")) result.add(Keyword.WIFI);
        if (has(tags,"indoor_seating","yes")) result.add(Keyword.INDOOR_SEATING);
        if (has(tags,"outdoor_seating","yes")) result.add(Keyword.OUTDOOR_SEATING);
        return result;
    }

    private static String address(JsonNode tags) {
        String full = text(tags, "addr:full");
        if (full != null) return full;
        String street = join(" ", text(tags,"addr:housenumber"), text(tags,"addr:street"));
        String city = join(" ", text(tags,"addr:city"), text(tags,"addr:state"), text(tags,"addr:postcode"));
        return join(", ", street, city, text(tags,"addr:country"));
    }
    private static String join(String separator, String... values) {
        List<String> parts = Arrays.stream(values).filter(Objects::nonNull).toList();
        return parts.isEmpty() ? null : String.join(separator, parts);
    }
    private static String first(String a, String b) { return a == null ? b : a; }
    private static boolean has(JsonNode tags, String key, String value) { return value.equals(text(tags,key)); }
    private static String text(JsonNode tags, String key) {
        JsonNode value = tags.path(key);
        return value.isTextual() && !value.textValue().isBlank() ? value.textValue().strip() : null;
    }
}

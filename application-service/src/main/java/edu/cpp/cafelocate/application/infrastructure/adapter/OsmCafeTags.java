package edu.cpp.cafelocate.application.infrastructure.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import edu.cpp.cafelocate.shared.model.Keyword;
import java.util.*;

/** Exact positive OSM tag rules shared by both live adapters. */
final class OsmCafeTags {
    private OsmCafeTags() {}
    static boolean eligible(JsonNode tags) {
        return text(tags, "name") != null && eligibleKind(tags);
    }
    static boolean eligibleKind(JsonNode tags) {
        return has(tags, "amenity", "cafe") || has(tags, "shop", "bakery");
    }
    static Set<Keyword> keywords(JsonNode tags) {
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

    static String address(JsonNode tags) {
        String full = text(tags, "addr:full");
        if (full != null) return full;
        String street = join(" ", text(tags,"addr:housenumber"), text(tags,"addr:street"));
        String city = join(" ", text(tags,"addr:city"), text(tags,"addr:state"), text(tags,"addr:postcode"));
        return join(", ", street, city, text(tags,"addr:country"));
    }
    static String join(String separator, String... values) {
        List<String> parts = Arrays.stream(values).filter(Objects::nonNull).toList();
        return parts.isEmpty() ? null : String.join(separator, parts);
    }
    static String first(String a, String b) { return a == null ? b : a; }
    static boolean has(JsonNode tags, String key, String value) { return value.equals(text(tags,key)); }
    static String text(JsonNode tags, String key) {
        JsonNode value = tags.path(key);
        return value.isTextual() && !value.textValue().isBlank() ? value.textValue().strip() : null;
    }
}

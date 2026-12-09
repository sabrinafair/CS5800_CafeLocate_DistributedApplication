package edu.cpp.cafelocate.application.infrastructure.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.cpp.cafelocate.application.domain.exception.UpstreamUnavailableException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** Server-only transport. No URI, body, upstream exception or secret is exposed in errors. */
public class GeoapifyClient {
    private final URI places, autocomplete;
    private final String apiKey;
    private final Duration timeout;
    private final ObjectMapper mapper;
    private final HttpClient http;

    public GeoapifyClient(URI places, URI autocomplete, String apiKey, Duration timeout, ObjectMapper mapper) {
        this.places = validate(places); this.autocomplete = validate(autocomplete);
        this.apiKey = Objects.requireNonNull(apiKey).strip();
        this.timeout = Objects.requireNonNull(timeout); this.mapper = Objects.requireNonNull(mapper);
        if (timeout.isZero() || timeout.isNegative() || timeout.compareTo(Duration.ofSeconds(10)) > 0)
            throw new IllegalArgumentException("Geoapify timeout must be positive and at most 10 seconds.");
        http = HttpClient.newBuilder().connectTimeout(timeout).followRedirects(HttpClient.Redirect.NEVER).build();
    }
    private static URI validate(URI uri) {
        if (uri == null || uri.getHost() == null || uri.getRawQuery() != null || uri.getRawFragment() != null || uri.getUserInfo() != null
                || !("https".equals(uri.getScheme()) || ("http".equals(uri.getScheme()) && Set.of("localhost", "127.0.0.1", "[::1]").contains(uri.getHost()))))
            throw new IllegalArgumentException("Geoapify endpoint must use HTTPS (HTTP allowed only for loopback tests).");
        return uri;
    }
    public boolean configured() { return !apiKey.isBlank(); }
    public long deadline() { return System.nanoTime() + timeout.toNanos(); }
    public void checkDeadline(long deadline) {
        if (deadline - System.nanoTime() <= 0) throw failure("Geoapify request timed out.");
    }
    public JsonNode places(String filter, int limit, int offset, long deadline) {
        return get(places, Map.of("categories", "catering.cafe,commercial.food_and_drink.bakery",
                "filter", filter, "limit", Integer.toString(limit), "offset", Integer.toString(offset)), deadline);
    }
    public JsonNode autocomplete(String text) {
        return get(autocomplete, Map.of("text", text, "type", "city", "limit", "5", "format", "geojson"), deadline());
    }
    private JsonNode get(URI endpoint, Map<String,String> parameters, long deadline) {
        if (!configured()) throw failure("Geoapify is not configured.");
        checkDeadline(deadline);
        CompletableFuture<HttpResponse<String>> pending = null;
        try {
            StringJoiner query = new StringJoiner("&");
            parameters.forEach((k,v) -> query.add(encode(k) + "=" + encode(v)));
            query.add("apiKey=" + encode(apiKey));
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint + "?" + query))
                    .timeout(Duration.ofNanos(Math.max(1, deadline - System.nanoTime())))
                    .header("Accept", "application/json").GET().build();
            pending = http.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            var response = pending.get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
            if (response.statusCode() != 200) throw failure("Geoapify returned HTTP " + response.statusCode() + ".");
            JsonNode root = mapper.readTree(response.body());
            if (root == null || !"FeatureCollection".equals(root.path("type").asText()) || !root.path("features").isArray())
                throw failure("Geoapify returned an invalid response.");
            checkDeadline(deadline);
            return root.path("features");
        } catch (UpstreamUnavailableException e) { throw e; }
        catch (InterruptedException e) {
            if (pending != null) pending.cancel(true);
            Thread.currentThread().interrupt(); throw failure("Geoapify request interrupted.");
        } catch (TimeoutException e) {
            if (pending != null) pending.cancel(true);
            throw failure("Geoapify request timed out.");
        } catch (Exception e) {
            if (pending != null) pending.cancel(true);
            throw failure("Geoapify request failed or returned malformed JSON.");
        }
    }
    private static String encode(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }
    private static UpstreamUnavailableException failure(String text) { return new UpstreamUnavailableException(text); }
}

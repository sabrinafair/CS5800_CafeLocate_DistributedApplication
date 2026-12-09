package edu.cpp.cafelocate.application.infrastructure.adapter;

import edu.cpp.cafelocate.application.domain.exception.UpstreamUnavailableException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** HTTP transport for Overpass. One request, no retries or provider fallback. */
public class OverpassClient {
    private final URI endpoint;
    private final Duration timeout;
    private final HttpClient client;

    public OverpassClient(URI endpoint, Duration timeout) {
        this.endpoint = Objects.requireNonNull(endpoint);
        this.timeout = Objects.requireNonNull(timeout);
        if (!("http".equalsIgnoreCase(endpoint.getScheme()) || "https".equalsIgnoreCase(endpoint.getScheme()))
                || endpoint.getHost() == null || timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("A valid Overpass URL and positive timeout are required.");
        }
        this.client = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    public long timeoutSeconds() {
        return Math.max(1, timeout.toSeconds());
    }

    public String executeQuery(String query) {
        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .timeout(timeout)
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("data=" + URLEncoder.encode(query, StandardCharsets.UTF_8)))
                .build();
        // The future completes only after the entire response body is read. The bounded wait
        // covers slow bodies as well as delayed headers; the request timeout alone may not.
        long start = System.nanoTime();
        var pending = client.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        try {
            long remaining = timeout.toNanos() - (System.nanoTime() - start);
            HttpResponse<String> response = pending.get(Math.max(0, remaining), TimeUnit.NANOSECONDS);
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new UpstreamUnavailableException("Overpass returned HTTP " + response.statusCode());
            }
            return response.body();
        } catch (TimeoutException e) {
            pending.cancel(true);
            throw new UpstreamUnavailableException("Overpass request timed out.", e);
        } catch (InterruptedException e) {
            pending.cancel(true);
            Thread.currentThread().interrupt();
            throw new UpstreamUnavailableException("Overpass request interrupted.", e);
        } catch (ExecutionException e) {
            throw new UpstreamUnavailableException("Overpass request failed.", e.getCause());
        }
    }
}

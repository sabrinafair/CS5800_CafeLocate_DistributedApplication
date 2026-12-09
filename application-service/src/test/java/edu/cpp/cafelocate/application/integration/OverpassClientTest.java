package edu.cpp.cafelocate.application.integration;

import com.sun.net.httpserver.HttpServer;
import edu.cpp.cafelocate.application.domain.exception.UpstreamUnavailableException;
import edu.cpp.cafelocate.application.infrastructure.adapter.OverpassClient;
import org.junit.jupiter.api.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

/** Local HTTP stub only: exercises actual HTTP, never contacts the public API. */
class OverpassClientTest {
    private HttpServer server;
    private URI endpoint;
    @BeforeEach void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        endpoint = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/interpreter");
    }
    @AfterEach void stop() { server.stop(0); }
    @Test void sendsEncodedPostAndReadsJson() {
        AtomicReference<String> method = new AtomicReference<>(), body = new AtomicReference<>();
        server.createContext("/interpreter", exchange -> {
            try (exchange) {
                method.set(exchange.getRequestMethod());
                body.set(URLDecoder.decode(new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8),StandardCharsets.UTF_8));
                byte[] bytes = "{\"elements\":[]}".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200,bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        server.start();
        String query = "[out:json];nwr[amenity=cafe];out center;";
        assertEquals("{\"elements\":[]}", new OverpassClient(endpoint,Duration.ofSeconds(5)).executeQuery(query));
        assertEquals("POST",method.get());
        assertEquals("data="+query,body.get());
    }
    @Test void nonSuccessfulHttpStatusFails() {
        server.createContext("/interpreter", exchange -> { try (exchange) { exchange.sendResponseHeaders(503,-1); } });
        server.start();
        assertThrows(UpstreamUnavailableException.class, () -> new OverpassClient(endpoint,Duration.ofSeconds(5)).executeQuery("query"));
    }
    @Test void slowBodyCannotExceedConfiguredDeadline() {
        server.createContext("/interpreter", exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(200,20);
                exchange.getResponseBody().write('{');
                exchange.getResponseBody().flush();
                try { Thread.sleep(2500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
        });
        server.start();
        var client = new OverpassClient(endpoint,Duration.ofMillis(400));
        assertTimeout(Duration.ofSeconds(2), () -> assertThrows(UpstreamUnavailableException.class, () -> client.executeQuery("query")));
    }
}

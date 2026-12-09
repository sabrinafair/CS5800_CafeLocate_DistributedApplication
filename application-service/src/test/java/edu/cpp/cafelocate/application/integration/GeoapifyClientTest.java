package edu.cpp.cafelocate.application.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import edu.cpp.cafelocate.application.application.CityAutocompleteService;
import edu.cpp.cafelocate.application.domain.exception.UpstreamUnavailableException;
import edu.cpp.cafelocate.application.infrastructure.adapter.*;
import edu.cpp.cafelocate.shared.model.GeoPoint;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import org.junit.jupiter.api.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

/** Real loopback HTTP, no external API, credentials or Kafka needed. */
class GeoapifyClientTest {
    private HttpServer server;
    private ExecutorService workers;
    private URI base;
    private final List<Map<String,String>> queries = new CopyOnWriteArrayList<>();
    private static final String TEST_TOKEN = "fixture-token-not-a-real-key";
    @BeforeEach void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        workers = Executors.newCachedThreadPool(); server.setExecutor(workers);
        base = URI.create("http://127.0.0.1:"+server.getAddress().getPort()); server.start();
    }
    @AfterEach void stop() { server.stop(0); workers.shutdownNow(); }
    private GeoapifyClient client(Duration timeout) { return new GeoapifyClient(base.resolve("/places"),base.resolve("/autocomplete"),TEST_TOKEN,timeout,new ObjectMapper()); }
    private byte[] fixture(String name) throws Exception { try(var in=getClass().getResourceAsStream("/fixtures/"+name+".json")){return in.readAllBytes();} }
    private void respond(String path, int status, byte[] body, long sleep) {
        server.createContext(path, x -> { try {
            Map<String,String> q = new HashMap<>(); for(String pair:x.getRequestURI().getRawQuery().split("&")) { String[] kv=pair.split("=",2); q.put(URLDecoder.decode(kv[0],StandardCharsets.UTF_8), URLDecoder.decode(kv[1],StandardCharsets.UTF_8)); } queries.add(q);
            if(sleep>0) Thread.sleep(sleep);
            x.sendResponseHeaders(status,body.length); x.getResponseBody().write(body);
        } catch(Exception ignored) { } finally { x.close(); } });
    }
    @Test void sendsCircleCategoriesAndSecretOnlyUpstream() throws Exception {
        respond("/places",200,fixture("geoapify-places"),0);
        var found = new GeoapifyAdapter(client(Duration.ofSeconds(10))).retrieve(new CafeSearchRequest.Builder().location(new GeoPoint(34.05,-117.75)).radiusMiles(5).build());
        assertEquals(4,found.size()); var q=queries.get(0);
        assertEquals("circle:-117.75,34.05,8047.0",q.get("filter"));
        assertEquals("catering.cafe,commercial.food_and_drink.bakery",q.get("categories"));
        assertEquals("500",q.get("limit")); assertEquals("0",q.get("offset")); assertEquals(TEST_TOKEN,q.get("apiKey"));
        assertFalse(q.containsKey("conditions"));
    }
    @Test void cityAutocompleteEncodesQueryAndReturnsOnlyValidCityFields() throws Exception {
        respond("/autocomplete",200,fixture("geoapify-autocomplete"),0);
        var result=new CityAutocompleteService(client(Duration.ofSeconds(10))).suggest("Pomona & São");
        assertEquals(2,result.size()); assertEquals("California",result.get(0).state()); assertEquals("United States",result.get(0).country());
        assertEquals(new GeoPoint(34.055,-117.75),result.get(0).location());
        var q=queries.get(0); assertEquals("Pomona & São",q.get("text")); assertEquals("city",q.get("type")); assertEquals("5",q.get("limit")); assertEquals("geojson",q.get("format"));
        assertFalse(result.toString().contains(TEST_TOKEN));
    }
    @Test void autocompleteEnforcesFiveResultsEvenIfProviderReturnsMore() throws Exception {
        var mapper = new ObjectMapper(); var root = mapper.createObjectNode(); root.put("type","FeatureCollection");
        var features = root.putArray("features");
        for (int i=0;i<7;i++) { var p=features.addObject().putObject("properties"); p.put("result_type","city"); p.put("city","City "+i); p.put("country","Test Country"); p.put("lat",i); p.put("lon",10); }
        respond("/autocomplete",200,mapper.writeValueAsBytes(root),0);
        var result=new CityAutocompleteService(client(Duration.ofSeconds(10))).suggest("Ci");
        assertEquals(5,result.size()); assertNull(result.get(0).state());
    }
    @Test void upstreamErrorDoesNotExposeBodyOrKey() {
        respond("/places",429,TEST_TOKEN.getBytes(StandardCharsets.UTF_8),0);
        var c=client(Duration.ofSeconds(10)); var e=assertThrows(UpstreamUnavailableException.class,()->c.places("circle:0,0,1000",500,0,c.deadline()));
        assertFalse(e.toString().contains(TEST_TOKEN)); assertNull(e.getCause());
    }
    @Test void malformedJsonFailsWithoutLeakingResponse() {
        respond("/places",200,("invalid " + TEST_TOKEN).getBytes(StandardCharsets.UTF_8),0);
        var c=client(Duration.ofSeconds(10)); var e=assertThrows(UpstreamUnavailableException.class,()->c.places("circle:0,0,1000",500,0,c.deadline()));
        assertFalse(e.toString().contains(TEST_TOKEN)); assertNull(e.getCause());
    }
    @Test void deadlineCoversSlowUpstreamAndIsSharedAcrossCalls() throws Exception {
        respond("/places",200,fixture("geoapify-places"),0);
        respond("/autocomplete",200,fixture("geoapify-autocomplete"),1500);
        var c=client(Duration.ofMillis(350));
        long start=System.nanoTime(); assertThrows(UpstreamUnavailableException.class,()->c.autocomplete("Pomona"));
        assertTrue(Duration.ofNanos(System.nanoTime()-start).toMillis()<1400);
        long expired=c.deadline(); Thread.sleep(400);
        assertThrows(UpstreamUnavailableException.class,()->c.places("circle:0,0,1000",500,500,expired));
        assertEquals(0,queries.stream().filter(q->q.containsKey("offset")).count());
    }
    @Test void missingKeyNeverContactsServer() {
        var c=new GeoapifyClient(base.resolve("/places"),base.resolve("/autocomplete"),"",Duration.ofSeconds(10),new ObjectMapper());
        assertThrows(UpstreamUnavailableException.class,()->c.autocomplete("Pomona")); assertTrue(queries.isEmpty());
    }
}

package edu.cpp.cafelocate.application.unit;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.cpp.cafelocate.application.infrastructure.adapter.*;
import edu.cpp.cafelocate.application.infrastructure.factory.*;
import edu.cpp.cafelocate.shared.model.*;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import org.junit.jupiter.api.Test;
import java.net.URI;
import java.time.Duration;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class ProviderFactoryTest {
    @Test void concreteFactoriesCreateDifferentAdapters() {
        CafeProviderFactory real = new OverpassProviderFactory(URI.create("http://localhost:12345"), Duration.ofSeconds(10), new ObjectMapper());
        CafeProviderFactory mock = new MockProviderFactory();
        assertInstanceOf(OverpassAdapter.class, real.createProvider());
        assertInstanceOf(MockCafeAdapter.class, mock.createProvider());
    }
    @Test void mockIsDeterministicAndLeavesFinalFilteringToDiscovery() {
        var provider = new MockProviderFactory().createProvider();
        var request = new CafeSearchRequest.Builder().location(new GeoPoint(34.05,-117.75))
                .radiusMiles(1).keywords(Set.of(Keyword.WIFI)).build();
        var results = provider.retrieve(request);
        assertEquals(7, results.size());
        assertEquals(results, provider.retrieve(request));
        assertEquals(7, results.stream().map(Cafe::id).distinct().count());
        assertTrue(results.stream().anyMatch(c -> !c.keywords().contains(Keyword.WIFI)));
        assertThrows(UnsupportedOperationException.class, () -> results.clear());
    }
}

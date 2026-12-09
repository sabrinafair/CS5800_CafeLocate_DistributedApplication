package edu.cpp.cafelocate.application.infrastructure.factory;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.cpp.cafelocate.application.domain.provider.CafeProvider;
import edu.cpp.cafelocate.application.infrastructure.adapter.OverpassAdapter;
import edu.cpp.cafelocate.application.infrastructure.adapter.OverpassClient;
import java.net.URI;
import java.time.Duration;

/** DESIGN PATTERN: Factory Method, concrete creator for the live Overpass adapter. */
public class OverpassProviderFactory extends CafeProviderFactory {
    private final URI endpoint;
    private final Duration timeout;
    private final ObjectMapper mapper;
    public OverpassProviderFactory(URI endpoint, Duration timeout, ObjectMapper mapper) {
        this.endpoint = endpoint;
        this.timeout = timeout;
        this.mapper = mapper;
    }
    @Override public CafeProvider createProvider() {
        return new OverpassAdapter(new OverpassClient(endpoint, timeout), mapper);
    }
}

package edu.cpp.cafelocate.application.infrastructure.adapter;

import edu.cpp.cafelocate.application.domain.provider.CafeProvider;
import edu.cpp.cafelocate.shared.model.Cafe;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import java.util.List;
import java.util.Objects;

/** DESIGN PATTERN: Adapter. Exposes deterministic mock data through the same CafeProvider
 * contract as Overpass. Returns candidates without filtering, sorting or network calls. */
public class MockCafeAdapter implements CafeProvider {
    private final MockCafeDataSource source;
    public MockCafeAdapter(MockCafeDataSource source) { this.source = Objects.requireNonNull(source); }
    @Override public List<Cafe> retrieve(CafeSearchRequest request) {
        Objects.requireNonNull(request);
        return source.getCafes();
    }
}

package edu.cpp.cafelocate.application.infrastructure.factory;

import edu.cpp.cafelocate.application.domain.provider.CafeProvider;
import edu.cpp.cafelocate.application.infrastructure.adapter.MockCafeAdapter;
import edu.cpp.cafelocate.application.infrastructure.adapter.MockCafeDataSource;

/** DESIGN PATTERN: Factory Method, concrete creator for the offline adapter. */
public class MockProviderFactory extends CafeProviderFactory {
    @Override public CafeProvider createProvider() { return new MockCafeAdapter(new MockCafeDataSource()); }
}

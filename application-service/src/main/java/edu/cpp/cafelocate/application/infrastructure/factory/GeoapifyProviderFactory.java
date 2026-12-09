package edu.cpp.cafelocate.application.infrastructure.factory;

import edu.cpp.cafelocate.application.domain.provider.CafeProvider;
import edu.cpp.cafelocate.application.infrastructure.adapter.GeoapifyAdapter;
import edu.cpp.cafelocate.application.infrastructure.adapter.GeoapifyClient;

/** Concrete Factory Method creator for the third provider. */
public class GeoapifyProviderFactory extends CafeProviderFactory {
    private final GeoapifyClient client;
    public GeoapifyProviderFactory(GeoapifyClient client) { this.client = client; }
    @Override public CafeProvider createProvider() {
        if (!client.configured()) throw new IllegalStateException("Set GEOAPIFY_API_KEY before selecting the geoapify provider.");
        return new GeoapifyAdapter(client);
    }
}

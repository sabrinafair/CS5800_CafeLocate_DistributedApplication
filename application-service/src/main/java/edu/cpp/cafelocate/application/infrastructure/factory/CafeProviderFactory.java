package edu.cpp.cafelocate.application.infrastructure.factory;

import edu.cpp.cafelocate.application.domain.provider.CafeProvider;

/** DESIGN PATTERN: Factory Method. Concrete creator subclasses implement the factory
 * method; startup configuration selects a creator without constructing adapters directly. */
public abstract class CafeProviderFactory {
    public abstract CafeProvider createProvider();
}

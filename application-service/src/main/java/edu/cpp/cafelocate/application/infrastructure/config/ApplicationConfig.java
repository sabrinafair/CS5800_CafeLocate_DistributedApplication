package edu.cpp.cafelocate.application.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.cpp.cafelocate.application.domain.provider.CafeProvider;
import edu.cpp.cafelocate.application.infrastructure.factory.*;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Selects exactly one Factory Method creator at startup; the resulting provider is a singleton bean. */
@Configuration
public class ApplicationConfig {
    @Bean
    public CafeProvider cafeProvider(@Value("${cafelocate.provider:overpass}") String provider,
                                     @Value("${cafelocate.overpass.url}") String url,
                                     @Value("${cafelocate.overpass.timeout:10s}") String timeout,
                                     ObjectMapper mapper) {
        CafeProviderFactory factory = switch (provider) {
            case "overpass" -> new OverpassProviderFactory(URI.create(url), DurationStyle.detectAndParse(timeout), mapper);
            case "mock" -> new MockProviderFactory();
            default -> throw new IllegalArgumentException("Unknown cafe provider: " + provider);
        };
        return factory.createProvider();
    }
}

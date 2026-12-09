package edu.cpp.cafelocate.application.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.cpp.cafelocate.application.domain.provider.CafeProvider;
import edu.cpp.cafelocate.application.infrastructure.factory.*;
import java.net.URI;
import edu.cpp.cafelocate.application.infrastructure.adapter.GeoapifyClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Selects exactly one Factory Method creator at startup; the resulting provider is a singleton bean. */
@Configuration
public class ApplicationConfig {
    @Bean
    public GeoapifyClient geoapifyClient(@Value("${GEOAPIFY_API_KEY:}") String key,
            @Value("${cafelocate.geoapify.places-url:https://api.geoapify.com/v2/places}") String places,
            @Value("${cafelocate.geoapify.autocomplete-url:https://api.geoapify.com/v1/geocode/autocomplete}") String autocomplete,
            @Value("${cafelocate.geoapify.timeout:10s}") String timeout, ObjectMapper mapper) {
        return new GeoapifyClient(URI.create(places), URI.create(autocomplete), key, DurationStyle.detectAndParse(timeout), mapper);
    }
    @Bean
    public CafeProvider cafeProvider(@Value("${cafelocate.provider:overpass}") String provider,
                                     @Value("${cafelocate.overpass.url}") String url,
                                     @Value("${cafelocate.overpass.timeout:10s}") String timeout,
                                     ObjectMapper mapper, GeoapifyClient geoapify) {
        CafeProviderFactory factory = switch (provider) {
            case "overpass" -> new OverpassProviderFactory(URI.create(url), DurationStyle.detectAndParse(timeout), mapper);
            case "geoapify" -> new GeoapifyProviderFactory(geoapify);
            case "mock" -> new MockProviderFactory();
            default -> throw new IllegalArgumentException("Unknown cafe provider: " + provider);
        };
        return factory.createProvider();
    }
}

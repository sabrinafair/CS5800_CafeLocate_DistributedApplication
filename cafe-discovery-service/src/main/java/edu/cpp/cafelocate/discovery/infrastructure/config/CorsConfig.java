package edu.cpp.cafelocate.discovery.infrastructure.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Browser reads go directly from Application Service origin to Discovery Service. */
@Configuration
public class CorsConfig implements WebMvcConfigurer {
    private final String allowedOrigin;
    public CorsConfig(@Value("${cafelocate.cors.allowed-origin:http://localhost:8082}") String allowedOrigin) {
        this.allowedOrigin = allowedOrigin;
    }

    @Override public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/searches/**")
                .allowedOrigins(allowedOrigin).allowedMethods("GET").allowedHeaders("Accept", "Content-Type")
                .allowCredentials(false);
    }
}

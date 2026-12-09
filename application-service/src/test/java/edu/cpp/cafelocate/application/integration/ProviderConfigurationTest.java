package edu.cpp.cafelocate.application.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.cpp.cafelocate.application.domain.provider.CafeProvider;
import edu.cpp.cafelocate.application.infrastructure.adapter.*;
import edu.cpp.cafelocate.application.infrastructure.config.ApplicationConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import static org.assertj.core.api.Assertions.assertThat;

class ProviderConfigurationTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(ApplicationConfig.class)
            .withBean(ObjectMapper.class, ObjectMapper::new)
            .withPropertyValues("cafelocate.overpass.url=http://localhost:12345", "cafelocate.overpass.timeout=10s");
    @Test void defaultProviderIsOverpass() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(CafeProvider.class);
            assertThat(context.getBean(CafeProvider.class)).isInstanceOf(OverpassAdapter.class);
        });
    }
    @Test void mockProviderIsSelectedAtStartup() {
        runner.withPropertyValues("cafelocate.provider=mock").run(context -> {
            assertThat(context).hasSingleBean(CafeProvider.class);
            assertThat(context.getBean(CafeProvider.class)).isInstanceOf(MockCafeAdapter.class);
        });
    }
    @Test void geoapifyIsSelectedAtStartup() {
        runner.withPropertyValues("cafelocate.provider=geoapify", "GEOAPIFY_API_KEY=fixture-token-not-a-real-key").run(context -> {
            assertThat(context).hasSingleBean(CafeProvider.class);
            assertThat(context.getBean(CafeProvider.class)).isInstanceOf(GeoapifyAdapter.class);
        });
    }
    @Test void geoapifyWithoutKeyFailsStartup() {
        runner.withPropertyValues("cafelocate.provider=geoapify", "GEOAPIFY_API_KEY=").run(context -> assertThat(context).hasFailed());
    }
    @Test void unknownProviderFailsStartup() {
        runner.withPropertyValues("cafelocate.provider=unknown").run(context -> assertThat(context).hasFailed());
    }
}

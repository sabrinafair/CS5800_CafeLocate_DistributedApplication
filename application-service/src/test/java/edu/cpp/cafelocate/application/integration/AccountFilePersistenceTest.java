package edu.cpp.cafelocate.application.integration;

import edu.cpp.cafelocate.application.domain.account.User;
import edu.cpp.cafelocate.application.infrastructure.persistence.UserRepository;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.autoconfigure.transaction.TransactionAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;

/** A real file-backed H2 database survives closing and reopening the JPA context. */
class AccountFilePersistenceTest {
    @TempDir Path temp;

    @TestConfiguration(proxyBeanMethods = false)
    @ImportAutoConfiguration({DataSourceAutoConfiguration.class, HibernateJpaAutoConfiguration.class, TransactionAutoConfiguration.class})
    @EntityScan(basePackageClasses = User.class)
    @EnableJpaRepositories(basePackageClasses = UserRepository.class)
    static class PersistenceConfig {}

    @Test void accountSurvivesRestart() {
        String url = "jdbc:h2:file:" + temp.resolve("accounts").toAbsolutePath().toString().replace('\\', '/');
        var encoder = new BCryptPasswordEncoder();
        UUID id;
        try (var context = start(url)) {
            var repo = context.getBean(UserRepository.class);
            id = repo.saveAndFlush(new User("Jo", "Lee", "jo@example.test", "jo_user", encoder.encode("Coffee!123"))).getUserId();
        }
        try (var context = start(url)) {
            var repo = context.getBean(UserRepository.class);
            var saved = repo.findByUsername("jo_user").orElseThrow();
            assertEquals(id, saved.getUserId());
            assertTrue(encoder.matches("Coffee!123", saved.getPasswordHash()));
            assertEquals(1, repo.count());
        }
    }
    private ConfigurableApplicationContext start(String url) {
        return new SpringApplicationBuilder(PersistenceConfig.class).web(WebApplicationType.NONE)
                .run("--spring.config.name=account-persistence-test", "--spring.datasource.url=" + url,
                        "--spring.datasource.username=sa", "--spring.datasource.password=",
                        "--spring.jpa.hibernate.ddl-auto=update", "--spring.jpa.open-in-view=false");
    }
}

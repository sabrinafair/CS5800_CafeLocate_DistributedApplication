package edu.cpp.cafelocate.discovery;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Independent Spring Boot entry point. Business features are implemented in later stages. */
@SpringBootApplication
public class CafeDiscoveryApplication {
    public static void main(String[] args) {
        SpringApplication.run(CafeDiscoveryApplication.class, args);
    }
}

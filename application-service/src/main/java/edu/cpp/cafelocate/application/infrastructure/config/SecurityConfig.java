package edu.cpp.cafelocate.application.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.cpp.cafelocate.application.web.dto.ErrorResponse;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.function.Supplier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.*;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.util.StringUtils;

/** Public search, explicit account JSON endpoints, server-side sessions and CSRF for account POSTs. */
@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
    @Bean SecurityContextRepository securityContextRepository() { return new HttpSessionSecurityContextRepository(); }
    @Bean CsrfTokenRepository csrfTokenRepository() {
        var repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repository.setCookieCustomizer(cookie -> cookie.sameSite("Lax").path("/"));
        return repository;
    }

    @Bean SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityContextRepository contexts,
            CsrfTokenRepository csrfTokens, ObjectMapper mapper) throws Exception {
        return http.authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/", "/index.html", "/search.html", "/map.html",
                                "/cafe-details.html", "/register.html", "/login.html", "/css/**", "/js/**", "/favicon.svg", "/api/locations/autocomplete").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/cafes/nearby", "/api/cafes/search", "/api/cafes/map-search",
                                "/api/accounts", "/api/accounts/login", "/api/accounts/logout").permitAll()
                        .anyRequest().denyAll())
                .securityContext(context -> context.securityContextRepository(contexts).requireExplicitSave(true))
                .csrf(csrf -> csrf.csrfTokenRepository(csrfTokens)
                        .csrfTokenRequestHandler(new BrowserCsrfHandler())
                        .ignoringRequestMatchers(
                            new AntPathRequestMatcher("/api/cafes/nearby", "POST"),
                            new AntPathRequestMatcher("/api/cafes/search", "POST"),
                            new AntPathRequestMatcher("/api/cafes/map-search", "POST")))
                .requestCache(cache -> cache.disable())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, ex) -> denied(response, mapper))
                        .accessDeniedHandler((request, response, ex) -> denied(response, mapper)))
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .logout(logout -> logout.disable()) // AccountController owns the approved logout endpoint.
                .build();
    }
    private static void denied(HttpServletResponse response, ObjectMapper mapper) throws java.io.IOException {
        response.setStatus(403);
        response.setContentType("application/json");
        response.setHeader("Cache-Control", "no-store");
        mapper.writeValue(response.getOutputStream(), new ErrorResponse("ACCESS_DENIED", "Request not authorized or CSRF token missing or invalid."));
    }

    /** Spring Security's browser/SPA CSRF approach: masked request attribute, raw cookie/header
     * for JavaScript, and eager token creation even on permitted GETs. No extra REST endpoint. */
    private static final class BrowserCsrfHandler implements CsrfTokenRequestHandler {
        private final CsrfTokenRequestHandler plain = new CsrfTokenRequestAttributeHandler();
        private final CsrfTokenRequestHandler xor = new XorCsrfTokenRequestAttributeHandler();
        @Override public void handle(HttpServletRequest request, HttpServletResponse response, Supplier<CsrfToken> token) {
            xor.handle(request, response, token);
            token.get();
        }
        @Override public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken token) {
            return (StringUtils.hasText(request.getHeader(token.getHeaderName())) ? plain : xor)
                    .resolveCsrfTokenValue(request, token);
        }
    }
}

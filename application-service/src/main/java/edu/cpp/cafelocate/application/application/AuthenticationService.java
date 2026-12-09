package edu.cpp.cafelocate.application.application;

import edu.cpp.cafelocate.application.domain.account.AccountValidation;
import edu.cpp.cafelocate.application.domain.account.User;
import edu.cpp.cafelocate.application.domain.exception.*;
import edu.cpp.cafelocate.application.infrastructure.persistence.UserRepository;
import edu.cpp.cafelocate.application.web.dto.LoginRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Map;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.logout.CookieClearingLogoutHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Service;

/** UC-5/6/7: authenticate against H2 and explicitly save Spring Security's server-side session. */
@Service
public class AuthenticationService {
    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final SecurityContextRepository contexts;
    private final CsrfTokenRepository csrfTokens;
    private final String dummyHash;

    public AuthenticationService(UserRepository repository, PasswordEncoder passwordEncoder,
                                 SecurityContextRepository contexts, CsrfTokenRepository csrfTokens) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.contexts = contexts;
        this.csrfTokens = csrfTokens;
        this.dummyHash = passwordEncoder.encode("not-an-account-password");
    }

    public User login(LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse response) {
        if (request == null) throw new InvalidAccountInputException(Map.of("identifier", "Login information is required."));
        AccountValidation.validateLogin(request.identifier(), request.password());
        String identifier = AccountValidation.canonicalIdentifier(request.identifier());
        if (identifier.length() > 254 || !AccountValidation.usablePassword(request.password()))
            throw new InvalidCredentialsException();
        var user = identifier.contains("@") ? repository.findByEmail(identifier) : repository.findByUsername(identifier);
        // Match a dummy hash even when the identifier is unknown to reduce timing differences.
        boolean matches = passwordEncoder.matches(request.password(), user.map(User::getPasswordHash).orElse(dummyHash));
        if (user.isEmpty() || !matches) throw new InvalidCredentialsException();
        User account = user.get();
        signIn(account, httpRequest, response);
        return account;
    }

    public void signIn(User user, HttpServletRequest request, HttpServletResponse response) {
        // Store only a safe principal, never the entity, raw password or password hash.
        var authentication = UsernamePasswordAuthenticationToken.authenticated(user.getUsername(), null,
                List.of(new SimpleGrantedAuthority("ROLE_USER")));
        new ChangeSessionIdAuthenticationStrategy().onAuthentication(authentication, request, response);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        // Manual authentication does not invoke the filter's CSRF authentication strategy.
        // Rotate the token explicitly and return the new cookie for subsequent account POSTs.
        csrfTokens.saveToken(csrfTokens.generateToken(request), request, response);
    }

    public void logout(HttpServletRequest request, HttpServletResponse response) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        var handler = new SecurityContextLogoutHandler();
        handler.setSecurityContextRepository(contexts);
        handler.logout(request, response, authentication);
        new CookieClearingLogoutHandler("JSESSIONID").logout(request, response, authentication);
        // Issue a fresh anonymous CSRF token. Logout also works after the server session expires.
        csrfTokens.saveToken(csrfTokens.generateToken(request), request, response);
    }
}

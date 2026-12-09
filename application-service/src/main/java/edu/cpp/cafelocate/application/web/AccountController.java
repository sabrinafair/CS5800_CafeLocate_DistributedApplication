package edu.cpp.cafelocate.application.web;

import edu.cpp.cafelocate.application.application.AccountService;
import edu.cpp.cafelocate.application.application.AuthenticationService;
import edu.cpp.cafelocate.application.web.dto.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/** UC-5, UC-6, UC-7. The three existing account endpoints; no preference or profile API. */
@RestController
@RequestMapping("/api/accounts")
public class AccountController {
    private final AccountService accounts;
    private final AuthenticationService authentication;
    public AccountController(AccountService accounts, AuthenticationService authentication) {
        this.accounts = accounts;
        this.authentication = authentication;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AccountResponse> register(@RequestBody RegistrationRequest input,
            HttpServletRequest request, HttpServletResponse response) {
        var user = accounts.createAccount(input);
        authentication.signIn(user, request, response);
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(AccountResponse.from(user));
    }
    @PostMapping(value = "/login", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AccountResponse> login(@RequestBody LoginRequest input,
            HttpServletRequest request, HttpServletResponse response) {
        var user = authentication.login(input, request, response);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(AccountResponse.from(user));
    }
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        authentication.logout(request, response);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}

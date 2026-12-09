package edu.cpp.cafelocate.application.application;

import edu.cpp.cafelocate.application.domain.account.AccountValidation;
import edu.cpp.cafelocate.application.domain.account.User;
import edu.cpp.cafelocate.application.domain.exception.*;
import edu.cpp.cafelocate.application.infrastructure.persistence.UserRepository;
import edu.cpp.cafelocate.application.web.dto.RegistrationRequest;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** UC-5: validate, hash and persist. Never publishes an account event. */
@Service
public class AccountService {
    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;

    public AccountService(UserRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    // Deliberately no outer transaction: saveAndFlush owns its transaction and rolls back
    // before a constraint failure is translated. This handles racing registrations.
    public User createAccount(RegistrationRequest request) {
        if (request == null) throw new InvalidAccountInputException(Map.of("account", "Account information is required."));
        AccountValidation.validateRegistration(request.firstName(), request.lastName(), request.email(),
                request.username(), request.password());
        String email = AccountValidation.canonicalIdentifier(request.email());
        String username = AccountValidation.canonicalIdentifier(request.username());
        checkDuplicates(email, username);
        User user = new User(AccountValidation.cleanedName(request.firstName()),
                AccountValidation.cleanedName(request.lastName()), email, username,
                passwordEncoder.encode(request.password()));
        try {
            return repository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // The unique indexes, not the preliminary checks, are authoritative.
            checkDuplicates(email, username);
            throw ex; // unrelated integrity failure is not mislabeled as a duplicate
        }
    }
    private void checkDuplicates(String email, String username) {
        if (repository.existsByEmail(email)) throw new AccountAlreadyExistsException();
        if (repository.existsByUsername(username)) throw new UsernameAlreadyExistsException();
    }
}

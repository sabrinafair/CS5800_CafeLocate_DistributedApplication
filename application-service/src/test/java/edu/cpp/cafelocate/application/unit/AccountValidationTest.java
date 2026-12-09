package edu.cpp.cafelocate.application.unit;

import edu.cpp.cafelocate.application.domain.account.AccountValidation;
import edu.cpp.cafelocate.application.domain.exception.InvalidAccountInputException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AccountValidationTest {
    @Test void canonicalIdentifiersAndNames() {
        assertEquals("cafe@example.test", AccountValidation.canonicalIdentifier(" Cafe@Example.Test "));
        assertEquals("cafe.user", AccountValidation.canonicalIdentifier(" Cafe.User "));
        assertEquals("Jo Ann", AccountValidation.cleanedName(" Jo Ann "));
        assertDoesNotThrow(() -> AccountValidation.validateRegistration("Jo", "Ann", "Jo@example.test", "Jo_Ann", " space pass "));
    }
    @Test void missingFieldsAreReportedTogether() {
        var ex = assertThrows(InvalidAccountInputException.class,
                () -> AccountValidation.validateRegistration(null, " ", null, null, null));
        assertEquals(java.util.Set.of("firstName", "lastName", "email", "username", "password"), ex.getFieldErrors().keySet());
    }
    @Test void invalidEmailUsernameAndPassword() {
        var ex = assertThrows(InvalidAccountInputException.class,
                () -> AccountValidation.validateRegistration("A", "B", "not-an-email", "a@b", "short"));
        assertEquals(java.util.Set.of("email", "username", "password"), ex.getFieldErrors().keySet());
    }
    @Test void bcryptLimitIsUtf8BytesNotCharacters() {
        assertEquals(72, AccountValidation.passwordBytes("é".repeat(36)));
        assertTrue(AccountValidation.usablePassword("é".repeat(36)));
        assertFalse(AccountValidation.usablePassword("é".repeat(37)));
        assertFalse(AccountValidation.usablePassword("a".repeat(73)));
        assertFalse(AccountValidation.usablePassword("abc\0defgh"));
        assertDoesNotThrow(() -> AccountValidation.validateRegistration("A", "B", "a@b.test", "abc", "a".repeat(72)));
    }
    @Test void loginMissingFieldsAreBadInput() {
        var ex = assertThrows(InvalidAccountInputException.class, () -> AccountValidation.validateLogin(" ", null));
        assertEquals(java.util.Set.of("identifier", "password"), ex.getFieldErrors().keySet());
        assertDoesNotThrow(() -> AccountValidation.validateLogin("user", "short"));
    }
}

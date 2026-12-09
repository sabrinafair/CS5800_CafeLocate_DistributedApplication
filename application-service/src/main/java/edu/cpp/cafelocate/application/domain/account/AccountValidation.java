package edu.cpp.cafelocate.application.domain.account;

import edu.cpp.cafelocate.application.domain.exception.InvalidAccountInputException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Validation rules for account input; passwords are never normalized or trimmed. */
public final class AccountValidation {
    private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@.]+(?:\\.[^\\s@.]+)+");
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,64}");
    private AccountValidation() {}

    public static String canonicalIdentifier(String value) {
        return value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
    }
    public static String cleanedName(String value) { return value == null ? "" : value.strip(); }
    public static int passwordBytes(String value) {
        return value == null ? 0 : value.getBytes(StandardCharsets.UTF_8).length;
    }
    public static boolean usablePassword(String value) {
        return value != null && !value.isBlank() && value.indexOf(0) < 0 && passwordBytes(value) <= 72;
    }
    public static void validateRegistration(String firstName, String lastName, String email,
                                            String username, String password) {
        Map<String, String> errors = new LinkedHashMap<>();
        nameError(errors, "firstName", firstName);
        nameError(errors, "lastName", lastName);
        String e = canonicalIdentifier(email);
        if (e.length() > 254 || !EMAIL.matcher(e).matches() || e.codePoints().anyMatch(Character::isISOControl))
            errors.put("email", "Enter a valid email address (up to 254 characters).");
        if (!USERNAME.matcher(canonicalIdentifier(username)).matches())
            errors.put("username", "Use 3-64 letters, numbers, periods, underscores or hyphens.");
        if (!usablePassword(password) || password.codePointCount(0, password.length()) < 8)
            errors.put("password", "Use at least 8 characters and at most 72 UTF-8 bytes; no NUL characters.");
        if (!errors.isEmpty()) throw new InvalidAccountInputException(errors);
    }
    public static void validateLogin(String identifier, String password) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (identifier == null || identifier.isBlank()) errors.put("identifier", "Enter your email or username.");
        if (password == null || password.isBlank()) errors.put("password", "Enter your password.");
        if (!errors.isEmpty()) throw new InvalidAccountInputException(errors);
    }
    private static void nameError(Map<String, String> errors, String field, String value) {
        String name = cleanedName(value);
        if (name.isEmpty() || name.length() > 100 || name.codePoints().anyMatch(Character::isISOControl))
            errors.put(field, "Enter a name of 1-100 characters without control characters.");
    }
}

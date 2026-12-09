package edu.cpp.cafelocate.application.web.dto;

import edu.cpp.cafelocate.application.domain.account.User;
import java.util.UUID;

/** Explicit response contract; neither password nor hash can enter account JSON. */
public record AccountResponse(UUID userId, String firstName, String lastName, String email, String username) {
    public static AccountResponse from(User user) {
        return new AccountResponse(user.getUserId(), user.getFirstName(), user.getLastName(),
                user.getEmail(), user.getUsername());
    }
}

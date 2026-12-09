package edu.cpp.cafelocate.application.web.dto;

import java.util.Map;

/** Same code/message contract with field-specific messages for the registration/login forms. */
public record AccountValidationError(String code, String message, Map<String, String> fieldErrors) {
    public AccountValidationError { fieldErrors = Map.copyOf(fieldErrors); }
}

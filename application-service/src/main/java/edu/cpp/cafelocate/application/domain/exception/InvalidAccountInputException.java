package edu.cpp.cafelocate.application.domain.exception;

import java.util.Map;

public class InvalidAccountInputException extends RuntimeException {
    private final Map<String, String> fieldErrors;
    public InvalidAccountInputException(Map<String, String> fieldErrors) {
        super("Correct the highlighted account fields.");
        this.fieldErrors = Map.copyOf(fieldErrors);
    }
    public Map<String, String> getFieldErrors() { return fieldErrors; }
}

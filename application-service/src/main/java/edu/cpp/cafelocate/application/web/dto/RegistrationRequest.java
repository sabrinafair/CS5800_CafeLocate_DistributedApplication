package edu.cpp.cafelocate.application.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RegistrationRequest(String firstName, String lastName, String email, String username,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String password) {
    @Override public String toString() { return "RegistrationRequest[redacted]"; }
}

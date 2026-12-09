package edu.cpp.cafelocate.application.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record LoginRequest(String identifier, @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String password) {
    @Override public String toString() { return "LoginRequest[redacted]"; }
}

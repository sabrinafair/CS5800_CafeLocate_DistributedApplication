package edu.cpp.cafelocate.application.web.dto;

/** Stable REST error contract. Never exposes stack traces or credentials. */
public record ErrorResponse(String code, String message) {}

package edu.cpp.cafelocate.discovery.web.dto;

/** Stable REST error contract. Never exposes stack traces or credentials. */
public record ErrorResponse(String code, String message) {}

package edu.cpp.cafelocate.discovery.domain.exception;

/** Mapped to the specified HTTP 404 in the REST stage. */
public class CafeNotFoundException extends RuntimeException {
    public CafeNotFoundException(String identifier) { super("Cafe not found: " + identifier); }
}

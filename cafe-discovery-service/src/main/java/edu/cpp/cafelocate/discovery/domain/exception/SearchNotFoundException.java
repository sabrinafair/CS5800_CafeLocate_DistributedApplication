package edu.cpp.cafelocate.discovery.domain.exception;

/** Mapped to the specified HTTP 404 in the REST stage. */
public class SearchNotFoundException extends RuntimeException {
    public SearchNotFoundException(String identifier) { super("Search results unavailable: " + identifier); }
}

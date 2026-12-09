package edu.cpp.cafelocate.application.web;

/** Invalid HTTP input, distinct from failures inside the retrieval service. */
public class InvalidSearchCriteriaException extends RuntimeException {
    public InvalidSearchCriteriaException(String message) { super(message); }
    public InvalidSearchCriteriaException(String message, Throwable cause) { super(message, cause); }
}

package edu.cpp.cafelocate.application.domain.exception;

/** Upstream failures will be translated to HTTP 502 UPSTREAM_UNAVAILABLE by the web layer. */
public class UpstreamUnavailableException extends RuntimeException {
    public UpstreamUnavailableException(String message) { super(message); }
    public UpstreamUnavailableException(String message, Throwable cause) { super(message, cause); }
}

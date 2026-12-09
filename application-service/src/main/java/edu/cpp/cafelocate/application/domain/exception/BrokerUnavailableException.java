package edu.cpp.cafelocate.application.domain.exception;

/** Publication failures will be mapped to HTTP 503 BROKER_UNAVAILABLE in the web stage. */
public class BrokerUnavailableException extends RuntimeException {
    public BrokerUnavailableException(String message, Throwable cause) { super(message, cause); }
}

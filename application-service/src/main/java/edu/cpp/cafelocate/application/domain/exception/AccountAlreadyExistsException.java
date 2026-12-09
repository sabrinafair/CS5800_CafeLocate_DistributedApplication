package edu.cpp.cafelocate.application.domain.exception;

public class AccountAlreadyExistsException extends RuntimeException {
    public AccountAlreadyExistsException() { super("An account already exists with that email. Please log in."); }
}

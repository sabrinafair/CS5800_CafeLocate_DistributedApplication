package edu.cpp.cafelocate.application.domain.exception;

public class UsernameAlreadyExistsException extends RuntimeException {
    public UsernameAlreadyExistsException() { super("That username is already taken."); }
}

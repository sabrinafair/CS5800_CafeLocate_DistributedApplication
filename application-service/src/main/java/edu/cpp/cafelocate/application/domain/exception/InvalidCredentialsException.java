package edu.cpp.cafelocate.application.domain.exception;

public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException() { super("Incorrect email or username or password."); }
}

package com.haunc0716.fithire.exception;

public class ForbiddenAccountException extends RuntimeException {

    public static final String DEFAULT_MESSAGE = "Your account is not allowed to access the system.";

    public ForbiddenAccountException() {
        super(DEFAULT_MESSAGE);
    }
}

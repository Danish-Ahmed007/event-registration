package com.conference.session;

// Thrown when a participant tries to register for a session they are already in.
public class DuplicateRegistrationException extends Exception {
    private static final long serialVersionUID = 1L;

    public DuplicateRegistrationException(String message) {
        super(message);
    }
}

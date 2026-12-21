package com.conference.session;

// Thrown when a participant tries to register for a session they are already in.
public class DuplicateRegistrationException extends Exception {
    public DuplicateRegistrationException(String message) {
        super(message);
    }
}

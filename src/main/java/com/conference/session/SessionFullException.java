package com.conference.session;

// Thrown when a session has no seats left.
public class SessionFullException extends Exception {
    private static final long serialVersionUID = 1L;

    public SessionFullException(String message) {
        super(message);
    }
}

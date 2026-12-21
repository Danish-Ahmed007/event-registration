package com.conference.session;

// Thrown when a session has no seats left.
public class SessionFullException extends Exception {
    public SessionFullException(String message) {
        super(message);
    }
}

package com.conference.session;

// RED phase stub: compiles so the tests can run, but has no behaviour yet.
public class Session {
    private final String id;
    private final int capacity;

    public Session(String id, int capacity) {
        this.id = id;
        this.capacity = capacity;
    }

    public void register(String participantId) throws DuplicateRegistrationException, SessionFullException {
        // not implemented yet
    }

    public int getRegisteredCount() {
        return 0;
    }

    public String getId() {
        return id;
    }

    public int getCapacity() {
        return capacity;
    }
}

package com.conference.session;

import java.util.ArrayList;
import java.util.List;

// GREEN phase: simplest code that makes the tests pass.
public class Session {
    private final String id;
    private final int capacity;
    private final List<String> participantIds = new ArrayList<>();

    public Session(String id, int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be positive");
        }
        this.id = id;
        this.capacity = capacity;
    }

    public synchronized void register(String participantId)
            throws DuplicateRegistrationException, SessionFullException {
        if (participantIds.contains(participantId)) {
            throw new DuplicateRegistrationException(participantId + " already registered for " + id);
        }
        if (participantIds.size() >= capacity) {
            throw new SessionFullException("Session " + id + " is full");
        }
        participantIds.add(participantId);
    }

    public synchronized int getRegisteredCount() {
        return participantIds.size();
    }

    public String getId() {
        return id;
    }

    public int getCapacity() {
        return capacity;
    }
}

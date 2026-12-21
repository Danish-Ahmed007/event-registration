package com.conference.session;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

// One conference session: holds its registered participants and enforces
// the capacity and no-duplicate rules, safely under concurrent registrations.
public class Session {
    private final String id;
    private final int capacity;
    private final List<String> participantIds = new ArrayList<>();

    // The duplicate check, the capacity check and the add must happen as one step.
    // Without the lock two threads could both see one free seat and both take it.
    private final ReentrantLock lock = new ReentrantLock();

    public Session(String id, int capacity) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Session id is required");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be positive");
        }
        this.id = id;
        this.capacity = capacity;
    }

    public void register(String participantId)
            throws DuplicateRegistrationException, SessionFullException {
        lock.lock();
        try {
            if (isRegistered(participantId)) {
                throw new DuplicateRegistrationException(
                        participantId + " already registered for " + id);
            }
            if (isFull()) {
                throw new SessionFullException("Session " + id + " is full");
            }
            participantIds.add(participantId);
        } finally {
            // finally makes sure the lock is released even when an exception is thrown
            lock.unlock();
        }
    }

    public int getRegisteredCount() {
        lock.lock();
        try {
            return participantIds.size();
        } finally {
            lock.unlock();
        }
    }

    public String getId() {
        return id;
    }

    public int getCapacity() {
        return capacity;
    }

    // Called only while the lock is held.
    private boolean isRegistered(String participantId) {
        return participantIds.contains(participantId);
    }

    // Called only while the lock is held.
    private boolean isFull() {
        return participantIds.size() >= capacity;
    }
}

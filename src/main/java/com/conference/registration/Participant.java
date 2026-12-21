package com.conference.registration;

// A conference participant.
public class Participant {
    private final String id;
    private final String name;

    public Participant(String id, String name) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Participant id is required");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Participant name is required");
        }
        this.id = id;
        this.name = name;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }
}

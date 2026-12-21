package com.conference.records;

// One confirmed registration: which participant got a seat in which session.
public class RegistrationRecord {
    private final String participantId;
    private final String participantName;
    private final String sessionId;

    public RegistrationRecord(String participantId, String participantName, String sessionId) {
        this.participantId = participantId;
        this.participantName = participantName;
        this.sessionId = sessionId;
    }

    public String getParticipantId() {
        return participantId;
    }

    public String getParticipantName() {
        return participantName;
    }

    public String getSessionId() {
        return sessionId;
    }

    @Override
    public String toString() {
        return participantId + " (" + participantName + ") -> " + sessionId;
    }
}

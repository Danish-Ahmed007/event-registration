package com.conference.registration;

import java.util.concurrent.CompletableFuture;

import com.conference.records.RegistrationRecord;

// One item in the producer-consumer queue: a participant asking for a seat in a session.
// The future lets the producer get the result later, once a consumer has processed it.
public class RegistrationRequest {
    private final Participant participant;
    private final String sessionId;
    private final CompletableFuture<RegistrationRecord> result = new CompletableFuture<>();

    public RegistrationRequest(Participant participant, String sessionId) {
        this.participant = participant;
        this.sessionId = sessionId;
    }

    public Participant getParticipant() {
        return participant;
    }

    public String getSessionId() {
        return sessionId;
    }

    public CompletableFuture<RegistrationRecord> getResult() {
        return result;
    }
}

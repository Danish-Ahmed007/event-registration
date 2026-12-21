package com.conference.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

// Tests for the TDD feature: session capacity and duplicate registration rules.
class SessionTest {

    private static final int CAPACITY = 3;

    @Test
    void validRegistrationIncreasesCount() throws Exception {
        Session session = new Session("S1", CAPACITY);
        session.register("P1");
        assertEquals(1, session.getRegisteredCount());
    }

    @Test
    void duplicateRegistrationIsRejected() throws Exception {
        Session session = new Session("S1", CAPACITY);
        session.register("P1");
        assertThrows(DuplicateRegistrationException.class, () -> session.register("P1"));
        assertEquals(1, session.getRegisteredCount());
    }

    @Test
    void registrationUpToCapacityIsAccepted() throws Exception {
        Session session = new Session("S1", CAPACITY);
        session.register("P1");
        session.register("P2");
        session.register("P3");
        assertEquals(CAPACITY, session.getRegisteredCount());
    }

    @Test
    void registrationBeyondCapacityIsRejected() throws Exception {
        Session session = new Session("S1", CAPACITY);
        session.register("P1");
        session.register("P2");
        session.register("P3");
        assertThrows(SessionFullException.class, () -> session.register("P4"));
        assertEquals(CAPACITY, session.getRegisteredCount());
    }

    @Test
    void zeroCapacityIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Session("S1", 0));
    }

    @Test
    void concurrentRegistrationsNeverExceedCapacity() throws Exception {
        Session session = new Session("S1", 10);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        for (int i = 1; i <= 100; i++) {
            String participantId = "P" + i;
            pool.submit(() -> {
                try {
                    session.register(participantId);
                } catch (DuplicateRegistrationException | SessionFullException e) {
                    // expected for the 90 requests that find the session full
                }
            });
        }
        pool.shutdown();
        pool.awaitTermination(10, TimeUnit.SECONDS);
        assertEquals(10, session.getRegisteredCount());
    }
}

package com.conference.registration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.conference.records.RecordStore;
import com.conference.records.RegistrationRecord;
import com.conference.session.DuplicateRegistrationException;
import com.conference.session.Session;
import com.conference.session.SessionFullException;
import com.conference.session.SessionManager;

// End-to-end tests of the producer-consumer registration flow.
class RegistrationServiceTest {

    private static final int CONSUMERS = 4;

    private SessionManager sessionManager;
    private RecordStore recordStore;
    private RegistrationService service;

    @BeforeEach
    void setUp() {
        sessionManager = new SessionManager();
        recordStore = new RecordStore();
        service = new RegistrationService(sessionManager, recordStore, CONSUMERS);
        service.start();
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        service.shutdown();
    }

    @Test
    void validRegistrationCreatesRecord() throws Exception {
        sessionManager.addSession(new Session("S1", 5));

        RegistrationRecord rec = service.submit(new Participant("P1", "Ali"), "S1").join();

        assertEquals("P1", rec.getParticipantId());
        assertEquals("S1", rec.getSessionId());
        assertEquals(1, recordStore.countForSession("S1"));
    }

    @Test
    void duplicateRegistrationIsRejected() throws Exception {
        sessionManager.addSession(new Session("S1", 5));
        Participant ali = new Participant("P1", "Ali");
        service.submit(ali, "S1").join();

        CompletableFuture<RegistrationRecord> second = service.submit(ali, "S1");

        CompletionException ex = assertThrows(CompletionException.class, second::join);
        assertInstanceOf(DuplicateRegistrationException.class, ex.getCause());
        assertEquals(1, recordStore.countForSession("S1"));
    }

    @Test
    void registrationWhenSessionFullIsRejected() throws Exception {
        sessionManager.addSession(new Session("S1", 1));
        service.submit(new Participant("P1", "Ali"), "S1").join();

        CompletableFuture<RegistrationRecord> late = service.submit(new Participant("P2", "Sara"), "S1");

        CompletionException ex = assertThrows(CompletionException.class, late::join);
        assertInstanceOf(SessionFullException.class, ex.getCause());
    }

    @Test
    void concurrentRequestsNeverExceedCapacity() throws Exception {
        int capacity = 10;
        int requests = 50;
        sessionManager.addSession(new Session("S1", capacity));

        List<CompletableFuture<RegistrationRecord>> futures = new ArrayList<>();
        for (int i = 1; i <= requests; i++) {
            futures.add(service.submit(new Participant("P" + i, "Name" + i), "S1"));
        }

        int accepted = 0;
        int rejectedFull = 0;
        for (CompletableFuture<RegistrationRecord> f : futures) {
            try {
                f.join();
                accepted++;
            } catch (CompletionException e) {
                if (e.getCause() instanceof SessionFullException) {
                    rejectedFull++;
                }
            }
        }

        assertEquals(capacity, accepted);
        assertEquals(requests - capacity, rejectedFull);
        assertEquals(capacity, recordStore.countForSession("S1"));
    }
}

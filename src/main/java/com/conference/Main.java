package com.conference;

import com.conference.records.RecordStore;
import com.conference.records.RegistrationRecord;
import com.conference.registration.Participant;
import com.conference.registration.RegistrationService;
import com.conference.session.Session;
import com.conference.session.SessionManager;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

// Demonstrates the Event Registration System: modules, concurrent
// producer-consumer registration, capacity limits, duplicates and records.
public class Main {
    private static final int CONSUMER_THREADS = 3;
    private static final int PARTICIPANTS = 12;
    private static final int AI_CAPACITY = 5;
    private static final int CLOUD_CAPACITY = 3;

    public static void main(String[] args) throws InterruptedException {
        // one-line log format so the demo output is easy to read
        System.setProperty("java.util.logging.SimpleFormatter.format", "  [log] %5$s%n");

        System.out.println("=== 1) Modules: session management, registration, records ===");
        SessionManager sessionManager = new SessionManager();
        sessionManager.addSession(new Session("AI", AI_CAPACITY));
        sessionManager.addSession(new Session("CLOUD", CLOUD_CAPACITY));
        System.out.println("Sessions: AI (capacity " + AI_CAPACITY
                + "), CLOUD (capacity " + CLOUD_CAPACITY + ")");
        System.out.println("Registration service with " + CONSUMER_THREADS + " consumer threads");

        System.out.println();
        System.out.println("=== 2) Concurrent producer-consumer registration ===");
        RecordStore recordStore = new RecordStore();
        RegistrationService service =
                new RegistrationService(sessionManager, recordStore, CONSUMER_THREADS);
        service.start();
        List<CompletableFuture<Void>> outcomes = new ArrayList<>();
        // Producer: main thread queues every participant for both sessions at once.
        for (int i = 1; i <= PARTICIPANTS; i++) {
            Participant p = new Participant("P" + i, "Participant" + i);
            outcomes.add(printOutcome(service.submit(p, "AI")));
            outcomes.add(printOutcome(service.submit(p, "CLOUD")));
        }
        // Duplicate: P1 asks for AI a second time.
        outcomes.add(printOutcome(service.submit(new Participant("P1", "Participant1"), "AI")));

        // wait for every request to finish before reading the records
        CompletableFuture.allOf(outcomes.toArray(new CompletableFuture<?>[0])).join();
        service.shutdown();

        System.out.println();
        System.out.println("=== 3) Session capacity check (lock prevents overbooking) ===");
        System.out.println("AI    : " + recordStore.countForSession("AI") + " / " + AI_CAPACITY);
        System.out.println("CLOUD : " + recordStore.countForSession("CLOUD")
                + " / " + CLOUD_CAPACITY);

        System.out.println();
        System.out.println("=== 4) Registration records ===");
        for (RegistrationRecord rec : recordStore.getAll()) {
            System.out.println(rec);
        }
    }

    // thenAccept runs when a consumer confirms the seat; exceptionally runs when it is rejected.
    private static CompletableFuture<Void> printOutcome(
            CompletableFuture<RegistrationRecord> future) {
        return future
                .thenAccept(rec -> System.out.println("CONFIRMED " + rec))
                .exceptionally(ex -> {
                    System.out.println("REJECTED  " + ex.getCause().getMessage());
                    return null;
                });
    }
}

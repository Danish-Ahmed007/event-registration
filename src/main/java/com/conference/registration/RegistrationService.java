package com.conference.registration;

import com.conference.records.RecordStore;
import com.conference.records.RegistrationRecord;
import com.conference.session.DuplicateRegistrationException;
import com.conference.session.Session;
import com.conference.session.SessionFullException;
import com.conference.session.SessionManager;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

// Participant registration module, built as a producer-consumer:
// submit() is the producer (puts requests on a queue), and a fixed pool of
// consumer threads takes requests off the queue and registers them concurrently.
public class RegistrationService {
    private static final Logger LOGGER = Logger.getLogger(RegistrationService.class.getName());
    private static final int QUEUE_CAPACITY = 100;
    private static final long POLL_TIMEOUT_MS = 100;
    private static final long SHUTDOWN_TIMEOUT_SECONDS = 10;

    // Bounded queue: if consumers fall behind, producers wait instead of using unlimited memory.
    private final BlockingQueue<RegistrationRequest> queue =
            new ArrayBlockingQueue<>(QUEUE_CAPACITY);
    private final ExecutorService consumers;
    private final int consumerCount;
    private final SessionManager sessionManager;
    private final RecordStore recordStore;

    // volatile so consumer threads see the change made by shutdown() straight away
    private volatile boolean running;

    // The service depends only on SessionManager and RecordStore (low coupling):
    // it does not know how sessions or records are stored inside.
    public RegistrationService(SessionManager sessionManager, RecordStore recordStore,
            int consumerCount) {
        if (consumerCount <= 0) {
            throw new IllegalArgumentException("Consumer count must be positive");
        }
        this.sessionManager = sessionManager;
        this.recordStore = recordStore;
        this.consumerCount = consumerCount;
        this.consumers = Executors.newFixedThreadPool(consumerCount);
    }

    public void start() {
        running = true;
        for (int i = 0; i < consumerCount; i++) {
            consumers.submit(this::consume);
        }
    }

    // Producer: queues the request and returns at once. The caller gets the
    // outcome asynchronously through the CompletableFuture.
    public CompletableFuture<RegistrationRecord> submit(Participant participant, String sessionId)
            throws InterruptedException {
        if (!running) {
            throw new IllegalStateException("Service is not running");
        }
        RegistrationRequest request = new RegistrationRequest(participant, sessionId);
        queue.put(request); // blocks if the queue is full
        return request.getResult();
    }

    // Stops accepting work, lets consumers finish what is left in the queue, then stops the pool.
    public void shutdown() throws InterruptedException {
        running = false;
        consumers.shutdown();
        if (!consumers.awaitTermination(SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            consumers.shutdownNow();
        }
    }

    // Consumer loop: keeps going until the service is stopped AND the queue is empty.
    // poll with a timeout (not take) so the loop can notice that running became false.
    private void consume() {
        try {
            while (running || !queue.isEmpty()) {
                RegistrationRequest request = queue.poll(POLL_TIMEOUT_MS, TimeUnit.MILLISECONDS);
                if (request != null) {
                    process(request);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // A failed registration completes the future exceptionally instead of
    // crashing the consumer thread, so one bad request does not stop the others.
    private void process(RegistrationRequest request) {
        Participant participant = request.getParticipant();
        try {
            Session session = sessionManager.getSession(request.getSessionId());
            session.register(participant.getId()); // Session's lock protects capacity
            RegistrationRecord rec = new RegistrationRecord(
                    participant.getId(), participant.getName(), session.getId());
            recordStore.add(rec);
            LOGGER.info(Thread.currentThread().getName() + " registered " + rec);
            request.getResult().complete(rec);
        } catch (DuplicateRegistrationException | SessionFullException
                | IllegalArgumentException e) {
            LOGGER.info(Thread.currentThread().getName() + " rejected " + participant.getId() + ": "
                    + e.getMessage());
            request.getResult().completeExceptionally(e);
        }
    }
}

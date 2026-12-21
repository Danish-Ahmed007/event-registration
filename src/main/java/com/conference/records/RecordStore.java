package com.conference.records;

import java.util.ArrayList;
import java.util.List;

// Registration records module: keeps every confirmed registration.
// Methods are synchronized because several consumer threads add records at once.
public class RecordStore {
    private final List<RegistrationRecord> records = new ArrayList<>();

    public synchronized void add(RegistrationRecord rec) {
        records.add(rec);
    }

    // Returns a copy so callers cannot change the list while other threads add records.
    public synchronized List<RegistrationRecord> getAll() {
        return new ArrayList<>(records);
    }

    public synchronized int countForSession(String sessionId) {
        int count = 0;
        for (RegistrationRecord rec : records) {
            if (rec.getSessionId().equals(sessionId)) {
                count++;
            }
        }
        return count;
    }
}

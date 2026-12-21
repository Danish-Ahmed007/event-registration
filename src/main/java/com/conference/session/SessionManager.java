package com.conference.session;

import java.util.HashMap;
import java.util.Map;

// Session management module: stores the conference sessions and looks them up by id.
public class SessionManager {
    private final Map<String, Session> sessions = new HashMap<>();

    // synchronized because consumer threads look sessions up while others may add them
    public synchronized void addSession(Session session) {
        if (sessions.containsKey(session.getId())) {
            throw new IllegalArgumentException("Session already exists: " + session.getId());
        }
        sessions.put(session.getId(), session);
    }

    public synchronized Session getSession(String sessionId) {
        Session session = sessions.get(sessionId);
        if (session == null) {
            throw new IllegalArgumentException("Unknown session: " + sessionId);
        }
        return session;
    }
}

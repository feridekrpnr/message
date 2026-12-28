package dev.message.presence;

import java.security.Principal;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

@Service
public class PresenceService {

    private final SimpMessagingTemplate messaging;
    private final ConcurrentHashMap<String, Set<String>> sessionsByUser = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> userBySession = new ConcurrentHashMap<>();

    public PresenceService(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    @EventListener
    public synchronized void onConnected(SessionConnectedEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        Principal principal = accessor.getUser();
        String sessionId = accessor.getSessionId();
        if (principal == null || sessionId == null) {
            return;
        }

        String username = principal.getName();
        userBySession.put(sessionId, username);
        Set<String> sessions = sessionsByUser.computeIfAbsent(
                username, ignored -> ConcurrentHashMap.newKeySet());
        boolean cameOnline = sessions.isEmpty();
        sessions.add(sessionId);
        if (cameOnline) {
            publish(username, true);
        }
    }

    @EventListener
    public synchronized void onDisconnected(SessionDisconnectEvent event) {
        String sessionId = event.getSessionId();
        String username = userBySession.remove(sessionId);
        if (username == null) {
            return;
        }

        Set<String> sessions = sessionsByUser.get(username);
        if (sessions != null) {
            sessions.remove(sessionId);
            if (sessions.isEmpty() && sessionsByUser.remove(username, sessions)) {
                publish(username, false);
            }
        }
    }

    public boolean isOnline(String username) {
        return sessionsByUser.containsKey(username);
    }

    private void publish(String username, boolean online) {
        messaging.convertAndSend("/topic/presence", new PresenceUpdate(username, online));
    }

    public record PresenceUpdate(String username, boolean online) {
    }
}

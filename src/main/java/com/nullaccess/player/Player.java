package com.nullaccess.player;

import java.time.Instant;
import java.util.Objects;

/**
 * Authoritative player state. A player never controls any field in this class
 * directly; every mutation goes through the room engine while holding the room
 * monitor.
 */
public final class Player {
    private final String id;
    private final String token;
    private final String name;
    private final boolean host;
    private final Instant joinedAt;

    private boolean connected = true;
    private boolean ready;
    private int hearts;
    private int maxHearts;
    private int score;
    private int correctAnswers;
    private int wrongAnswers;
    private int streak;
    private int powerUps;
    private boolean eliminated;
    private int placement;
    private Instant reconnectDeadline;
    private Instant lastSeen;
    private String activeSessionId;

    public Player(String id, String token, String name, boolean host, int startingHearts) {
        this.id = Objects.requireNonNull(id);
        this.token = Objects.requireNonNull(token);
        this.name = Objects.requireNonNull(name);
        this.host = host;
        this.joinedAt = Instant.now();
        this.lastSeen = this.joinedAt;
        this.maxHearts = startingHearts;
        this.hearts = startingHearts;
    }

    public String id() { return id; }
    public String token() { return token; }
    public String name() { return name; }
    public boolean isHost() { return host; }
    public Instant joinedAt() { return joinedAt; }
    public boolean isConnected() { return connected; }
    public void setConnected(boolean connected) { this.connected = connected; this.lastSeen = Instant.now(); }
    public boolean isReady() { return ready; }
    public void setReady(boolean ready) { this.ready = ready; }
    public int hearts() { return hearts; }
    public void setHearts(int hearts) { this.hearts = Math.max(0, hearts); }
    public int maxHearts() { return maxHearts; }
    public void setMaxHearts(int maxHearts) { this.maxHearts = maxHearts; }
    public int score() { return score; }
    public void addScore(int delta) { this.score = Math.max(0, this.score + delta); }
    public void setScore(int score) { this.score = Math.max(0, score); }
    public int correctAnswers() { return correctAnswers; }
    public void incrementCorrect() { this.correctAnswers++; }
    public int wrongAnswers() { return wrongAnswers; }
    public void incrementWrong() { this.wrongAnswers++; }
    public int streak() { return streak; }
    public void setStreak(int streak) { this.streak = Math.max(0, streak); }
    public int powerUps() { return powerUps; }
    public void setPowerUps(int powerUps) { this.powerUps = Math.max(0, Math.min(3, powerUps)); }
    public boolean isEliminated() { return eliminated; }
    public void setEliminated(boolean eliminated) { this.eliminated = eliminated; }
    public int placement() { return placement; }
    public void setPlacement(int placement) { this.placement = placement; }
    public Instant reconnectDeadline() { return reconnectDeadline; }
    public void setReconnectDeadline(Instant reconnectDeadline) { this.reconnectDeadline = reconnectDeadline; }
    public Instant lastSeen() { return lastSeen; }
    public void touch() { this.lastSeen = Instant.now(); }
    public String activeSessionId() { return activeSessionId; }
    public void setActiveSessionId(String activeSessionId) { this.activeSessionId = activeSessionId; }

    public void resetForMatch(int hearts) {
        this.maxHearts = hearts;
        this.hearts = hearts;
        this.score = 0;
        this.correctAnswers = 0;
        this.wrongAnswers = 0;
        this.streak = 0;
        this.powerUps = 1;
        this.eliminated = false;
        this.placement = 0;
        this.ready = false;
    }
}

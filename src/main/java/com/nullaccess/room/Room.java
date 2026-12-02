package com.nullaccess.room;

import com.nullaccess.game.GameConfig;
import com.nullaccess.game.GamePhase;
import com.nullaccess.game.Resolution;
import com.nullaccess.game.Turn;
import com.nullaccess.player.Player;
import com.nullaccess.transport.SnapshotFactory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Mutable room state. Every mutation is guarded by the room monitor in the
 * service/engine; the class deliberately exposes no concurrent collections so
 * a state transition cannot be observed half-applied.
 */
public final class Room {

    private final String code;
    private final Instant createdAt;
    private final String hostId;
    private final LinkedHashMap<String, Player> players = new LinkedHashMap<>();
    private final Set<String> usedQuestionIds = new HashSet<>();

    private GameConfig config;
    private GamePhase phase = GamePhase.LOBBY;
    private Turn turn;
    private Resolution resolution;
    private int round = 1;
    private int turnNumber;
    private Instant startedAt;
    private Instant finishedAt;
    private String winnerId;
    private boolean closed;
    private int questionPoolSize;
    private Instant lastActivity = Instant.now();

    public Room(String code, Player host, GameConfig config) {
        this.code = code;
        this.createdAt = Instant.now();
        this.hostId = host.id();
        this.config = config;
        this.players.put(host.id(), host);
    }

    public String code() { return code; }
    public Instant createdAt() { return createdAt; }
    public String hostId() { return hostId; }
    public GameConfig config() { return config; }
    public void setConfig(GameConfig config) { this.config = config; touch(); }
    public GamePhase phase() { return phase; }
    public void setPhase(GamePhase phase) { this.phase = phase; touch(); }
    public Turn turn() { return turn; }
    public void setTurn(Turn turn) { this.turn = turn; touch(); }
    public Resolution resolution() { return resolution; }
    public void setResolution(Resolution resolution) { this.resolution = resolution; touch(); }
    public int round() { return round; }
    public void setRound(int round) { this.round = round; }
    public int turnNumber() { return turnNumber; }
    public void incrementTurnNumber() { this.turnNumber++; }
    public Instant startedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
    public Instant finishedAt() { return finishedAt; }
    public void setFinishedAt(Instant finishedAt) { this.finishedAt = finishedAt; }
    public String winnerId() { return winnerId; }
    public void setWinnerId(String winnerId) { this.winnerId = winnerId; }
    public boolean isClosed() { return closed; }
    public void close() { this.closed = true; this.phase = GamePhase.CLOSED; touch(); }
    public int questionPoolSize() { return questionPoolSize; }
    public void setQuestionPoolSize(int questionPoolSize) { this.questionPoolSize = questionPoolSize; }
    public Instant lastActivity() { return lastActivity; }
    public void touch() { this.lastActivity = Instant.now(); }
    public Set<String> usedQuestionIds() { return usedQuestionIds; }

    public List<Player> players() {
        return List.copyOf(players.values());
    }

    public List<Player> alivePlayers() {
        return players.values().stream().filter(p -> !p.isEliminated()).toList();
    }

    public int aliveCount() {
        return (int) players.values().stream().filter(p -> !p.isEliminated()).count();
    }

    public Optional<Player> player(String id) {
        return Optional.ofNullable(players.get(id));
    }

    public Optional<Player> playerByToken(String token) {
        return players.values().stream().filter(p -> p.token().equals(token)).findFirst();
    }

    public Player host() {
        return players.get(hostId);
    }

    public boolean isHost(String playerId) {
        return hostId.equals(playerId);
    }

    public boolean nameTaken(String name) {
        return players.values().stream().anyMatch(p -> p.name().equalsIgnoreCase(name));
    }

    public void addPlayer(Player player) {
        players.put(player.id(), player);
        touch();
    }

    public void removePlayer(String playerId) {
        players.remove(playerId);
        touch();
    }

    public int size() {
        return players.size();
    }

    public int connectedCount() {
        return (int) players.values().stream().filter(Player::isConnected).count();
    }

    /**
     * Returns the next living player after the current turn holder, in join
     * order. Eliminated players are skipped naturally.
     */
    public String nextTurnPlayerId() {
        List<Player> ordered = new ArrayList<>(players.values());
        if (ordered.isEmpty()) return null;
        int start = 0;
        if (turn != null) {
            for (int i = 0; i < ordered.size(); i++) {
                if (ordered.get(i).id().equals(turn.playerId())) {
                    start = i + 1;
                    break;
                }
            }
        }
        for (int offset = 0; offset < ordered.size(); offset++) {
            Player candidate = ordered.get((start + offset) % ordered.size());
            if (!candidate.isEliminated()) return candidate.id();
        }
        return null;
    }

    /**
     * Records that {@code nextPlayerId} is about to take a turn. A round is one
     * full pass through the join order; the counter advances whenever the turn
     * pointer wraps back to an earlier seat (or the same seat when everyone
     * else is eliminated).
     */
    public void noteTurnStarted(String nextPlayerId) {
        if (turn == null || nextPlayerId == null) return;
        List<Player> ordered = new ArrayList<>(players.values());
        int previous = indexOf(ordered, turn.playerId());
        int next = indexOf(ordered, nextPlayerId);
        if (previous >= 0 && next >= 0 && next <= previous) round += 1;
    }

    private static int indexOf(List<Player> ordered, String playerId) {
        for (int i = 0; i < ordered.size(); i++) {
            if (ordered.get(i).id().equals(playerId)) return i;
        }
        return -1;
    }

    public void resetForMatch(int hearts) {
        players.values().forEach(p -> p.resetForMatch(hearts));
        usedQuestionIds.clear();
        turn = null;
        resolution = null;
        round = 1;
        turnNumber = 0;
        winnerId = null;
        startedAt = Instant.now();
        finishedAt = null;
        touch();
    }

    public void resetForLobby() {
        players.values().forEach(p -> {
            p.setReady(p.isHost());
            p.setHearts(config.startingHearts());
            p.setMaxHearts(config.startingHearts());
            p.setEliminated(false);
            p.setPlacement(0);
            p.setScore(0);
            p.setPowerUps(1);
            p.setStreak(0);
        });
        usedQuestionIds.clear();
        turn = null;
        resolution = null;
        round = 1;
        turnNumber = 0;
        winnerId = null;
        startedAt = null;
        finishedAt = null;
        phase = GamePhase.LOBBY;
        touch();
    }

    public synchronized SnapshotFactory.RoomSnapshot snapshot(int protocolVersion) {
        return SnapshotFactory.snapshot(code, phase, hostId, config, players(),
                turn, resolution, round, turnNumber, startedAt, winnerId,
                questionPoolSize, protocolVersion, Instant.now());
    }
}

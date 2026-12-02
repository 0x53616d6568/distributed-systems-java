package com.nullaccess.room;

import com.nullaccess.config.ServerProperties;
import com.nullaccess.game.GameConfig;
import com.nullaccess.game.GameConfigValidator;
import com.nullaccess.game.GameEventPublisher;
import com.nullaccess.game.GamePhase;
import com.nullaccess.game.MatchEngine;
import com.nullaccess.game.TurnScheduler;
import com.nullaccess.player.Player;
import com.nullaccess.question.CurriculumModule;
import com.nullaccess.question.Question;
import com.nullaccess.question.QuestionRepository;
import com.nullaccess.security.PlayerNames;
import com.nullaccess.security.RateLimiter;
import com.nullaccess.security.SessionTokenService;
import com.nullaccess.transport.SnapshotFactory;
import com.nullaccess.web.GameException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RoomService {

    private static final Logger log = LoggerFactory.getLogger(RoomService.class);

    private final ServerProperties props;
    private final QuestionRepository repository;
    private final MatchEngine engine;
    private final GameEventPublisher publisher;
    private final RoomCodeGenerator codeGenerator;
    private final SessionTokenService tokenService;
    private final RateLimiter rateLimiter;
    private final TurnScheduler scheduler;
    private final Clock clock;

    private final Map<String, Room> rooms = new ConcurrentHashMap<>();
    private final Map<String, TokenRef> tokens = new ConcurrentHashMap<>();

    public RoomService(ServerProperties props, QuestionRepository repository, MatchEngine engine,
                       GameEventPublisher publisher, RoomCodeGenerator codeGenerator,
                       SessionTokenService tokenService, RateLimiter rateLimiter,
                       TurnScheduler scheduler, Clock clock) {
        this.props = props;
        this.repository = repository;
        this.engine = engine;
        this.publisher = publisher;
        this.codeGenerator = codeGenerator;
        this.tokenService = tokenService;
        this.rateLimiter = rateLimiter;
        this.scheduler = scheduler;
        this.clock = clock;
    }

    public PlayerContext createRoom(String hostName, GameConfig requested, String clientKey) {
        if (!rateLimiter.allow("create:" + clientKey, 12, Duration.ofMinutes(1))) {
            throw GameException.tooMany("Too many room creation attempts. Wait a moment.");
        }
        String name = requireName(hostName);
        GameConfig config = requested == null ? GameConfig.defaults() : requested;
        GameConfigValidator.validate(config, repository);
        if (rooms.size() >= props.maxRooms()) {
            throw GameException.conflict("SERVER_FULL", "This server is hosting too many rooms right now.");
        }
        String code = uniqueCode();
        String token = tokenService.newToken();
        Player host = new Player(tokenService.newPlayerId(), token, name, true, config.startingHearts());
        host.setReady(true);
        Room room = new Room(code, host, config);
        room.setQuestionPoolSize(engine.poolSize(room));
        rooms.put(code, room);
        tokens.put(token, new TokenRef(code, host.id()));
        log.info("Room {} created by {} from {}", code, name, clientKey);
        return new PlayerContext(room, host, token);
    }

    public PlayerContext join(String roomCode, String rawName, String clientKey) {
        if (!rateLimiter.allow("join:" + clientKey, 24, Duration.ofMinutes(1))) {
            throw GameException.tooMany("Too many join attempts. Wait a moment.");
        }
        Room room = requireRoom(roomCode);
        String name = requireName(rawName);
        Player player;
        synchronized (room) {
            if (room.phase() != GamePhase.LOBBY) {
                throw GameException.conflict("MATCH_RUNNING", "This room has already started.");
            }
            if (room.size() >= props.maxPlayers()) {
                throw GameException.conflict("ROOM_FULL", "This room already has " + props.maxPlayers() + " players.");
            }
            if (room.nameTaken(name)) {
                throw GameException.conflict("NAME_TAKEN", "That display name is already in use in this room.");
            }
            String token = tokenService.newToken();
            player = new Player(tokenService.newPlayerId(), token, name, false, room.config().startingHearts());
            room.addPlayer(player);
            tokens.put(token, new TokenRef(room.code(), player.id()));
        }
        publisher.broadcast(room);
        log.info("Player {} joined room {} ({}/{})", name, room.code(), room.size(), props.maxPlayers());
        return new PlayerContext(room, player, player.token());
    }

    public PlayerContext reconnect(String token, String sessionId) {
        TokenRef ref = tokens.get(token);
        if (ref == null) {
            throw GameException.forbidden("INVALID_SESSION", "This session is not valid. Rejoin the room.");
        }
        Room room = rooms.get(ref.roomCode());
        if (room == null || room.isClosed()) {
            tokens.remove(token);
            throw GameException.forbidden("INVALID_SESSION", "This room is no longer available.");
        }
        Player player = room.player(ref.playerId)
                .orElseThrow(() -> GameException.forbidden("INVALID_SESSION", "This player is no longer in the room."));
        synchronized (room) {
            Instant now = clock.instant();
            if (!player.isConnected() && player.reconnectDeadline() != null
                    && now.isAfter(player.reconnectDeadline())) {
                tokens.remove(token);
                throw GameException.forbidden("SESSION_EXPIRED", "The reconnect grace period has expired.");
            }
            if (player.isConnected() && player.activeSessionId() != null
                    && !player.activeSessionId().equals(sessionId)) {
                throw GameException.conflict("SESSION_IN_USE",
                        "This player is already connected from another window.");
            }
            player.setConnected(true);
            player.setReconnectDeadline(null);
            player.setActiveSessionId(sessionId);
            room.touch();
        }
        publisher.broadcast(room);
        return new PlayerContext(room, player, token);
    }

    public void disconnect(String roomCode, String playerId, String sessionId) {
        Room room = rooms.get(roomCode);
        if (room == null) return;
        Player player = room.player(playerId).orElse(null);
        if (player == null) return;
        synchronized (room) {
            if (player.activeSessionId() != null && !player.activeSessionId().equals(sessionId)) return;
            player.setConnected(false);
            player.setActiveSessionId(null);
            player.setReconnectDeadline(clock.instant().plusSeconds(props.reconnectGraceSeconds()));
            room.touch();
        }
        publisher.broadcast(room);
        scheduler.schedule(() -> expireDisconnected(room.code(), playerId), props.reconnectGraceSeconds() * 1000L);
        log.info("Player {} disconnected from room {} (grace {}s)", player.name(), room.code(),
                props.reconnectGraceSeconds());
    }

    private void expireDisconnected(String roomCode, String playerId) {
        Room room = rooms.get(roomCode);
        if (room == null) return;
        Player player = room.player(playerId).orElse(null);
        if (player == null) return;
        boolean changed = false;
        synchronized (room) {
            Instant now = clock.instant();
            if (player.isConnected() || player.reconnectDeadline() == null
                    || now.isBefore(player.reconnectDeadline())) {
                return;
            }
            tokens.entrySet().removeIf(e -> e.getValue().roomCode().equals(roomCode)
                    && e.getValue().playerId().equals(playerId));
            if (room.phase() == GamePhase.LOBBY && !player.isHost()) {
                room.removePlayer(playerId);
                changed = true;
                log.info("Removed expired lobby player {} from room {}", player.name(), room.code());
            } else {
                player.setReconnectDeadline(now);
                changed = true;
            }
        }
        if (changed) publisher.broadcast(room);
    }

    public void setReady(String token, boolean ready) {
        PlayerContext ctx = requireContext(token);
        synchronized (ctx.room()) {
            if (ctx.room().phase() != GamePhase.LOBBY) {
                throw GameException.conflict("NOT_IN_LOBBY", "Ready state can only change in the lobby.");
            }
            if (ctx.player().isHost() && !ready) {
                throw GameException.badRequest("HOST_ALWAYS_READY", "The host is always ready.");
            }
            ctx.player().setReady(ready);
            ctx.room().touch();
        }
        publisher.broadcast(ctx.room());
    }

    public void updateConfig(String token, GameConfig config) {
        PlayerContext ctx = requireContext(token);
        synchronized (ctx.room()) {
            if (!ctx.player().isHost()) {
                throw GameException.forbidden("HOST_ONLY", "Only the host can change match rules.");
            }
            if (ctx.room().phase() != GamePhase.LOBBY) {
                throw GameException.conflict("NOT_IN_LOBBY", "Match rules are locked after start.");
            }
            GameConfigValidator.validate(config, repository);
            ctx.room().setConfig(config);
            for (Player p : ctx.room().players()) {
                p.setMaxHearts(config.startingHearts());
                p.setHearts(config.startingHearts());
            }
            engine.refreshPoolSize(ctx.room());
        }
        publisher.broadcast(ctx.room());
    }

    public void start(String token) {
        PlayerContext ctx = requireContext(token);
        engine.start(ctx.room(), ctx.player().id());
    }

    public void submitAnswer(String token, String questionId, com.fasterxml.jackson.databind.JsonNode answer,
                             String clientRequestId) {
        PlayerContext ctx = requireContext(token);
        engine.submitAnswer(ctx.room(), ctx.player().id(), questionId, answer, clientRequestId);
    }

    public void usePowerUp(String token) {
        PlayerContext ctx = requireContext(token);
        engine.usePowerUp(ctx.room(), ctx.player().id());
    }

    public void skipTurn(String token) {
        PlayerContext ctx = requireContext(token);
        engine.skipTurn(ctx.room(), ctx.player().id());
    }

    public void rematch(String token) {
        PlayerContext ctx = requireContext(token);
        engine.rematch(ctx.room(), ctx.player().id());
    }

    public void closeRoom(String token) {
        PlayerContext ctx = requireContext(token);
        engine.close(ctx.room(), ctx.player().id());
        rooms.remove(ctx.room().code());
        tokens.entrySet().removeIf(e -> e.getValue().roomCode().equals(ctx.room().code()));
        log.info("Room {} closed by host", ctx.room().code());
    }

    public void leave(String token) {
        PlayerContext ctx = requireContext(token);
        Room room = ctx.room();
        Player player = ctx.player();
        if (player.isHost()) {
            closeRoom(token);
            return;
        }
        synchronized (room) {
            if (room.phase() != GamePhase.LOBBY) {
                throw GameException.conflict("MATCH_RUNNING", "You cannot leave during a match. Disconnect instead.");
            }
            room.removePlayer(player.id());
            tokens.remove(token);
        }
        publisher.broadcast(room);
        log.info("Player {} left room {}", player.name(), room.code());
    }

    public SnapshotFactory.RoomSnapshot snapshot(String roomCode) {
        return requireRoom(roomCode).snapshot(props.protocolVersion());
    }

    public Room requireRoom(String roomCode) {
        if (roomCode == null) throw GameException.notFound("Room not found.");
        Room room = rooms.get(roomCode.trim().toUpperCase());
        if (room == null || room.isClosed()) throw GameException.notFound("Room not found.");
        return room;
    }

    public PlayerContext requireContext(String token) {
        if (token == null || token.isBlank()) {
            throw GameException.forbidden("MISSING_SESSION", "A session token is required.");
        }
        TokenRef ref = tokens.get(token);
        if (ref == null) throw GameException.forbidden("INVALID_SESSION", "Session token is not valid.");
        Room room = rooms.get(ref.roomCode());
        if (room == null || room.isClosed()) {
            tokens.remove(token);
            throw GameException.forbidden("INVALID_SESSION", "Room is no longer available.");
        }
        Player player = room.player(ref.playerId)
                .orElseThrow(() -> GameException.forbidden("INVALID_SESSION", "Player is no longer in the room."));
        if (!player.isConnected() && player.reconnectDeadline() != null
                && clock.instant().isAfter(player.reconnectDeadline())) {
            throw GameException.forbidden("SESSION_EXPIRED", "The reconnect grace period has expired.");
        }
        return new PlayerContext(room, player, token);
    }

    public Optional<Room> findRoom(String roomCode) {
        return Optional.ofNullable(rooms.get(roomCode == null ? null : roomCode.trim().toUpperCase()));
    }

    public Map<String, Object> curriculumStats() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Question q : repository.all()) {
            counts.merge(q.moduleId(), 1, Integer::sum);
        }
        List<Map<String, Object>> modules = new ArrayList<>();
        for (CurriculumModule module : repository.curriculum().modules()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", module.id());
            row.put("name", module.name());
            row.put("year", module.year());
            row.put("semester", module.semester());
            row.put("family", module.family());
            row.put("description", module.description());
            row.put("questionCount", counts.getOrDefault(module.id(), 0));
            modules.add(row);
        }
        return Map.of(
                "institution", repository.curriculum().institution(),
                "note", repository.curriculum().note(),
                "totalQuestions", repository.size(),
                "modules", modules
        );
    }

    @Scheduled(fixedDelay = 60_000)
    public void cleanupIdleRooms() {
        Instant cutoff = clock.instant().minus(Duration.ofMinutes(props.roomIdleMinutes()));
        for (Map.Entry<String, Room> entry : rooms.entrySet()) {
            Room room = entry.getValue();
            if (room.connectedCount() == 0 && room.lastActivity().isBefore(cutoff)) {
                room.close();
                rooms.remove(entry.getKey());
                tokens.entrySet().removeIf(e -> e.getValue().roomCode().equals(entry.getKey()));
                log.info("Closed idle room {}", entry.getKey());
            }
        }
    }

    public int roomCount() {
        return rooms.size();
    }

    private String uniqueCode() {
        for (int i = 0; i < 100; i++) {
            String code = codeGenerator.next();
            if (!rooms.containsKey(code)) return code;
        }
        throw GameException.conflict("CODE_EXHAUSTED", "Could not allocate a room code.");
    }

    private String requireName(String raw) {
        String error = PlayerNames.validate(raw);
        if (error != null) throw GameException.badRequest("INVALID_NAME", error);
        return PlayerNames.normalize(raw);
    }

    public record PlayerContext(Room room, Player player, String token) {
    }

    private record TokenRef(String roomCode, String playerId) {
    }
}

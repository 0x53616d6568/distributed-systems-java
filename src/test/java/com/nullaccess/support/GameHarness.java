package com.nullaccess.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nullaccess.config.ServerProperties;
import com.nullaccess.game.GameConfig;
import com.nullaccess.game.GameEventPublisher;
import com.nullaccess.game.GamePhase;
import com.nullaccess.game.MatchEngine;
import com.nullaccess.game.Turn;
import com.nullaccess.question.Question;
import com.nullaccess.question.QuestionType;
import com.nullaccess.room.Room;
import com.nullaccess.room.RoomCodeGenerator;
import com.nullaccess.room.RoomService;
import com.nullaccess.security.RateLimiter;
import com.nullaccess.security.SessionTokenService;

import java.time.Instant;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Wires the real match engine and room service to deterministic test doubles.
 * No Spring context, no sockets, no sleeping.
 */
public final class GameHarness {

    public final MutableClock clock = new MutableClock(Instant.parse("2026-01-01T10:00:00Z"));
    public final ManualTurnScheduler scheduler = new ManualTurnScheduler(clock);
    public final ServerProperties props = new ServerProperties(
            1, 60, 3200, 2200, 1100, 45, 200, 6, 2);
    public final FakeQuestionRepository repository = FakeQuestionRepository.standard();
    public final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    public final GameEventPublisher publisher = new GameEventPublisher(mapper, props);
    public final MatchEngine engine;
    public final RoomService service;

    public GameHarness() {
        this.engine = new MatchEngine(repository, scheduler, props, publisher, clock, new Random(7));
        this.service = new RoomService(props, repository, engine, publisher, new RoomCodeGenerator(),
                new SessionTokenService(), new RateLimiter(), scheduler, clock);
    }

    public RoomService.PlayerContext createRoom(String hostName, GameConfig config) {
        return service.createRoom(hostName, config, "test-client");
    }

    public RoomService.PlayerContext createRoom(String hostName) {
        return createRoom(hostName, GameConfig.defaults());
    }

    public RoomService.PlayerContext join(RoomService.PlayerContext host, String name) {
        return service.join(host.room().code(), name, "test-client");
    }

    public Room room(RoomService.PlayerContext ctx) {
        return service.requireRoom(ctx.room().code());
    }

    public Turn turn(RoomService.PlayerContext ctx) {
        return room(ctx).turn();
    }

    public void ready(RoomService.PlayerContext ctx, boolean ready) {
        service.setReady(ctx.token(), ready);
    }

    public void start(RoomService.PlayerContext host) {
        service.start(host.token());
    }

    /** Runs scheduled transitions until a question is active or the match ends. */
    public boolean runUntilQuestion(Room room) {
        for (int i = 0; i < 12; i++) {
            if (room.phase() == GamePhase.QUESTION_ACTIVE) return true;
            if (room.phase() == GamePhase.MATCH_FINISHED) return false;
            if (scheduler.pending() == 0) return false;
            scheduler.runNext();
        }
        return room.phase() == GamePhase.QUESTION_ACTIVE;
    }

    /** Runs scheduled transitions until the match finishes (or the queue empties). */
    public boolean runUntilFinished(Room room) {
        for (int i = 0; i < 40; i++) {
            if (room.phase() == GamePhase.MATCH_FINISHED) return true;
            if (scheduler.pending() == 0) return false;
            scheduler.runNext();
        }
        return room.phase() == GamePhase.MATCH_FINISHED;
    }

    public void answerOption(RoomService.PlayerContext ctx, int option) {
        Turn turn = turn(ctx);
        service.submitAnswer(ctx.token(), turn.question().id(),
                mapper.valueToTree(Map.of("option", option)), UUID.randomUUID().toString());
    }

    public void answerValue(RoomService.PlayerContext ctx, double value) {
        Turn turn = turn(ctx);
        service.submitAnswer(ctx.token(), turn.question().id(),
                mapper.valueToTree(Map.of("value", value)), UUID.randomUUID().toString());
    }

    public void answerCorrect(RoomService.PlayerContext ctx) {
        Turn turn = turn(ctx);
        if (turn.type() == QuestionType.NUMERIC) {
            answerValue(ctx, turn.question().correctValue());
        } else {
            answerOption(ctx, turn.correctOption());
        }
    }

    public void answerWrong(RoomService.PlayerContext ctx) {
        Turn turn = turn(ctx);
        if (turn.type() == QuestionType.NUMERIC) {
            answerValue(ctx, turn.question().correctValue() + 1_000_000);
            return;
        }
        int wrong = 0;
        for (int i = 0; i < turn.options().size(); i++) {
            if (i != turn.correctOption() && !turn.disabledOptions().contains(i)) {
                wrong = i;
                break;
            }
        }
        answerOption(ctx, wrong);
    }

    public void usePowerUp(RoomService.PlayerContext ctx) {
        service.usePowerUp(ctx.token());
    }

    public void skip(RoomService.PlayerContext host) {
        service.skipTurn(host.token());
    }

    public void rematch(RoomService.PlayerContext host) {
        service.rematch(host.token());
    }

    public void close(RoomService.PlayerContext host) {
        service.closeRoom(host.token());
    }

    public void disconnect(RoomService.PlayerContext ctx) {
        service.disconnect(ctx.room().code(), ctx.player().id(), "session-" + ctx.player().id());
    }

    public Question questionById(String id) {
        return repository.byId(id).orElseThrow();
    }
}

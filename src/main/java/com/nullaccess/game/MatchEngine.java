package com.nullaccess.game;

import com.fasterxml.jackson.databind.JsonNode;
import com.nullaccess.config.ServerProperties;
import com.nullaccess.player.Player;
import com.nullaccess.question.Question;
import com.nullaccess.question.QuestionFilter;
import com.nullaccess.question.QuestionRepository;
import com.nullaccess.question.QuestionType;
import com.nullaccess.room.Room;
import com.nullaccess.web.GameException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Server-authoritative match state machine. No method here trusts a client's
 * clock, score, heart count or claimed result. Every transition is scheduled by
 * the server and every state change is broadcast from a freshly built snapshot.
 */
@Component
public class MatchEngine {

    private static final Logger log = LoggerFactory.getLogger(MatchEngine.class);
    private static final int MAX_POWERUPS = 3;

    private final QuestionRepository repository;
    private final TurnScheduler scheduler;
    private final ServerProperties props;
    private final GameEventPublisher publisher;
    private final Clock clock;
    private final Random random;

    public MatchEngine(QuestionRepository repository, TurnScheduler scheduler, ServerProperties props,
                       GameEventPublisher publisher, Clock clock, Random random) {
        this.repository = repository;
        this.scheduler = scheduler;
        this.props = props;
        this.publisher = publisher;
        this.clock = clock;
        this.random = random;
    }

    public void start(Room room, String requesterId) {
        synchronized (room) {
            requireLobby(room);
            if (!room.isHost(requesterId)) {
                throw GameException.forbidden("HOST_ONLY", "Only the host can start the match.");
            }
            List<Player> connected = room.players().stream().filter(Player::isConnected).toList();
            int minimumPlayers = room.config().solo() ? 1 : props.minPlayers();
            if (connected.size() < minimumPlayers) {
                throw GameException.conflict("NOT_ENOUGH_PLAYERS",
                        "At least " + minimumPlayers + " connected players are required."
                                + (room.config().solo() ? " Solo sessions are played by the host alone." : ""));
            }
            if (connected.stream().anyMatch(p -> !p.isHost() && !p.isReady())) {
                throw GameException.conflict("PLAYERS_NOT_READY", "Every connected player must be ready.");
            }
            QuestionFilter filter = filter(room.config());
            int pool = repository.query(filter).size();
            if (pool == 0) {
                throw GameException.conflict("NO_QUESTIONS",
                        "No reviewed questions match the selected curriculum filters.");
            }
            room.setQuestionPoolSize(pool);
            room.resetForMatch(room.config().startingHearts());
            room.setPhase(GamePhase.COUNTDOWN);
            log.info("Room {} match starting: {} players, {} question pool", room.code(), connected.size(), pool);
            scheduler.schedule(() -> beginQuestion(room), props.countdownMillis());
        }
        publisher.broadcast(room);
    }

    public void submitAnswer(Room room, String playerId, String questionId, JsonNode answer,
                             String clientRequestId) {
        synchronized (room) {
            if (room.phase() == GamePhase.ANSWER_RESOLUTION) {
                Resolution last = room.resolution();
                if (last != null && last.playerId().equals(playerId)
                        && last.questionId().equals(questionId)) {
                    throw GameException.conflict("DUPLICATE_ANSWER",
                            "An answer was already submitted for this turn.");
                }
            }
            if (room.phase() != GamePhase.QUESTION_ACTIVE) {
                throw GameException.conflict("NO_ACTIVE_QUESTION", "There is no active question.");
            }
            Turn turn = room.turn();
            if (turn == null) throw GameException.conflict("NO_ACTIVE_QUESTION", "There is no active question.");
            if (!turn.playerId().equals(playerId)) {
                throw GameException.forbidden("NOT_YOUR_TURN", "It is not your turn.");
            }
            if (questionId == null || !turn.question().id().equals(questionId)) {
                throw GameException.conflict("STALE_QUESTION", "This question is no longer active.");
            }
            if (turn.answered()) {
                if (clientRequestId != null && turn.requestIds().contains(clientRequestId)) {
                    return; // idempotent retry of an already accepted submission
                }
                throw GameException.conflict("DUPLICATE_ANSWER", "An answer was already submitted for this turn.");
            }
            Instant now = clock.instant();
            if (now.isAfter(turn.deadline())) {
                resolve(room, turn, null, null, false, true, false, now);
                publisher.broadcast(room);
                return;
            }
            if (clientRequestId != null && !turn.rememberRequest(clientRequestId)) {
                return;
            }

            Integer option = null;
            Double value = null;
            boolean correct;
            if (turn.type() == QuestionType.NUMERIC) {
                value = numericAnswer(answer);
                if (value == null || !Double.isFinite(value)) {
                    throw GameException.badRequest("INVALID_ANSWER", "Enter a numeric answer.");
                }
                double target = turn.question().correctValue();
                double tolerance = turn.question().tolerance() == null ? 0 : turn.question().tolerance();
                correct = Math.abs(value - target) <= tolerance + 1e-9;
            } else {
                option = optionAnswer(answer, turn.options().size());
                if (option == null) {
                    throw GameException.badRequest("INVALID_ANSWER", "Choose one of the available options.");
                }
                correct = option == turn.correctOption();
            }
            turn.setSubmittedOption(option);
            turn.setSubmittedValue(value);
            turn.setSubmittedAt(now);
            resolve(room, turn, option, value, correct, false, false, now);
        }
        publisher.broadcast(room);
    }

    public void usePowerUp(Room room, String playerId) {
        synchronized (room) {
            if (room.phase() != GamePhase.QUESTION_ACTIVE || room.turn() == null) {
                throw GameException.conflict("NO_ACTIVE_QUESTION", "There is no active question.");
            }
            Turn turn = room.turn();
            if (!turn.playerId().equals(playerId)) {
                throw GameException.forbidden("NOT_YOUR_TURN", "It is not your turn.");
            }
            if (!room.config().powerUpsEnabled()) {
                throw GameException.forbidden("POWERUPS_DISABLED", "Power-ups are disabled for this match.");
            }
            Player player = requirePlayer(room, playerId);
            if (turn.powerUpUsed()) {
                throw GameException.conflict("POWERUP_USED", "A power-up was already used on this turn.");
            }
            if (player.powerUps() <= 0) {
                throw GameException.conflict("NO_POWERUPS", "You have no power-ups left.");
            }
            if (turn.type() == QuestionType.NUMERIC) {
                throw GameException.conflict("POWERUP_UNAVAILABLE", "50:50 is not available for numeric questions.");
            }
            List<Integer> wrong = new ArrayList<>(turn.availableWrongOptions());
            if (wrong.isEmpty()) {
                throw GameException.conflict("POWERUP_UNAVAILABLE", "There is nothing left to eliminate.");
            }
            Collections.shuffle(wrong, random);
            int remove = Math.min(2, wrong.size());
            for (int i = 0; i < remove; i++) turn.disableOption(wrong.get(i));
            turn.setPowerUpUsed(true);
            player.setPowerUps(player.powerUps() - 1);
        }
        publisher.broadcast(room);
    }

    public void skipTurn(Room room, String hostId) {
        synchronized (room) {
            if (!room.isHost(hostId)) {
                throw GameException.forbidden("HOST_ONLY", "Only the host can skip a turn.");
            }
            if (!room.config().hostCanSkip()) {
                throw GameException.forbidden("SKIP_DISABLED", "Host turn skipping is disabled.");
            }
            if (room.phase() != GamePhase.QUESTION_ACTIVE || room.turn() == null) {
                throw GameException.conflict("NO_ACTIVE_QUESTION", "There is no active question.");
            }
            Turn turn = room.turn();
            Player target = requirePlayer(room, turn.playerId());
            if (target.isConnected()) {
                throw GameException.conflict("SKIP_NOT_ALLOWED", "Only a disconnected player's turn can be skipped.");
            }
            resolve(room, turn, null, null, false, false, true, clock.instant());
        }
        publisher.broadcast(room);
    }

    public void rematch(Room room, String hostId) {
        synchronized (room) {
            if (!room.isHost(hostId)) {
                throw GameException.forbidden("HOST_ONLY", "Only the host can request a rematch.");
            }
            if (room.phase() != GamePhase.MATCH_FINISHED) {
                throw GameException.conflict("MATCH_RUNNING", "A rematch is only available after the match ends.");
            }
            room.resetForLobby();
            room.setQuestionPoolSize(poolSize(room));
            log.info("Room {} reset for rematch", room.code());
        }
        publisher.broadcast(room);
    }

    public void close(Room room, String hostId) {
        synchronized (room) {
            if (!room.isHost(hostId)) {
                throw GameException.forbidden("HOST_ONLY", "Only the host can close the room.");
            }
            room.close();
        }
        publisher.broadcast(room);
    }

    public int poolSize(Room room) {
        return repository.query(filter(room.config())).size();
    }

    public void refreshPoolSize(Room room) {
        room.setQuestionPoolSize(poolSize(room));
    }

    private void beginQuestion(Room room) {
        synchronized (room) {
            if (room.isClosed()) return;
            if (room.phase() != GamePhase.COUNTDOWN && room.phase() != GamePhase.TURN_TRANSITION) return;
            String playerId = room.nextTurnPlayerId();
            if (playerId == null) {
                finish(room);
                return;
            }
            Player player = room.player(playerId).orElse(null);
            if (player == null || player.isEliminated()) {
                finish(room);
                return;
            }
            Question question;
            try {
                question = selectQuestion(room);
            } catch (GameException ex) {
                log.error("Room {} cannot select a question: {}", room.code(), ex.getMessage());
                finish(room);
                return;
            }
            Instant now = clock.instant();
            int seconds = room.config().turnSeconds();
            List<String> servedOptions;
            int correctServed;
            if (question.type() == QuestionType.NUMERIC) {
                servedOptions = List.of();
                correctServed = -1;
            } else {
                List<Integer> order = new ArrayList<>();
                for (int i = 0; i < question.options().size(); i++) order.add(i);
                if (question.type() == QuestionType.MULTIPLE_CHOICE) Collections.shuffle(order, random);
                servedOptions = order.stream().map(question.options()::get).toList();
                correctServed = order.indexOf(question.correctOption());
            }
            Turn turn = new Turn(playerId, question, servedOptions, correctServed, now, now.plusSeconds(seconds));
            room.noteTurnStarted(playerId);
            room.incrementTurnNumber();
            room.setTurn(turn);
            room.setResolution(null);
            room.setPhase(GamePhase.QUESTION_ACTIVE);
            room.touch();
            scheduler.schedule(() -> timeout(room, turn), seconds * 1000L);
            log.debug("Room {} turn {}: {} answers {}", room.code(), room.turnNumber(),
                    player.name(), question.id());
        }
        publisher.broadcast(room);
    }

    private void timeout(Room room, Turn expected) {
        synchronized (room) {
            if (room.phase() != GamePhase.QUESTION_ACTIVE || room.turn() != expected) return;
            if (expected.answered()) return;
            resolve(room, expected, null, null, false, true, false, clock.instant());
        }
        publisher.broadcast(room);
    }

    /**
     * Applies one result and schedules the next transition. Caller must hold the
     * room monitor and must broadcast afterwards.
     */
    private void resolve(Room room, Turn turn, Integer submittedOption, Double submittedValue,
                         boolean correct, boolean timedOut, boolean skipped, Instant now) {
        Player player = requirePlayer(room, turn.playerId());
        turn.markAnswered();
        if (turn.submittedAt() == null) turn.setSubmittedAt(now);

        int heartDelta = 0;
        int scoreDelta = 0;
        if (correct) {
            long remaining = Math.max(0, Duration.between(now, turn.deadline()).toSeconds());
            int timeBonus = (int) Math.min(remaining, room.config().turnSeconds()) * 5;
            int streakBonus = player.streak() * 10;
            scoreDelta = 100 + timeBonus + streakBonus;
            player.addScore(scoreDelta);
            player.incrementCorrect();
            player.setStreak(player.streak() + 1);
            if (room.config().powerUpsEnabled()) {
                player.setPowerUps(Math.min(MAX_POWERUPS, player.powerUps() + 1));
            }
        } else if (!skipped) {
            heartDelta = -1;
            player.setHearts(player.hearts() - 1);
            player.incrementWrong();
            player.setStreak(0);
        }

        boolean eliminatedNow = false;
        int aliveAfter = room.aliveCount();
        boolean shouldFinish = false;

        if (room.config().solo()) {
            // Solo session: the single operator plays until hearts run out; exhausting them
            // ends the session with the operator as the survivor.
            if (!player.isEliminated() && player.hearts() <= 0) {
                player.setEliminated(true);
                player.setPlacement(1);
                room.setWinnerId(player.id());
                shouldFinish = true;
            }
        } else {
            if (!player.isEliminated() && player.hearts() <= 0) {
                int aliveBefore = room.aliveCount();
                player.setEliminated(true);
                player.setPlacement(Math.max(2, aliveBefore));
                eliminatedNow = true;
            }
            aliveAfter = room.aliveCount();
            if (eliminatedNow && aliveAfter <= 1) {
                room.setWinnerId(aliveAfter == 1 ? room.alivePlayers().get(0).id() : null);
                shouldFinish = true;
            }
        }

        String answerText = turn.question().correctAnswerText();
        if (turn.type() == QuestionType.NUMERIC && turn.question().correctValue() != null) {
            answerText = BigDecimal.valueOf(turn.question().correctValue())
                    .stripTrailingZeros().toPlainString();
        }
        Resolution resolution = new Resolution(
                player.id(), player.name(), turn.question().id(), turn.type().name(),
                turn.options(), turn.type() == QuestionType.NUMERIC ? null : turn.correctOption(),
                turn.question().correctValue(), turn.question().tolerance(), answerText,
                submittedOption, submittedValue, correct, timedOut, skipped,
                heartDelta, scoreDelta, eliminatedNow, turn.question().explanation(),
                turn.question().chapter(), turn.question().moduleName(),
                turn.question().learningOutcome(), now
        );
        room.setResolution(resolution);
        room.setPhase(GamePhase.ANSWER_RESOLUTION);
        room.touch();

        if (shouldFinish) {
            scheduler.schedule(() -> finish(room), props.answerResolutionMillis());
        } else {
            scheduler.schedule(() -> advance(room), props.answerResolutionMillis());
        }
        log.info("Room {} turn {} resolved: {} {} (hearts {}, score +{})", room.code(),
                room.turnNumber(), player.name(), correct ? "CORRECT" : timedOut ? "TIMEOUT" : skipped ? "SKIPPED" : "WRONG",
                player.hearts(), scoreDelta);
    }

    private void advance(Room room) {
        synchronized (room) {
            if (room.phase() != GamePhase.ANSWER_RESOLUTION) return;
            // A solo session always has one alive operator, so the alive-count guard must not
            // end it mid-session; solo play runs until the operator exhausts their hearts.
            boolean matchOver = room.winnerId() != null
                    || (!room.config().solo() && room.aliveCount() <= 1);
            if (matchOver) {
                finish(room);
                return;
            }
            room.setPhase(GamePhase.TURN_TRANSITION);
            scheduler.schedule(() -> beginQuestion(room), props.turnTransitionMillis());
        }
        publisher.broadcast(room);
    }

    private void finish(Room room) {
        if (room.phase() == GamePhase.MATCH_FINISHED) return;
        String winner = room.winnerId();
        if (winner == null) {
            List<Player> alive = room.alivePlayers();
            if (alive.size() == 1) {
                winner = alive.get(0).id();
            } else if (alive.size() > 1) {
                winner = alive.stream().max(java.util.Comparator.comparingInt(Player::score))
                        .map(Player::id).orElse(null);
            }
        }
        room.setWinnerId(winner);
        if (winner != null) {
            room.player(winner).ifPresent(p -> p.setPlacement(1));
        }
        room.setPhase(GamePhase.MATCH_FINISHED);
        room.setFinishedAt(clock.instant());
        room.touch();
        log.info("Room {} match finished. Winner: {}", room.code(),
                winner == null ? "draw" : room.player(winner).map(Player::name).orElse("?"));
        publisher.broadcast(room);
    }

    private Question selectQuestion(Room room) {
        QuestionFilter filter = filter(room.config());
        List<Question> pool = repository.query(filter);
        if (pool.isEmpty()) {
            throw GameException.conflict("NO_QUESTIONS", "No questions match the selected filters.");
        }
        List<Question> candidates = pool.stream()
                .filter(q -> !room.usedQuestionIds().contains(q.id()))
                .toList();
        if (candidates.isEmpty()) {
            room.usedQuestionIds().clear();
            candidates = pool;
        }
        Question chosen = candidates.get(random.nextInt(candidates.size()));
        room.usedQuestionIds().add(chosen.id());
        return chosen;
    }

    private QuestionFilter filter(GameConfig config) {
        return new QuestionFilter(config.years(), config.semesters(), config.modules(),
                config.difficultyMin(), config.difficultyMax());
    }

    private Player requirePlayer(Room room, String playerId) {
        return room.player(playerId)
                .orElseThrow(() -> GameException.notFound("Player is no longer in this room."));
    }

    private void requireLobby(Room room) {
        if (room.phase() != GamePhase.LOBBY) {
            throw GameException.conflict("NOT_IN_LOBBY", "The match has already started.");
        }
    }

    private Integer optionAnswer(JsonNode answer, int optionCount) {
        if (answer == null || answer.isNull()) return null;
        JsonNode node = answer;
        if (answer.isObject()) node = answer.get("option");
        if (node == null) return null;
        int value;
        if (node.isInt() || node.isLong()) {
            value = node.asInt();
        } else if (node.isTextual()) {
            try {
                value = Integer.parseInt(node.asText().trim());
            } catch (NumberFormatException ex) {
                return null;
            }
        } else {
            return null;
        }
        return value >= 0 && value < optionCount ? value : null;
    }

    private Double numericAnswer(JsonNode answer) {
        if (answer == null || answer.isNull()) return null;
        JsonNode node = answer;
        if (answer.isObject()) node = answer.get("value");
        if (node == null) return null;
        if (node.isNumber()) return node.asDouble();
        if (node.isTextual()) {
            try {
                return Double.parseDouble(node.asText().trim().replace(',', '.'));
            } catch (NumberFormatException ex) {
                return null;
            }
        }
        return null;
    }
}

package com.nullaccess.game;

import com.nullaccess.room.Room;
import com.nullaccess.room.RoomService;
import com.nullaccess.support.GameHarness;
import com.nullaccess.web.GameException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MatchEngineTest {

    private GameHarness h;

    @BeforeEach
    void setUp() {
        h = new GameHarness();
    }

    private static GameConfig config(int hearts, String... modules) {
        return new GameConfig(hearts, 20, Set.of(1, 2, 3), Set.of(1, 2), Set.of(modules),
                1, 4, false, true, true, true, false);
    }

    private RoomService.PlayerContext[] room(int hearts, String... modules) {
        RoomService.PlayerContext host = h.createRoom("HOST", config(hearts, modules));
        RoomService.PlayerContext guest = h.join(host, "GUEST");
        h.ready(guest, true);
        return new RoomService.PlayerContext[]{host, guest};
    }

    private static void assertCode(Runnable action, String code) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(GameException.class,
                        ex -> assertThat(ex.code()).isEqualTo(code));
    }

    private static RoomService.PlayerContext byId(RoomService.PlayerContext[] players, String id) {
        for (RoomService.PlayerContext ctx : players) {
            if (ctx.player().id().equals(id)) return ctx;
        }
        throw new AssertionError("Unknown player " + id);
    }

    @Test
    void startRequiresAtLeastTwoConnectedPlayers() {
        RoomService.PlayerContext host = h.createRoom("HOST", config(3, "ALG101"));

        assertCode(() -> h.start(host), "NOT_ENOUGH_PLAYERS");
        assertThat(h.room(host).phase()).isEqualTo(GamePhase.LOBBY);
    }

    @Test
    void startRequiresEveryGuestToBeReady() {
        RoomService.PlayerContext host = h.createRoom("HOST", config(3, "ALG101"));
        h.join(host, "GUEST");

        assertCode(() -> h.start(host), "PLAYERS_NOT_READY");
    }

    @Test
    void onlyTheHostCanStart() {
        RoomService.PlayerContext[] players = room(3, "ALG101");

        assertCode(() -> h.start(players[1]), "HOST_ONLY");
    }

    @Test
    void startMovesToCountdownThenServesTheHostFirst() {
        RoomService.PlayerContext[] players = room(3, "ALG101");
        RoomService.PlayerContext host = players[0];
        Room room = h.room(host);

        h.start(host);
        assertThat(room.phase()).isEqualTo(GamePhase.COUNTDOWN);
        assertThat(room.turn()).isNull();

        assertThat(h.runUntilQuestion(room)).isTrue();
        assertThat(room.phase()).isEqualTo(GamePhase.QUESTION_ACTIVE);
        assertThat(room.turn().playerId()).isEqualTo(host.player().id());
        assertThat(room.turnNumber()).isEqualTo(1);
        assertThat(room.round()).isEqualTo(1);
    }

    @Test
    void soloSessionStartsWithTheHostAloneAndEndsWhenHeartsRunOut() {
        GameConfig solo = new GameConfig(1, 20, Set.of(1, 2, 3), Set.of(1, 2), Set.of("ALG101"),
                1, 4, false, true, true, true, true);
        RoomService.PlayerContext host = h.createRoom("HOST", solo);
        Room room = h.room(host);

        h.start(host);
        assertThat(h.runUntilQuestion(room)).isTrue();
        assertThat(room.phase()).isEqualTo(GamePhase.QUESTION_ACTIVE);
        assertThat(room.turn().playerId()).isEqualTo(host.player().id());

        // A correct solo answer must not end the session: solo play continues to the next turn.
        h.answerCorrect(host);
        assertThat(room.phase()).isEqualTo(GamePhase.ANSWER_RESOLUTION);
        assertThat(room.resolution().correct()).isTrue();
        assertThat(h.runUntilQuestion(room)).isTrue();
        assertThat(room.phase()).isEqualTo(GamePhase.QUESTION_ACTIVE);
        assertThat(room.turnNumber()).isEqualTo(2);

        // The wrong answer burns the final heart and ends the solo session with the survivor winning.
        h.answerWrong(host);
        assertThat(room.phase()).isEqualTo(GamePhase.ANSWER_RESOLUTION);
        assertThat(room.resolution().heartDelta()).isEqualTo(-1);
        assertThat(host.player().hearts()).isZero();
        assertThat(h.runUntilFinished(room)).isTrue();
        assertThat(room.phase()).isEqualTo(GamePhase.MATCH_FINISHED);
        assertThat(room.winnerId()).isEqualTo(host.player().id());
        assertThat(host.player().isEliminated()).isTrue();
    }

    @Test
    void correctAnswerScoresAndAwardsACharge() {
        RoomService.PlayerContext[] players = room(3, "ALG101");
        RoomService.PlayerContext host = players[0];
        Room room = h.room(host);
        h.start(host);
        h.runUntilQuestion(room);
        int powerUpsBefore = host.player().powerUps();

        h.answerCorrect(host);

        assertThat(room.phase()).isEqualTo(GamePhase.ANSWER_RESOLUTION);
        assertThat(room.resolution().correct()).isTrue();
        assertThat(room.resolution().heartDelta()).isZero();
        assertThat(room.resolution().scoreDelta()).isGreaterThanOrEqualTo(100);
        assertThat(host.player().score()).isEqualTo(room.resolution().scoreDelta());
        assertThat(host.player().streak()).isEqualTo(1);
        assertThat(host.player().correctAnswers()).isEqualTo(1);
        assertThat(host.player().powerUps()).isEqualTo(Math.min(3, powerUpsBefore + 1));
        assertThat(room.resolution().correctAnswerText()).isNotBlank();
    }

    @Test
    void wrongAnswerCostsExactlyOneHeart() {
        RoomService.PlayerContext[] players = room(3, "ALG101");
        RoomService.PlayerContext host = players[0];
        Room room = h.room(host);
        h.start(host);
        h.runUntilQuestion(room);

        h.answerWrong(host);

        assertThat(room.resolution().correct()).isFalse();
        assertThat(room.resolution().timedOut()).isFalse();
        assertThat(room.resolution().heartDelta()).isEqualTo(-1);
        assertThat(host.player().hearts()).isEqualTo(2);
        assertThat(host.player().wrongAnswers()).isEqualTo(1);
        assertThat(host.player().streak()).isZero();
        assertThat(host.player().isEliminated()).isFalse();
    }

    @Test
    void timeoutCostsOneHeartWithoutAnAnswer() {
        RoomService.PlayerContext[] players = room(3, "ALG101");
        RoomService.PlayerContext host = players[0];
        Room room = h.room(host);
        h.start(host);
        h.runUntilQuestion(room);

        h.scheduler.runNext(); // the scheduled turn timeout

        assertThat(room.phase()).isEqualTo(GamePhase.ANSWER_RESOLUTION);
        assertThat(room.resolution().timedOut()).isTrue();
        assertThat(room.resolution().heartDelta()).isEqualTo(-1);
        assertThat(host.player().hearts()).isEqualTo(2);
    }

    @Test
    void lateAnswerIsRejectedAndScoredAsTimeout() {
        RoomService.PlayerContext[] players = room(3, "ALG101");
        RoomService.PlayerContext host = players[0];
        Room room = h.room(host);
        h.start(host);
        h.runUntilQuestion(room);

        h.clock.advanceMillis(25_000);
        h.answerCorrect(host);

        assertThat(room.resolution().timedOut()).isTrue();
        assertThat(room.resolution().correct()).isFalse();
        assertThat(host.player().hearts()).isEqualTo(2);
        assertThat(host.player().score()).isZero();
    }

    @Test
    void duplicateAnswerIsRejected() {
        RoomService.PlayerContext[] players = room(3, "ALG101");
        RoomService.PlayerContext host = players[0];
        Room room = h.room(host);
        h.start(host);
        h.runUntilQuestion(room);

        h.answerCorrect(host);
        assertCode(() -> h.answerCorrect(host), "DUPLICATE_ANSWER");
    }

    @Test
    void onlyTheActivePlayerMayAnswer() {
        RoomService.PlayerContext[] players = room(3, "ALG101");
        Room room = h.room(players[0]);
        h.start(players[0]);
        h.runUntilQuestion(room);

        assertCode(() -> h.answerOption(players[1], 0), "NOT_YOUR_TURN");
    }

    @Test
    void staleQuestionIsRejected() {
        RoomService.PlayerContext[] players = room(3, "ALG101");
        RoomService.PlayerContext host = players[0];
        Room room = h.room(host);
        h.start(host);
        h.runUntilQuestion(room);

        assertCode(() -> h.service.submitAnswer(host.token(), "NOT-THE-QUESTION",
                h.mapper.valueToTree(Map.of("option", 0)), UUID.randomUUID().toString()), "STALE_QUESTION");
    }

    @Test
    void outOfRangeOptionIsRejected() {
        RoomService.PlayerContext[] players = room(3, "ALG101");
        Room room = h.room(players[0]);
        h.start(players[0]);
        h.runUntilQuestion(room);

        assertCode(() -> h.answerOption(players[0], 99), "INVALID_ANSWER");
        assertThat(room.phase()).isEqualTo(GamePhase.QUESTION_ACTIVE);
    }

    @Test
    void fiftyFiftyBurnsTwoWrongOptionsOnce() {
        RoomService.PlayerContext[] players = room(3, "ALG101");
        RoomService.PlayerContext host = players[0];
        Room room = h.room(host);
        h.start(host);
        h.runUntilQuestion(room);

        int correct = room.turn().correctOption();
        h.usePowerUp(host);

        assertThat(room.turn().disabledOptions()).hasSize(2);
        assertThat(room.turn().disabledOptions()).doesNotContain(correct);
        assertThat(room.turn().powerUpUsed()).isTrue();
        assertThat(host.player().powerUps()).isZero();

        assertCode(() -> h.usePowerUp(host), "POWERUP_USED");
    }

    @Test
    void fiftyFiftyIsUnavailableOnNumericQuestions() {
        RoomService.PlayerContext[] players = room(3, "NUM301");
        Room room = h.room(players[0]);
        h.start(players[0]);
        h.runUntilQuestion(room);

        assertThat(room.turn().type()).isEqualTo(com.nullaccess.question.QuestionType.NUMERIC);
        assertCode(() -> h.usePowerUp(players[0]), "POWERUP_UNAVAILABLE");
    }

    @Test
    void numericAnswerWithinToleranceIsCorrect() {
        RoomService.PlayerContext[] players = room(3, "NUM101");
        RoomService.PlayerContext host = players[0];
        Room room = h.room(host);
        h.start(host);
        h.runUntilQuestion(room);

        double target = room.turn().question().correctValue();
        double tolerance = room.turn().question().tolerance();
        h.answerValue(host, target + tolerance * 0.5);

        assertThat(room.resolution().correct()).isTrue();
        assertThat(room.resolution().submittedValue()).isEqualTo(target + tolerance * 0.5);
        assertThat(host.player().hearts()).isEqualTo(3);
    }

    @Test
    void numericAnswerOutsideToleranceIsWrong() {
        RoomService.PlayerContext[] players = room(3, "NUM101");
        RoomService.PlayerContext host = players[0];
        Room room = h.room(host);
        h.start(host);
        h.runUntilQuestion(room);

        h.answerValue(host, room.turn().question().correctValue() + 1.0);

        assertThat(room.resolution().correct()).isFalse();
        assertThat(host.player().hearts()).isEqualTo(2);
    }

    @Test
    void eliminationEndsTheMatchWithTheLastOperatorStanding() {
        RoomService.PlayerContext[] players = room(1, "ALG101");
        RoomService.PlayerContext host = players[0];
        RoomService.PlayerContext guest = players[1];
        Room room = h.room(host);
        h.start(host);
        h.runUntilQuestion(room);

        h.answerWrong(host);

        assertThat(host.player().isEliminated()).isTrue();
        assertThat(host.player().placement()).isEqualTo(2);
        assertThat(room.winnerId()).isEqualTo(guest.player().id());
        assertThat(room.aliveCount()).isEqualTo(1);

        assertThat(h.runUntilFinished(room)).isTrue();
        assertThat(room.phase()).isEqualTo(GamePhase.MATCH_FINISHED);
        assertThat(room.winnerId()).isEqualTo(guest.player().id());
        assertThat(guest.player().placement()).isEqualTo(1);
    }

    @Test
    void standingsPlaceTheWinnerFirst() {
        RoomService.PlayerContext[] players = room(1, "ALG101");
        RoomService.PlayerContext host = players[0];
        RoomService.PlayerContext guest = players[1];
        Room room = h.room(host);
        h.start(host);
        h.runUntilQuestion(room);
        h.answerWrong(host);
        h.runUntilFinished(room);

        var rankings = room.snapshot(1).match().rankings();

        assertThat(rankings).hasSize(2);
        assertThat(rankings.get(0).playerId()).isEqualTo(guest.player().id());
        assertThat(rankings.get(0).rank()).isEqualTo(1);
        assertThat(rankings.get(1).playerId()).isEqualTo(host.player().id());
        assertThat(rankings.get(1).eliminated()).isTrue();
    }

    @Test
    void rematchReturnsEveryoneToTheLobbyWithFreshHearts() {
        RoomService.PlayerContext[] players = room(1, "ALG101");
        RoomService.PlayerContext host = players[0];
        RoomService.PlayerContext guest = players[1];
        Room room = h.room(host);
        h.start(host);
        h.runUntilQuestion(room);
        h.answerWrong(host);
        h.runUntilFinished(room);

        h.rematch(host);

        assertThat(room.phase()).isEqualTo(GamePhase.LOBBY);
        assertThat(room.winnerId()).isNull();
        assertThat(room.turn()).isNull();
        assertThat(room.resolution()).isNull();
        assertThat(host.player().hearts()).isEqualTo(1);
        assertThat(host.player().score()).isZero();
        assertThat(host.player().isEliminated()).isFalse();
        assertThat(host.player().isReady()).isTrue();
        assertThat(guest.player().isReady()).isFalse();
    }

    @Test
    void onlyTheHostCanRematch() {
        RoomService.PlayerContext[] players = room(1, "ALG101");
        Room room = h.room(players[0]);
        h.start(players[0]);
        h.runUntilQuestion(room);
        h.answerWrong(players[0]);
        h.runUntilFinished(room);

        assertCode(() -> h.rematch(players[1]), "HOST_ONLY");
    }

    @Test
    void skipOnlyWorksForADisconnectedOperator() {
        RoomService.PlayerContext[] players = room(3, "ALG101");
        RoomService.PlayerContext host = players[0];
        Room room = h.room(host);
        h.start(host);
        h.runUntilQuestion(room);

        assertCode(() -> h.skip(host), "SKIP_NOT_ALLOWED");

        h.disconnect(host);
        h.skip(host);

        assertThat(room.resolution().skipped()).isTrue();
        assertThat(room.resolution().heartDelta()).isZero();
        assertThat(host.player().hearts()).isEqualTo(3);
    }

    @Test
    void filtersRestrictTheServedCurriculum() {
        GameConfig onlyYearThreeSemesterOne = new GameConfig(3, 20, Set.of(3), Set.of(1), Set.of(),
                1, 4, false, true, true, true, false);
        RoomService.PlayerContext host = h.createRoom("HOST", onlyYearThreeSemesterOne);
        RoomService.PlayerContext guest = h.join(host, "GUEST");
        h.ready(guest, true);
        Room room = h.room(host);
        h.start(host);

        Set<String> served = new HashSet<>();
        for (int turn = 0; turn < 3; turn++) {
            assertThat(h.runUntilQuestion(room)).isTrue();
            assertThat(room.turn().question().academicYear()).isEqualTo(3);
            assertThat(room.turn().question().semester()).isEqualTo(1);
            served.add(room.turn().question().id());
            h.answerCorrect(byId(new RoomService.PlayerContext[]{host, guest}, room.turn().playerId()));
        }

        assertThat(served).hasSize(3);
    }

    @Test
    void poolSizeReflectsTheConfiguredFilter() {
        RoomService.PlayerContext[] players = room(3, "ALG101");
        Room room = h.room(players[0]);

        h.start(players[0]);

        assertThat(room.questionPoolSize()).isEqualTo(3);
    }

    @Test
    void roundAdvancesAfterAFullPassThroughTheSeats() {
        RoomService.PlayerContext[] players = room(3, "ALG101");
        Room room = h.room(players[0]);
        h.start(players[0]);

        h.runUntilQuestion(room);
        assertThat(room.round()).isEqualTo(1);
        h.answerCorrect(players[0]);

        h.runUntilQuestion(room);
        assertThat(room.round()).isEqualTo(1);
        h.answerCorrect(players[1]);

        h.runUntilQuestion(room);
        assertThat(room.round()).isEqualTo(2);
        assertThat(room.snapshot(1).turn().round()).isEqualTo(2);
    }

    @Test
    void powerUpsCanBeDisabledByTheHost() {
        GameConfig noPowerUps = new GameConfig(3, 20, Set.of(1, 2, 3), Set.of(1, 2), Set.of("ALG101"),
                1, 4, false, false, true, true, false);
        RoomService.PlayerContext host = h.createRoom("HOST", noPowerUps);
        RoomService.PlayerContext guest = h.join(host, "GUEST");
        h.ready(guest, true);
        Room room = h.room(host);
        h.start(host);
        h.runUntilQuestion(room);
        int powerUpsBefore = host.player().powerUps();

        assertCode(() -> h.usePowerUp(host), "POWERUPS_DISABLED");
        h.answerCorrect(host);

        assertThat(host.player().powerUps()).isEqualTo(powerUpsBefore);
    }

    @Test
    void closingTheRoomReleasesIt() {
        RoomService.PlayerContext[] players = room(3, "ALG101");

        h.close(players[0]);

        assertCode(() -> h.service.requireRoom(players[0].room().code()), "NOT_FOUND");
    }

    @Test
    void nonHostCannotCloseTheRoom() {
        RoomService.PlayerContext[] players = room(3, "ALG101");

        assertCode(() -> h.close(players[1]), "HOST_ONLY");
    }

    @Test
    void matchCannotStartWhenNoQuestionMatchesTheFilter() {
        // BIN101 only holds year 1 semester 2 questions; asking for year 3 yields an empty pool.
        GameConfig impossible = new GameConfig(3, 20, Set.of(3), Set.of(2), Set.of("BIN101"),
                1, 4, false, true, true, true, false);
        RoomService.PlayerContext host = h.createRoom("HOST", impossible);
        RoomService.PlayerContext guest = h.join(host, "GUEST");
        h.ready(guest, true);

        assertCode(() -> h.start(host), "NO_QUESTIONS");
    }
}

package com.nullaccess.transport;

import com.nullaccess.game.GameConfig;
import com.nullaccess.game.GamePhase;
import com.nullaccess.room.Room;
import com.nullaccess.room.RoomService;
import com.nullaccess.support.GameHarness;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SnapshotFactoryTest {

    private GameHarness h;

    @BeforeEach
    void setUp() {
        h = new GameHarness();
    }

    private RoomService.PlayerContext[] startedRoom(int hearts) {
        GameConfig config = new GameConfig(hearts, 20, Set.of(1, 2, 3), Set.of(1, 2), Set.of("ALG101"),
                1, 4, false, true, true, true, false);
        RoomService.PlayerContext host = h.createRoom("HOST", config);
        RoomService.PlayerContext guest = h.join(host, "GUEST");
        h.ready(guest, true);
        h.start(host);
        h.runUntilQuestion(h.room(host));
        return new RoomService.PlayerContext[]{host, guest};
    }

    @Test
    void lobbySnapshotHasNoTurnOrResolution() {
        RoomService.PlayerContext host = h.createRoom("HOST", GameConfig.defaults());

        var snapshot = h.room(host).snapshot(1);

        assertThat(snapshot.type()).isEqualTo("STATE");
        assertThat(snapshot.protocolVersion()).isEqualTo(1);
        assertThat(snapshot.phase()).isEqualTo(GamePhase.LOBBY);
        assertThat(snapshot.turn()).isNull();
        assertThat(snapshot.resolution()).isNull();
        assertThat(snapshot.winnerId()).isNull();
        assertThat(snapshot.serverTime()).isPositive();
    }

    @Test
    void activeTurnNeverSerialisesTheCorrectAnswer() throws Exception {
        RoomService.PlayerContext[] players = startedRoom(3);
        var snapshot = h.room(players[0]).snapshot(1);

        assertThat(snapshot.turn()).isNotNull();
        assertThat(snapshot.turn().options()).hasSize(4);
        assertThat(snapshot.turn().deadlineEpochMillis()).isPositive();
        assertThat(snapshot.resolution()).isNull();

        String json = h.mapper.writeValueAsString(snapshot.turn());
        assertThat(json).doesNotContain("correctOption");
        assertThat(json).doesNotContain("correctValue");
        assertThat(json).doesNotContain("explanation");
        assertThat(json).doesNotContain("correctAnswerText");
    }

    @Test
    void resolutionExposesTheAnswerOnlyAfterLockIn() {
        RoomService.PlayerContext[] players = startedRoom(3);
        Room room = h.room(players[0]);

        h.answerCorrect(players[0]);
        var snapshot = room.snapshot(1);

        assertThat(snapshot.phase()).isEqualTo(GamePhase.ANSWER_RESOLUTION);
        assertThat(snapshot.resolution()).isNotNull();
        assertThat(snapshot.resolution().correct()).isTrue();
        assertThat(snapshot.resolution().correctOption()).isNotNull();
        assertThat(snapshot.resolution().correctAnswerText()).isNotBlank();
        assertThat(snapshot.resolution().explanation()).isNotBlank();
        assertThat(snapshot.turn().answered()).isTrue();
    }

    @Test
    void fiftyFiftyOptionsAreVisibleToEveryClient() {
        RoomService.PlayerContext[] players = startedRoom(3);
        Room room = h.room(players[0]);

        h.usePowerUp(players[0]);
        var snapshot = room.snapshot(1);

        assertThat(snapshot.turn().disabledOptions()).hasSize(2);
        assertThat(snapshot.turn().powerUpUsed()).isTrue();
    }

    @Test
    void configListsAreDeterministicallyOrdered() {
        GameConfig config = new GameConfig(3, 20, Set.of(3, 1, 2), Set.of(2, 1), Set.of(),
                1, 4, false, true, true, true, false);
        RoomService.PlayerContext host = h.createRoom("HOST", config);

        var snapshot = h.room(host).snapshot(1);

        assertThat(snapshot.config().years()).containsExactly(1, 2, 3);
        assertThat(snapshot.config().semesters()).containsExactly(1, 2);
    }

    @Test
    void configSurfacesTheSoloFlag() {
        GameConfig solo = new GameConfig(2, 20, Set.of(1, 2, 3), Set.of(1, 2), Set.of(),
                1, 4, false, true, true, true, true);
        RoomService.PlayerContext host = h.createRoom("HOST", solo);

        var snapshot = h.room(host).snapshot(1);

        assertThat(snapshot.config().solo()).isTrue();
    }

    @Test
    void playersNeverExposeSessionTokens() throws Exception {
        RoomService.PlayerContext[] players = startedRoom(3);

        String json = h.mapper.writeValueAsString(h.room(players[0]).snapshot(1));

        assertThat(json).doesNotContain(players[0].token());
        assertThat(json).doesNotContain(players[1].token());
        assertThat(json).doesNotContain("activeSessionId");
    }

    @Test
    void closedRoomHasNoActiveTurn() {
        RoomService.PlayerContext[] players = startedRoom(3);
        Room room = h.room(players[0]);

        room.close();
        var snapshot = room.snapshot(1);

        assertThat(snapshot.phase()).isEqualTo(GamePhase.CLOSED);
        assertThat(snapshot.turn()).isNull();
    }

    @Test
    void matchViewCountsAlivePlayers() {
        RoomService.PlayerContext[] players = startedRoom(1);
        Room room = h.room(players[0]);

        h.answerWrong(players[0]);
        var snapshot = room.snapshot(1);

        assertThat(snapshot.match().aliveCount()).isEqualTo(1);
        assertThat(snapshot.match().playerCount()).isEqualTo(2);
        assertThat(snapshot.match().questionPoolSize()).isEqualTo(3);
        assertThat(snapshot.match().rankings()).hasSize(2);
    }
}

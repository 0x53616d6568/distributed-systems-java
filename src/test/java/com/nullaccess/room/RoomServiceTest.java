package com.nullaccess.room;

import com.nullaccess.game.GameConfig;
import com.nullaccess.support.GameHarness;
import com.nullaccess.web.GameException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RoomServiceTest {

    private GameHarness h;

    @BeforeEach
    void setUp() {
        h = new GameHarness();
    }

    private static GameConfig config(int hearts) {
        return new GameConfig(hearts, 20, Set.of(1, 2, 3), Set.of(1, 2), Set.of(),
                1, 4, false, true, true, true, false);
    }

    private static void assertCode(Runnable action, String code) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(GameException.class,
                        ex -> assertThat(ex.code()).isEqualTo(code));
    }

    @Test
    void createdHostIsConnectedReadyAndAlone() {
        RoomService.PlayerContext host = h.createRoom("NIGHT SHIFT", config(3));
        Room room = h.room(host);

        assertThat(room.size()).isEqualTo(1);
        assertThat(host.player().isHost()).isTrue();
        assertThat(host.player().isReady()).isTrue();
        assertThat(host.player().isConnected()).isTrue();
        assertThat(host.player().hearts()).isEqualTo(3);
        assertThat(room.phase()).isEqualTo(com.nullaccess.game.GamePhase.LOBBY);
    }

    @Test
    void roomCodeIsFourSafeCharacters() {
        for (int i = 0; i < 8; i++) {
            RoomService.PlayerContext host = h.createRoom("HOST " + i, config(3));
            assertThat(host.room().code()).matches("[A-HJ-NP-Z2-9]{4}");
        }
    }

    @Test
    void invalidHostNameIsRejected() {
        assertCode(() -> h.createRoom("A", config(3)), "INVALID_NAME");
        assertCode(() -> h.createRoom("HOST@HOME", config(3)), "INVALID_NAME");
        assertCode(() -> h.createRoom("A".repeat(21), config(3)), "INVALID_NAME");
    }

    @Test
    void joinRejectsDuplicateNamesCaseInsensitively() {
        RoomService.PlayerContext host = h.createRoom("NIGHT SHIFT", config(3));

        assertCode(() -> h.join(host, "night shift"), "NAME_TAKEN");
    }

    @Test
    void roomAcceptsSixPlayersAndThenRefuses() {
        RoomService.PlayerContext host = h.createRoom("HOST", config(3));
        for (int i = 1; i <= 5; i++) {
            h.join(host, "PLAYER " + i);
        }
        assertThat(h.room(host).size()).isEqualTo(6);

        assertCode(() -> h.join(host, "PLAYER 6"), "ROOM_FULL");
    }

    @Test
    void joinIsRejectedOnceTheMatchStarted() {
        RoomService.PlayerContext host = h.createRoom("HOST", config(3));
        RoomService.PlayerContext guest = h.join(host, "GUEST");
        h.ready(guest, true);
        h.start(host);

        assertCode(() -> h.join(host, "LATE"), "MATCH_RUNNING");
    }

    @Test
    void unknownRoomIsNotFound() {
        assertCode(() -> h.service.join("ZZZZ", "GUEST", "test-client"), "NOT_FOUND");
        assertCode(() -> h.service.requireRoom("ZZZZ"), "NOT_FOUND");
    }

    @Test
    void reconnectRejectsAnUnknownToken() {
        assertCode(() -> h.service.reconnect("not-a-token", "session"), "INVALID_SESSION");
    }

    @Test
    void aSecondLiveSessionIsRejected() {
        RoomService.PlayerContext host = h.createRoom("HOST", config(3));
        h.service.reconnect(host.token(), "session-one");

        assertCode(() -> h.service.reconnect(host.token(), "session-two"), "SESSION_IN_USE");
    }

    @Test
    void disconnectThenReconnectInsideTheGraceWindowRestoresTheSeat() {
        RoomService.PlayerContext host = h.createRoom("HOST", config(3));
        RoomService.PlayerContext guest = h.join(host, "GUEST");
        h.service.reconnect(guest.token(), "session-one");

        h.service.disconnect(host.room().code(), guest.player().id(), "session-one");
        assertThat(guest.player().isConnected()).isFalse();
        assertThat(guest.player().reconnectDeadline()).isNotNull();

        h.clock.advanceMillis(30_000);
        h.service.reconnect(guest.token(), "session-two");

        assertThat(guest.player().isConnected()).isTrue();
        assertThat(guest.player().reconnectDeadline()).isNull();
    }

    @Test
    void expiredGraceWindowRejectsTheToken() {
        RoomService.PlayerContext host = h.createRoom("HOST", config(3));
        RoomService.PlayerContext guest = h.join(host, "GUEST");
        h.service.disconnect(host.room().code(), guest.player().id(), "session-one");

        h.clock.advanceMillis(61_000);

        assertCode(() -> h.service.requireContext(guest.token()), "SESSION_EXPIRED");
        assertCode(() -> h.service.reconnect(guest.token(), "session-two"), "SESSION_EXPIRED");
    }

    @Test
    void expiredLobbyGuestIsRemovedFromTheRoster() {
        RoomService.PlayerContext host = h.createRoom("HOST", config(3));
        RoomService.PlayerContext guest = h.join(host, "GUEST");
        Room room = h.room(host);
        h.service.disconnect(room.code(), guest.player().id(), "session-one");

        h.clock.advanceMillis(61_000);
        h.scheduler.runNext();

        assertThat(room.size()).isEqualTo(1);
        assertThat(room.player(guest.player().id())).isEmpty();
    }

    @Test
    void readyCanBeToggledOnlyInTheLobby() {
        RoomService.PlayerContext host = h.createRoom("HOST", config(3));
        RoomService.PlayerContext guest = h.join(host, "GUEST");

        h.ready(guest, true);
        assertThat(guest.player().isReady()).isTrue();
        h.ready(guest, false);
        assertThat(guest.player().isReady()).isFalse();

        h.ready(guest, true);
        h.start(host);
        assertCode(() -> h.ready(guest, false), "NOT_IN_LOBBY");
    }

    @Test
    void hostCannotMarkItselfUnready() {
        RoomService.PlayerContext host = h.createRoom("HOST", config(3));

        assertCode(() -> h.ready(host, false), "HOST_ALWAYS_READY");
    }

    @Test
    void onlyTheHostMayEditTheRules() {
        RoomService.PlayerContext host = h.createRoom("HOST", config(3));
        RoomService.PlayerContext guest = h.join(host, "GUEST");

        assertCode(() -> h.service.updateConfig(guest.token(), config(5)), "HOST_ONLY");
    }

    @Test
    void editingRulesResetsEveryHeartCounter() {
        RoomService.PlayerContext host = h.createRoom("HOST", config(3));
        RoomService.PlayerContext guest = h.join(host, "GUEST");

        h.service.updateConfig(host.token(), config(5));

        assertThat(host.player().hearts()).isEqualTo(5);
        assertThat(host.player().maxHearts()).isEqualTo(5);
        assertThat(guest.player().hearts()).isEqualTo(5);
        assertThat(guest.player().maxHearts()).isEqualTo(5);
    }

    @Test
    void rulesAreLockedAfterStart() {
        RoomService.PlayerContext host = h.createRoom("HOST", config(3));
        RoomService.PlayerContext guest = h.join(host, "GUEST");
        h.ready(guest, true);
        h.start(host);

        assertCode(() -> h.service.updateConfig(host.token(), config(5)), "NOT_IN_LOBBY");
    }

    @Test
    void guestCanLeaveTheLobby() {
        RoomService.PlayerContext host = h.createRoom("HOST", config(3));
        RoomService.PlayerContext guest = h.join(host, "GUEST");

        h.service.leave(guest.token());

        assertThat(h.room(host).size()).isEqualTo(1);
        assertCode(() -> h.service.requireContext(guest.token()), "INVALID_SESSION");
    }

    @Test
    void hostLeavingClosesTheWholeRoom() {
        RoomService.PlayerContext host = h.createRoom("HOST", config(3));
        h.join(host, "GUEST");

        h.service.leave(host.token());

        assertCode(() -> h.service.requireRoom(host.room().code()), "NOT_FOUND");
    }

    @Test
    void leavingDuringAMatchIsRejected() {
        RoomService.PlayerContext host = h.createRoom("HOST", config(3));
        RoomService.PlayerContext guest = h.join(host, "GUEST");
        h.ready(guest, true);
        h.start(host);

        assertCode(() -> h.service.leave(guest.token()), "MATCH_RUNNING");
    }

    @Test
    void closingTheRoomInvalidatesEveryToken() {
        RoomService.PlayerContext host = h.createRoom("HOST", config(3));
        RoomService.PlayerContext guest = h.join(host, "GUEST");

        h.close(host);

        assertCode(() -> h.service.requireContext(guest.token()), "INVALID_SESSION");
        assertCode(() -> h.service.requireRoom(host.room().code()), "NOT_FOUND");
    }

    @Test
    void roomsAreIsolatedFromEachOther() {
        RoomService.PlayerContext first = h.createRoom("HOST ONE", config(3));
        RoomService.PlayerContext second = h.createRoom("HOST TWO", config(3));

        h.join(first, "GUEST");

        assertThat(h.room(first).size()).isEqualTo(2);
        assertThat(h.room(second).size()).isEqualTo(1);
        assertThat(first.room().code()).isNotEqualTo(second.room().code());
    }

    @Test
    void snapshotsNeverCarrySessionTokens() throws Exception {
        RoomService.PlayerContext host = h.createRoom("HOST", config(3));
        RoomService.PlayerContext guest = h.join(host, "GUEST");

        String json = h.mapper.writeValueAsString(h.room(host).snapshot(1));

        assertThat(json).doesNotContain(host.token());
        assertThat(json).doesNotContain(guest.token());
    }

    @Test
    void curriculumStatsCountEveryModule() {
        var stats = h.service.curriculumStats();

        assertThat(stats.get("totalQuestions")).isEqualTo(12);
        assertThat((java.util.List<?>) stats.get("modules")).hasSize(7);
    }
}

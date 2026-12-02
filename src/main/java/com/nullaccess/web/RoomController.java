package com.nullaccess.web;

import com.nullaccess.config.ServerProperties;
import com.nullaccess.room.RoomService;
import com.nullaccess.transport.SnapshotFactory;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class RoomController {

    private final RoomService roomService;
    private final ServerProperties props;

    public RoomController(RoomService roomService, ServerProperties props) {
        this.roomService = roomService;
        this.props = props;
    }

    @PostMapping("/rooms")
    public ResponseEntity<Map<String, Object>> create(@RequestBody(required = false) CreateRoomRequest request,
                                                      HttpServletRequest http) {
        String name = request == null ? null : request.hostName();
        RoomService.PlayerContext ctx = roomService.createRoom(name,
                request == null ? null : request.config(), clientKey(http));
        return ResponseEntity.status(HttpStatus.CREATED).body(sessionBody(ctx));
    }

    @GetMapping("/rooms/{roomCode}")
    public SnapshotFactory.RoomSnapshot room(@PathVariable String roomCode) {
        return roomService.snapshot(roomCode);
    }

    @PostMapping("/rooms/{roomCode}/join")
    public Map<String, Object> join(@PathVariable String roomCode,
                                    @RequestBody JoinRoomRequest request,
                                    HttpServletRequest http) {
        RoomService.PlayerContext ctx = roomService.join(roomCode,
                request == null ? null : request.name(), clientKey(http));
        return sessionBody(ctx);
    }

    @PostMapping("/rooms/{roomCode}/start")
    public SnapshotFactory.RoomSnapshot start(@PathVariable String roomCode,
                                              @RequestHeader(name = "X-Session-Token", required = false) String token,
                                              HttpServletRequest http) {
        roomService.requireRoom(roomCode);
        roomService.start(tokenFrom(token, http));
        return roomService.snapshot(roomCode);
    }

    @PostMapping("/rooms/{roomCode}/rematch")
    public SnapshotFactory.RoomSnapshot rematch(@PathVariable String roomCode,
                                                @RequestHeader(name = "X-Session-Token", required = false) String token,
                                                HttpServletRequest http) {
        roomService.requireRoom(roomCode);
        roomService.rematch(tokenFrom(token, http));
        return roomService.snapshot(roomCode);
    }

    @DeleteMapping("/rooms/{roomCode}")
    public Map<String, Object> close(@PathVariable String roomCode,
                                     @RequestHeader(name = "X-Session-Token", required = false) String token,
                                     HttpServletRequest http) {
        roomService.requireRoom(roomCode);
        roomService.closeRoom(tokenFrom(token, http));
        return Map.of("closed", true, "roomCode", roomCode.toUpperCase());
    }

    @GetMapping("/curriculum")
    public Map<String, Object> curriculum() {
        return roomService.curriculumStats();
    }

    private Map<String, Object> sessionBody(RoomService.PlayerContext ctx) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("room", ctx.room().snapshot(props.protocolVersion()));
        body.put("playerId", ctx.player().id());
        body.put("token", ctx.token());
        body.put("wsPath", "/ws");
        return body;
    }

    private String tokenFrom(String headerToken, HttpServletRequest request) {
        if (headerToken != null && !headerToken.isBlank()) return headerToken;
        String auth = request.getHeader("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) return auth.substring(7);
        return null;
    }

    private String clientKey(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) return forwarded.split(",")[0].trim();
        return request.getRemoteAddr();
    }
}

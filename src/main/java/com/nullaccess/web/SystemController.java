package com.nullaccess.web;

import com.nullaccess.config.ServerProperties;
import com.nullaccess.question.QuestionRepository;
import com.nullaccess.room.RoomService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class SystemController {

    private final QuestionRepository repository;
    private final RoomService roomService;
    private final ServerProperties props;
    private final int port;
    private final Instant startedAt = Instant.now();

    public SystemController(QuestionRepository repository, RoomService roomService,
                            ServerProperties props, @Value("${server.port:8080}") int port) {
        this.repository = repository;
        this.roomService = roomService;
        this.props = props;
        this.port = port;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "ok");
        body.put("game", "NULL//ACCESS");
        body.put("version", "1.2.0");
        body.put("protocolVersion", props.protocolVersion());
        body.put("questions", repository.size());
        body.put("modules", repository.curriculum().modules().size());
        body.put("rooms", roomService.roomCount());
        body.put("uptimeSeconds", Instant.now().getEpochSecond() - startedAt.getEpochSecond());
        body.put("time", Instant.now().toString());
        body.put("mode", "LAN-only");
        return body;
    }

    @GetMapping("/lan-info")
    public Map<String, Object> lanInfo() {
        List<Map<String, String>> addresses = LanAddressService.addresses(port);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("port", port);
        body.put("mode", "LAN-only");
        body.put("addresses", addresses);
        body.put("primaryUrl", addresses.isEmpty() ? "http://localhost:" + port : addresses.get(0).get("url"));
        body.put("localUrl", "http://localhost:" + port);
        return body;
    }
}

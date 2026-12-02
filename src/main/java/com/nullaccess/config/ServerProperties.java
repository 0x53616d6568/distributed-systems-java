package com.nullaccess.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Runtime knobs for the LAN game. Values are intentionally conservative so a
 * classroom laptop can host several rooms without tuning.
 */
@ConfigurationProperties(prefix = "nullaccess")
public record ServerProperties(
        int protocolVersion,
        int reconnectGraceSeconds,
        long answerResolutionMillis,
        long countdownMillis,
        long turnTransitionMillis,
        int roomIdleMinutes,
        int maxRooms,
        int maxPlayers,
        int minPlayers
) {
    public ServerProperties {
        if (protocolVersion <= 0) protocolVersion = 1;
        if (reconnectGraceSeconds <= 0) reconnectGraceSeconds = 60;
        if (answerResolutionMillis <= 0) answerResolutionMillis = 3200;
        if (countdownMillis <= 0) countdownMillis = 2200;
        if (turnTransitionMillis <= 0) turnTransitionMillis = 1100;
        if (roomIdleMinutes <= 0) roomIdleMinutes = 45;
        if (maxRooms <= 0) maxRooms = 200;
        if (maxPlayers <= 1) maxPlayers = 6;
        if (minPlayers < 2) minPlayers = 2;
    }
}

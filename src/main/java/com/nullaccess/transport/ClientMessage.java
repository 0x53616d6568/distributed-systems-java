package com.nullaccess.transport;

import com.fasterxml.jackson.databind.JsonNode;
import com.nullaccess.game.GameConfig;

public record ClientMessage(
        String type,
        Integer protocolVersion,
        String token,
        String questionId,
        JsonNode answer,
        String clientRequestId,
        Boolean ready,
        GameConfig config
) {
}

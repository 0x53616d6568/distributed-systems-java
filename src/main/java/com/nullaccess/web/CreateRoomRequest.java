package com.nullaccess.web;

import com.nullaccess.game.GameConfig;

public record CreateRoomRequest(String hostName, GameConfig config) {
}

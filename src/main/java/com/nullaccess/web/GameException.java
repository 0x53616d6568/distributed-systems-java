package com.nullaccess.web;

import org.springframework.http.HttpStatus;

public class GameException extends RuntimeException {
    private final String code;
    private final HttpStatus status;

    public GameException(String code, String message, HttpStatus status) {
        super(message);
        this.code = code;
        this.status = status;
    }

    public static GameException badRequest(String code, String message) {
        return new GameException(code, message, HttpStatus.BAD_REQUEST);
    }

    public static GameException notFound(String message) {
        return new GameException("NOT_FOUND", message, HttpStatus.NOT_FOUND);
    }

    public static GameException forbidden(String code, String message) {
        return new GameException(code, message, HttpStatus.FORBIDDEN);
    }

    public static GameException conflict(String code, String message) {
        return new GameException(code, message, HttpStatus.CONFLICT);
    }

    public static GameException tooMany(String message) {
        return new GameException("RATE_LIMITED", message, HttpStatus.TOO_MANY_REQUESTS);
    }

    public String code() { return code; }
    public HttpStatus status() { return status; }
}

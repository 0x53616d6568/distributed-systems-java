package com.nullaccess.web;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(GameException.class)
    public ResponseEntity<Map<String, Object>> handleGame(GameException ex, HttpServletRequest request) {
        log.debug("API {} {} -> {}: {}", request.getMethod(), request.getRequestURI(), ex.code(), ex.getMessage());
        return ResponseEntity.status(ex.status()).body(Map.of(
                "error", Map.of("code", ex.code(), "message", ex.getMessage())
        ));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegal(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of(
                "error", Map.of("code", "INVALID_INPUT", "message", "Invalid request.")
        ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        log.error("Unhandled API error", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "error", Map.of("code", "INTERNAL", "message", "The server could not complete the request.")
        ));
    }
}

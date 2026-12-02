package com.nullaccess.transport;

public record ErrorPayload(String type, String code, String message) {
    public static ErrorPayload of(String code, String message) {
        return new ErrorPayload("ERROR", code, message);
    }
}

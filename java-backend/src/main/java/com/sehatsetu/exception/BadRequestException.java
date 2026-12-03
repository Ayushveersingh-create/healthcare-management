package com.sehatsetu.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when request parameters, payload fields, or domain state transitions are invalid (HTTP 400).
 */
public class BadRequestException extends ApiException {
    public BadRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}

package com.sehatsetu.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown on resource conflicts such as duplicate bookings or rate-limit lockouts.
 */
public class ConflictException extends ApiException {
    public ConflictException(HttpStatus status, String message) {
        super(status, message);
    }

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}

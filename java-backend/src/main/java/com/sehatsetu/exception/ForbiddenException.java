package com.sehatsetu.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an authenticated user lacks permission or ownership for the requested resource (HTTP 403).
 */
public class ForbiddenException extends ApiException {
    public ForbiddenException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }
}

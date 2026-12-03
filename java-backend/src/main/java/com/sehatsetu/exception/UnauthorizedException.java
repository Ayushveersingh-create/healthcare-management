package com.sehatsetu.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when authentication credentials or JWT tokens are missing, invalid, or expired (HTTP 401).
 */
public class UnauthorizedException extends ApiException {
    public UnauthorizedException(String message) {
        super(HttpStatus.UNAUTHORIZED, message);
    }
}

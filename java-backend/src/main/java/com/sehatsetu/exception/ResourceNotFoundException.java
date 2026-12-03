package com.sehatsetu.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a requested entity (user, doctor, appointment, medical record, reminder) does not exist (HTTP 404).
 */
public class ResourceNotFoundException extends ApiException {
    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }
}

package com.sehatsetu.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

/**
 * Standard error payload returned by GlobalExceptionHandler for all API failures.
 * Includes "detail" to preserve compatibility with frontend clients and API tests.
 */
public class ApiError {

    private final boolean success = false;
    private final int status;
    private final String error;
    private final String detail;
    private final String path;
    private final String timestamp;

    public ApiError(int status, String error, String detail, String path) {
        this.status = status;
        this.error = error;
        this.detail = detail;
        this.path = path;
        this.timestamp = Instant.now().toString();
    }

    @JsonProperty("success")
    public boolean isSuccess() {
        return success;
    }

    public int getStatus() {
        return status;
    }

    public String getError() {
        return error;
    }

    public String getDetail() {
        return detail;
    }

    public String getPath() {
        return path;
    }

    public String getTimestamp() {
        return timestamp;
    }
}

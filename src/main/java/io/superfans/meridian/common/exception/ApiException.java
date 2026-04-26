package io.superfans.meridian.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Base class for all domain exceptions.
 * Each exception carries its own HTTP status and error code,
 * so the GlobalExceptionHandler needs only one handler method for all of them.
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    protected ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
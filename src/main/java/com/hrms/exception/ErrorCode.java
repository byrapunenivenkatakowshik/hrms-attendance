package com.hrms.exception;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    WORKER_NOT_FOUND(HttpStatus.NOT_FOUND),
    SITE_NOT_FOUND(HttpStatus.NOT_FOUND),
    WORKER_INACTIVE(HttpStatus.BAD_REQUEST),
    SITE_INACTIVE(HttpStatus.BAD_REQUEST),
    DUPLICATE_CLOCK_IN(HttpStatus.CONFLICT),
    NOT_CLOCKED_IN(HttpStatus.BAD_REQUEST),
    CANNOT_SETTLE_CURRENT_MONTH(HttpStatus.BAD_REQUEST),
    NO_PENDING_ENTRIES(HttpStatus.NOT_FOUND),
    ALREADY_SETTLED(HttpStatus.CONFLICT),
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST),
    WORKER_PHONE_EXISTS(HttpStatus.CONFLICT);

    private final HttpStatus httpStatus;

    ErrorCode(HttpStatus httpStatus) {
        this.httpStatus = httpStatus;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }
}

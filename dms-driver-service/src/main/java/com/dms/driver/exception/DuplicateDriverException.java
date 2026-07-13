package com.dms.driver.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class DuplicateDriverException extends RuntimeException {
    public DuplicateDriverException(String message) { super(message); }
}

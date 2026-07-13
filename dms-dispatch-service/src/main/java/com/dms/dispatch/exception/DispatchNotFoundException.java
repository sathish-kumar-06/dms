package com.dms.dispatch.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class DispatchNotFoundException extends RuntimeException {
    public DispatchNotFoundException(String message) { super(message); }
}

package com.dms.oms.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
public class CallbackExhaustedException extends RuntimeException {
    public CallbackExhaustedException(String message) { super(message); }
}

package com.dms.store.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class DuplicateStoreException extends RuntimeException {
    public DuplicateStoreException(String message) { super(message); }
}

package com.dms.finance.exception;

public class FinanceNotFoundException extends RuntimeException {
    public FinanceNotFoundException(String msg) {
        super(msg);
    }
}

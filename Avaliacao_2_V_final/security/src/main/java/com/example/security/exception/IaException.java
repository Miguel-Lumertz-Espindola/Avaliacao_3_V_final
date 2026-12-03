package com.example.security.exception;
import lombok.Getter;
@Getter public class IaException extends RuntimeException {
    private final int status;
    public IaException(int status, String message) { super(message); this.status = status; }
}

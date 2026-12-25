package com.portfolio.rag.exception;

/** Thrown when an account is temporarily locked after repeated failed logins (HTTP 429). */
public class LoginLockedException extends RuntimeException {
    /** @param message safe, user facing message */
    public LoginLockedException(String message) {
        super(message);
    }
}

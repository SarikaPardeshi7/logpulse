package com.logpulse.processor.exception;

/** A message that can never be processed, so retrying is pointless. */
public class InvalidLogException extends RuntimeException {

    public InvalidLogException(String message) {
        super(message);
    }

    public InvalidLogException(String message, Throwable cause) {
        super(message, cause);
    }
}
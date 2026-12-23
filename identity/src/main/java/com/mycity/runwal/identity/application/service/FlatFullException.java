package com.mycity.runwal.identity.application.service;

/** The flat already has as many residents as it may have; one must be removed before another is accepted. */
public class FlatFullException extends RuntimeException {

    public FlatFullException(String message) {
        super(message);
    }
}

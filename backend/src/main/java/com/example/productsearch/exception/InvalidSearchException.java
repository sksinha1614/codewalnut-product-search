package com.example.productsearch.exception;

/** Thrown when a search value is not allowed. The user sees this message. */
public class InvalidSearchException extends RuntimeException {

    public InvalidSearchException(String message) {
        super(message);
    }
}

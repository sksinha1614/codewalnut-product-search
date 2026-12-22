package com.example.productsearch.exception;

/** The caller sent a search parameter that breaks the API contract. The message is safe to return. */
public class InvalidSearchException extends RuntimeException {

    public InvalidSearchException(String message) {
        super(message);
    }
}

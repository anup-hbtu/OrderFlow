package com.orderflow.order.exception;

public class InventoryConflictException extends RuntimeException {

    public InventoryConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
package com.orderflow.order.exception;

public class InventoryResourceNotFoundException extends RuntimeException {

    public InventoryResourceNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
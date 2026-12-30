
package com.orderflow.order.exception;

import java.util.UUID;

public class OrderCannotBeCancelledException extends RuntimeException {

    public OrderCannotBeCancelledException(UUID orderId, String status) {
        super("Order " + orderId
                + " cannot be cancelled because its current status is "
                + status);
    }
}


package com.orderflow.order.dto.request;

import java.util.UUID;

public record InventoryReservationRequest(
        UUID orderId,
        Long productId,
        Long quantity
) {
}


package com.orderflow.order.dto.response;

import java.time.OffsetDateTime;
import java.util.UUID;

public record InventoryReservationResponse(
        Long id,
        Long orderId,
        UUID orderUuid,
        Long productId,
        Long quantity,
        String status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}

package com.orderflow.order.dto.response;

import java.math.BigDecimal;

public record ProductResponse(
        Long id,
        String name,
        String description,
        BigDecimal price,
        String sku,
        Integer quantity,
        boolean active
) {
}

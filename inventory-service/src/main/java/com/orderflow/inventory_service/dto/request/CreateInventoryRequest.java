
package com.orderflow.inventory_service.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

public class CreateInventoryRequest {

    @NotNull(message = "Product ID is required")
    @Positive(message = "Product ID must be greater than zero")
    private Long productId;

    @NotNull(message = "Initial quantity is required")
    @PositiveOrZero(message = "Initial quantity cannot be negative")
    private Long initialQuantity;

    public CreateInventoryRequest() {
    }

    public CreateInventoryRequest(Long productId, Long initialQuantity) {
        this.productId = productId;
        this.initialQuantity = initialQuantity;
    }

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public Long getInitialQuantity() {
        return initialQuantity;
    }

    public void setInitialQuantity(Long initialQuantity) {
        this.initialQuantity = initialQuantity;
    }
}

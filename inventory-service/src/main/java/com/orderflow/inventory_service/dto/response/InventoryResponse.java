
package com.orderflow.inventory_service.dto.response;

import java.time.OffsetDateTime;

import com.orderflow.inventory_service.entity.Inventory;

public class InventoryResponse {

    private Long id;
    private Long productId;
    private Long onHandQuantity;
    private Long reservedQuantity;
    private Long availableQuantity;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public InventoryResponse() {
    }

    public InventoryResponse(
            Long id,
            Long productId,
            Long onHandQuantity,
            Long reservedQuantity,
            Long availableQuantity,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {

        this.id = id;
        this.productId = productId;
        this.onHandQuantity = onHandQuantity;
        this.reservedQuantity = reservedQuantity;
        this.availableQuantity = availableQuantity;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static InventoryResponse fromEntity(Inventory inventory) {
        return new InventoryResponse(
                inventory.getId(),
                inventory.getProductId(),
                inventory.getOnHandQuantity(),
                inventory.getReservedQuantity(),
                inventory.getAvailableQuantity(),
                inventory.getCreatedAt(),
                inventory.getUpdatedAt()
        );
    }

    public Long getId() {
        return id;
    }

    public Long getProductId() {
        return productId;
    }

    public Long getOnHandQuantity() {
        return onHandQuantity;
    }

    public Long getReservedQuantity() {
        return reservedQuantity;
    }

    public Long getAvailableQuantity() {
        return availableQuantity;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}

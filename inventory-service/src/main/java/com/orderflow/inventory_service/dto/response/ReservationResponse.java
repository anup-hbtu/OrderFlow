
package com.orderflow.inventory_service.dto.response;

import java.time.OffsetDateTime;

import com.orderflow.inventory_service.entity.InventoryReservation;
import com.orderflow.inventory_service.enums.ReservationStatus;

public class ReservationResponse {

    private Long id;
    private Long orderId;
    private Long productId;
    private Long quantity;
    private ReservationStatus status;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public ReservationResponse() {
    }

    public ReservationResponse(
            Long id,
            Long orderId,
            Long productId,
            Long quantity,
            ReservationStatus status,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {

        this.id = id;
        this.orderId = orderId;
        this.productId = productId;
        this.quantity = quantity;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static ReservationResponse fromEntity(
            InventoryReservation reservation) {

        return new ReservationResponse(
                reservation.getId(),
                reservation.getOrderId(),
                reservation.getProductId(),
                reservation.getQuantity(),
                reservation.getStatus(),
                reservation.getCreatedAt(),
                reservation.getUpdatedAt()
        );
    }

    public Long getId() {
        return id;
    }

    public Long getOrderId() {
        return orderId;
    }

    public Long getProductId() {
        return productId;
    }

    public Long getQuantity() {
        return quantity;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}

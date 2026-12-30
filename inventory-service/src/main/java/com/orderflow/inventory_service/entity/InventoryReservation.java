
package com.orderflow.inventory_service.entity;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.orderflow.inventory_service.enums.ReservationStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "inventory_reservations", schema = "inventory")
public class InventoryReservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Legacy numeric Order ID.
    // Existing historical reservations continue using this column.
    @Column(name = "order_id")
    private Long orderId;

    // New UUID-based Order ID from Order Service.
    @Column(name = "order_uuid")
    private UUID orderUuid;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "quantity", nullable = false)
    private Long quantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ReservationStatus status = ReservationStatus.RESERVED;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected InventoryReservation() {
        // Required by JPA
    }

    // Constructor for legacy numeric Order IDs.
    public InventoryReservation(Long orderId, Long productId, Long quantity) {
        this.orderId = orderId;
        this.productId = productId;
        this.quantity = quantity;
        this.status = ReservationStatus.RESERVED;
    }

    // Constructor for new UUID-based Order IDs.
    public InventoryReservation(UUID orderUuid, Long productId, Long quantity) {
        this.orderUuid = orderUuid;
        this.productId = productId;
        this.quantity = quantity;
        this.status = ReservationStatus.RESERVED;
    }

    public Long getId() {
        return id;
    }

    public Long getOrderId() {
        return orderId;
    }

    public UUID getOrderUuid() {
        return orderUuid;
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

    public void confirm() {

        if (this.status != ReservationStatus.RESERVED) {
            throw new IllegalStateException(
                "Only RESERVED reservations can be confirmed"
            );
        }

        this.status = ReservationStatus.CONFIRMED;
    }

    public void release() {

        if (this.status != ReservationStatus.RESERVED) {
            throw new IllegalStateException(
                "Only RESERVED reservations can be released"
            );
        }

        this.status = ReservationStatus.RELEASED;
    }
}

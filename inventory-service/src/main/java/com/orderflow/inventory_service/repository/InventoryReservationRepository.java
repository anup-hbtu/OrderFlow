
package com.orderflow.inventory_service.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.orderflow.inventory_service.entity.InventoryReservation;
import com.orderflow.inventory_service.enums.ReservationStatus;

import jakarta.persistence.LockModeType;

public interface InventoryReservationRepository
        extends JpaRepository<InventoryReservation, Long> {

    // --------------------------------------------------
    // Legacy numeric Order ID methods
    // --------------------------------------------------

    List<InventoryReservation> findByOrderId(Long orderId);

    List<InventoryReservation> findByOrderIdAndStatus(
            Long orderId,
            ReservationStatus status);

    Optional<InventoryReservation> findByOrderIdAndProductId(
            Long orderId,
            Long productId);

    // --------------------------------------------------
    // New UUID-based Order ID methods
    // --------------------------------------------------

    List<InventoryReservation> findByOrderUuid(UUID orderUuid);

    List<InventoryReservation> findByOrderUuidAndStatus(
            UUID orderUuid,
            ReservationStatus status);

    Optional<InventoryReservation> findByOrderUuidAndProductId(
            UUID orderUuid,
            Long productId);

    // --------------------------------------------------
    // Common query methods
    // --------------------------------------------------

    List<InventoryReservation> findByProductId(Long productId);

    List<InventoryReservation> findByStatus(ReservationStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM InventoryReservation r WHERE r.id = :id")
    Optional<InventoryReservation> findByIdForUpdate(
            @Param("id") Long id);

    // --------------------------------------------------
    // Legacy numeric reservation insertion
    // --------------------------------------------------

    @Modifying
    @Query(value = """
            INSERT INTO inventory.inventory_reservations
                (order_id, product_id, quantity)
            VALUES
                (:orderId, :productId, :quantity)
            ON CONFLICT (order_id, product_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(
            @Param("orderId") Long orderId,
            @Param("productId") Long productId,
            @Param("quantity") Long quantity);

    // --------------------------------------------------
    // New UUID-based reservation insertion
    // --------------------------------------------------

    @Modifying
    @Query(value = """
            INSERT INTO inventory.inventory_reservations
                (order_uuid, product_id, quantity)
            VALUES
                (:orderUuid, :productId, :quantity)
            ON CONFLICT (order_uuid, product_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsentByOrderUuid(
            @Param("orderUuid") UUID orderUuid,
            @Param("productId") Long productId,
            @Param("quantity") Long quantity);
}

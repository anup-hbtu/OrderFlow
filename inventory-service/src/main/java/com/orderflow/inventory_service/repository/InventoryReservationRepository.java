
package com.orderflow.inventory_service.repository;

import java.util.List;

import com.orderflow.inventory_service.entity.InventoryReservation;
import com.orderflow.inventory_service.enums.ReservationStatus;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryReservationRepository extends JpaRepository<InventoryReservation, Long> {

	List<InventoryReservation> findByOrderId(Long orderId);

	List<InventoryReservation> findByProductId(Long productId);

	List<InventoryReservation> findByStatus(ReservationStatus status);

	List<InventoryReservation> findByOrderIdAndStatus(Long orderId, ReservationStatus status);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT r FROM InventoryReservation r WHERE r.id = :id")
	Optional<InventoryReservation> findByIdForUpdate(@Param("id") Long id);

	@Modifying
	@Query(value = """
			INSERT INTO inventory.inventory_reservations
			    (order_id, product_id, quantity)
			VALUES
			    (:orderId, :productId, :quantity)
			ON CONFLICT (order_id, product_id) DO NOTHING
			""", nativeQuery = true)
	int insertIfAbsent(@Param("orderId") Long orderId, @Param("productId") Long productId,
			@Param("quantity") Long quantity);

	Optional<InventoryReservation> findByOrderIdAndProductId(Long orderId, Long productId);

}

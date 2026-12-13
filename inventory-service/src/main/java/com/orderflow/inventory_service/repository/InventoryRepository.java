
package com.orderflow.inventory_service.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.orderflow.inventory_service.entity.Inventory;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {

	Optional<Inventory> findByProductId(Long productId);

	boolean existsByProductId(Long productId);

	@Modifying
	@Query(value = """
			UPDATE inventory.inventory
			SET on_hand_quantity = on_hand_quantity + :quantity,
			    updated_at = CURRENT_TIMESTAMP
			WHERE product_id = :productId
			""", nativeQuery = true)
	int addStockAtomically(@Param("productId") Long productId, @Param("quantity") Long quantity);

	@Modifying
	@Query(value = """
			UPDATE inventory.inventory
			SET reserved_quantity = reserved_quantity + :quantity,
			    updated_at = CURRENT_TIMESTAMP
			WHERE product_id = :productId
			  AND on_hand_quantity - reserved_quantity >= :quantity
			""", nativeQuery = true)
	int reserveStockAtomically(@Param("productId") Long productId, @Param("quantity") Long quantity);

	@Modifying
	@Query(value = """
			UPDATE inventory.inventory
			SET on_hand_quantity = on_hand_quantity - :quantity,
			    reserved_quantity = reserved_quantity - :quantity,
			    updated_at = CURRENT_TIMESTAMP
			WHERE product_id = :productId
			  AND reserved_quantity >= :quantity
			  AND on_hand_quantity >= :quantity
			""", nativeQuery = true)
	int confirmReservedStockAtomically(@Param("productId") Long productId, @Param("quantity") Long quantity);

	@Modifying
	@Query(value = """
			UPDATE inventory.inventory
			SET reserved_quantity = reserved_quantity - :quantity,
			    updated_at = CURRENT_TIMESTAMP
			WHERE product_id = :productId
			  AND reserved_quantity >= :quantity
			""", nativeQuery = true)
	int releaseReservedStockAtomically(@Param("productId") Long productId, @Param("quantity") Long quantity);

}

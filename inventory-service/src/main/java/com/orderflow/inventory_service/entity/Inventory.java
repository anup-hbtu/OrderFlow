
package com.orderflow.inventory_service.entity;

import java.time.OffsetDateTime;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "inventory", schema = "inventory")
public class Inventory {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "product_id", nullable = false, unique = true)
	private Long productId;

	@Column(name = "on_hand_quantity", nullable = false)
	private Long onHandQuantity = 0L;

	@Column(name = "reserved_quantity", nullable = false)
	private Long reservedQuantity = 0L;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private OffsetDateTime createdAt;

	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	private OffsetDateTime updatedAt;

	protected Inventory() {
		// Required by JPA
	}

	public Inventory(Long productId, Long onHandQuantity) {
		this.productId = productId;
		this.onHandQuantity = onHandQuantity;
		this.reservedQuantity = 0L;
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

	public OffsetDateTime getCreatedAt() {
		return createdAt;
	}

	public OffsetDateTime getUpdatedAt() {
		return updatedAt;
	}

	public Long getAvailableQuantity() {
		return onHandQuantity - reservedQuantity;
	}

	public void addStock(Long quantity) {

		if (quantity == null || quantity <= 0) {
			throw new IllegalArgumentException("Stock quantity must be greater than zero");
		}

		this.onHandQuantity = Math.addExact(this.onHandQuantity, quantity);
	}

}

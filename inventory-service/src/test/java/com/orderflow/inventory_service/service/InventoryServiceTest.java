
package com.orderflow.inventory_service.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.orderflow.inventory_service.entity.Inventory;
import com.orderflow.inventory_service.entity.InventoryReservation;
import com.orderflow.inventory_service.enums.ReservationStatus;
import com.orderflow.inventory_service.exception.InsufficientStockException;
import com.orderflow.inventory_service.exception.ResourceNotFoundException;
import com.orderflow.inventory_service.repository.InventoryRepository;
import com.orderflow.inventory_service.repository.InventoryReservationRepository;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

	@Mock
	private InventoryRepository inventoryRepository;

	@Mock
	private InventoryReservationRepository reservationRepository;

	@InjectMocks
	private InventoryService inventoryService;

	// --------------------------------------------------
	// INVENTORY CREATION TESTS
	// --------------------------------------------------

	@Test
	void shouldCreateInventorySuccessfully() {

		Long productId = 101L;
		Long initialQuantity = 100L;

		when(inventoryRepository.existsByProductId(productId)).thenReturn(false);

		Inventory savedInventory = new Inventory(productId, initialQuantity);

		when(inventoryRepository.save(any(Inventory.class))).thenReturn(savedInventory);

		Inventory result = inventoryService.createInventory(productId, initialQuantity);

		assertThat(result.getProductId()).isEqualTo(productId);
		assertThat(result.getOnHandQuantity()).isEqualTo(100L);
		assertThat(result.getReservedQuantity()).isZero();
		assertThat(result.getAvailableQuantity()).isEqualTo(100L);

		verify(inventoryRepository).existsByProductId(productId);
		verify(inventoryRepository).save(any(Inventory.class));
	}

	@Test
	void shouldThrowExceptionWhenInventoryAlreadyExists() {

		Long productId = 101L;

		when(inventoryRepository.existsByProductId(productId)).thenReturn(true);

		assertThatThrownBy(() -> inventoryService.createInventory(productId, 100L))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("Inventory already exists");

		verify(inventoryRepository).existsByProductId(productId);
		verify(inventoryRepository, never()).save(any(Inventory.class));
	}

	@Test
	void shouldRejectNegativeInitialQuantity() {

		assertThatThrownBy(() -> inventoryService.createInventory(101L, -10L))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("Initial quantity cannot be null or negative");

		verifyNoInteractions(inventoryRepository);
	}

	// --------------------------------------------------
	// INVENTORY RETRIEVAL TESTS
	// --------------------------------------------------

	@Test
	void shouldRetrieveInventoryByProductId() {

		Long productId = 101L;

		Inventory inventory = new Inventory(productId, 100L);

		when(inventoryRepository.findByProductId(productId)).thenReturn(Optional.of(inventory));

		Inventory result = inventoryService.getInventoryByProductId(productId);

		assertThat(result.getProductId()).isEqualTo(productId);
		assertThat(result.getOnHandQuantity()).isEqualTo(100L);

		verify(inventoryRepository).findByProductId(productId);
	}

	@Test
	void shouldThrowExceptionWhenInventoryDoesNotExist() {

		Long productId = 999L;

		when(inventoryRepository.findByProductId(productId)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> inventoryService.getInventoryByProductId(productId))
				.isInstanceOf(ResourceNotFoundException.class).hasMessageContaining("Inventory not found");

		verify(inventoryRepository).findByProductId(productId);
	}

	// --------------------------------------------------
	// ATOMIC STOCK ADDITION TESTS
	// --------------------------------------------------

	@Test
	void shouldAddStockSuccessfully() {

		Long productId = 101L;
		Long quantity = 50L;

		when(inventoryRepository.addStockAtomically(productId, quantity)).thenReturn(1);

		Inventory updatedInventory = new Inventory(productId, 150L);

		when(inventoryRepository.findByProductId(productId)).thenReturn(Optional.of(updatedInventory));

		Inventory result = inventoryService.addStock(productId, quantity);

		assertThat(result.getProductId()).isEqualTo(productId);
		assertThat(result.getOnHandQuantity()).isEqualTo(150L);
		assertThat(result.getAvailableQuantity()).isEqualTo(150L);

		verify(inventoryRepository).addStockAtomically(productId, quantity);
		verify(inventoryRepository).findByProductId(productId);
	}

	@Test
	void shouldThrowExceptionWhenInventoryDoesNotExistDuringStockUpdate() {

		Long productId = 999L;
		Long quantity = 50L;

		when(inventoryRepository.addStockAtomically(productId, quantity)).thenReturn(0);

		assertThatThrownBy(() -> inventoryService.addStock(productId, quantity))
				.isInstanceOf(ResourceNotFoundException.class).hasMessageContaining("Inventory not found");

		verify(inventoryRepository).addStockAtomically(productId, quantity);
		verify(inventoryRepository, never()).findByProductId(anyLong());
	}

	@Test
	void shouldRejectZeroStockAddition() {

		assertThatThrownBy(() -> inventoryService.addStock(101L, 0L)).isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("Stock quantity must be greater than zero");

		verifyNoInteractions(inventoryRepository);
	}

	@Test
	void shouldRejectNegativeStockAddition() {

		assertThatThrownBy(() -> inventoryService.addStock(101L, -10L)).isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("Stock quantity must be greater than zero");

		verifyNoInteractions(inventoryRepository);
	}

	@Test
	void shouldRejectInvalidProductIdDuringStockUpdate() {

		assertThatThrownBy(() -> inventoryService.addStock(0L, 50L)).isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("Product ID must be a positive number");

		verifyNoInteractions(inventoryRepository);
	}

	// --------------------------------------------------
	// STOCK RESERVATION TESTS
	// --------------------------------------------------

	@Test
	void shouldReserveStockSuccessfully() {

	    Long orderId = 1001L;
	    Long productId = 101L;
	    Long quantity = 5L;

	    InventoryReservation reservation =
	            new InventoryReservation(orderId, productId, quantity);

	    when(reservationRepository.insertIfAbsent(
	            orderId, productId, quantity))
	            .thenReturn(1);

	    when(inventoryRepository.reserveStockAtomically(
	            productId, quantity))
	            .thenReturn(1);

	    when(reservationRepository.findByOrderIdAndProductId(
	            orderId, productId))
	            .thenReturn(Optional.of(reservation));

	    InventoryReservation result =
	            inventoryService.reserveStock(orderId, productId, quantity);

	    assertNotNull(result);
	    assertEquals(orderId, result.getOrderId());
	    assertEquals(productId, result.getProductId());
	    assertEquals(quantity, result.getQuantity());
	    assertEquals(ReservationStatus.RESERVED, result.getStatus());

	    verify(reservationRepository).insertIfAbsent(
	            orderId, productId, quantity);

	    verify(inventoryRepository).reserveStockAtomically(
	            productId, quantity);
	}
	@Test
	void shouldRejectReservationWhenStockIsInsufficient() {

	    Long orderId = 1001L;
	    Long productId = 101L;
	    Long quantity = 5L;

	    // Step 1: Allow a new reservation record to be inserted.
	    when(reservationRepository.insertIfAbsent(
	            orderId, productId, quantity))
	            .thenReturn(1);

	    // Step 2: Simulate insufficient stock.
	    when(inventoryRepository.reserveStockAtomically(
	            productId, quantity))
	            .thenReturn(0);

	    // Step 3: Confirm that inventory exists.
	    when(inventoryRepository.existsByProductId(productId))
	            .thenReturn(true);

	    // Step 4: Expect InsufficientStockException.
	    assertThatThrownBy(() ->
	            inventoryService.reserveStock(orderId, productId, quantity))
	            .isInstanceOf(InsufficientStockException.class)
	            .hasMessageContaining("Insufficient stock");

	    // Step 5: Verify that both database operations were attempted.
	    verify(reservationRepository).insertIfAbsent(
	            orderId, productId, quantity);

	    verify(inventoryRepository).reserveStockAtomically(
	            productId, quantity);

	    verify(inventoryRepository).existsByProductId(productId);

	    // No existing reservation lookup should happen.
	    verify(reservationRepository, never())
	            .findByOrderIdAndProductId(orderId, productId);
	}

	@Test
	void shouldRejectReservationWithInvalidOrderId() {

		assertThatThrownBy(() -> inventoryService.reserveStock(0L, 101L, 10L))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("Order ID must be a positive number");

		verifyNoInteractions(inventoryRepository, reservationRepository);
	}

	@Test
	void shouldRejectReservationWithInvalidProductId() {

		assertThatThrownBy(() -> inventoryService.reserveStock(1001L, 0L, 10L))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("Product ID must be a positive number");

		verifyNoInteractions(inventoryRepository, reservationRepository);
	}

	@Test
	void shouldRejectReservationWithInvalidQuantity() {

		assertThatThrownBy(() -> inventoryService.reserveStock(1001L, 101L, 0L))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("Reservation quantity must be greater than zero");

		verifyNoInteractions(inventoryRepository, reservationRepository);
	}

	// --------------------------------------------------
	// RESERVATION CONFIRMATION TESTS
	// --------------------------------------------------

	@Test
	void shouldConfirmReservationSuccessfully() {

		InventoryReservation reservation = new InventoryReservation(1001L, 101L, 10L);

		when(reservationRepository.findByIdForUpdate(501L)).thenReturn(Optional.of(reservation));

		when(inventoryRepository.confirmReservedStockAtomically(101L, 10L)).thenReturn(1);

		InventoryReservation result = inventoryService.confirmReservation(501L);

		assertThat(result.getStatus()).isEqualTo(ReservationStatus.CONFIRMED);

		verify(reservationRepository).findByIdForUpdate(501L);
		verify(inventoryRepository).confirmReservedStockAtomically(101L, 10L);
	}

	@Test
	void shouldThrowExceptionWhenReservationDoesNotExist() {

		when(reservationRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> inventoryService.confirmReservation(999L))
				.isInstanceOf(ResourceNotFoundException.class).hasMessageContaining("Reservation not found");

		verifyNoInteractions(inventoryRepository);
	}

	@Test
	void shouldRejectAlreadyConfirmedReservation() {

		InventoryReservation reservation = new InventoryReservation(1001L, 101L, 10L);

		reservation.confirm();

		when(reservationRepository.findByIdForUpdate(501L)).thenReturn(Optional.of(reservation));

		assertThatThrownBy(() -> inventoryService.confirmReservation(501L)).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("Only RESERVED");

		verifyNoInteractions(inventoryRepository);
	}

	@Test
	void shouldRejectReleasedReservationConfirmation() {

		InventoryReservation reservation = new InventoryReservation(1001L, 101L, 10L);

		reservation.release();

		when(reservationRepository.findByIdForUpdate(501L)).thenReturn(Optional.of(reservation));

		assertThatThrownBy(() -> inventoryService.confirmReservation(501L)).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("Only RESERVED");

		verifyNoInteractions(inventoryRepository);
	}

	@Test
	void shouldRejectConfirmationWhenStockUpdateFails() {

		InventoryReservation reservation = new InventoryReservation(1001L, 101L, 10L);

		when(reservationRepository.findByIdForUpdate(501L)).thenReturn(Optional.of(reservation));

		when(inventoryRepository.confirmReservedStockAtomically(101L, 10L)).thenReturn(0);

		assertThatThrownBy(() -> inventoryService.confirmReservation(501L)).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("Unable to confirm");

		assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.RESERVED);
	}

	// --------------------------------------------------
	// RESERVATION RELEASE TESTS
	// --------------------------------------------------

	@Test
	void shouldReleaseReservationSuccessfully() {

		InventoryReservation reservation = new InventoryReservation(1001L, 101L, 10L);

		when(reservationRepository.findByIdForUpdate(501L)).thenReturn(Optional.of(reservation));

		when(inventoryRepository.releaseReservedStockAtomically(101L, 10L)).thenReturn(1);

		InventoryReservation result = inventoryService.releaseReservation(501L);

		assertThat(result.getStatus()).isEqualTo(ReservationStatus.RELEASED);

		verify(reservationRepository).findByIdForUpdate(501L);
		verify(inventoryRepository).releaseReservedStockAtomically(101L, 10L);
	}

	@Test
	void shouldThrowExceptionWhenReleasingNonexistentReservation() {

		when(reservationRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> inventoryService.releaseReservation(999L))
				.isInstanceOf(ResourceNotFoundException.class).hasMessageContaining("Reservation not found");

		verifyNoInteractions(inventoryRepository);
	}

	@Test
	void shouldRejectReleasingAlreadyConfirmedReservation() {

		InventoryReservation reservation = new InventoryReservation(1001L, 101L, 10L);

		reservation.confirm();

		when(reservationRepository.findByIdForUpdate(501L)).thenReturn(Optional.of(reservation));

		assertThatThrownBy(() -> inventoryService.releaseReservation(501L)).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("Only RESERVED");

		verifyNoInteractions(inventoryRepository);
	}

	@Test
	void shouldRejectReleasingAlreadyReleasedReservation() {

		InventoryReservation reservation = new InventoryReservation(1001L, 101L, 10L);

		reservation.release();

		when(reservationRepository.findByIdForUpdate(501L)).thenReturn(Optional.of(reservation));

		assertThatThrownBy(() -> inventoryService.releaseReservation(501L)).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("Only RESERVED");

		verifyNoInteractions(inventoryRepository);
	}

	@Test
	void shouldRejectReleaseWhenStockUpdateFails() {

		InventoryReservation reservation = new InventoryReservation(1001L, 101L, 10L);

		when(reservationRepository.findByIdForUpdate(501L)).thenReturn(Optional.of(reservation));

		when(inventoryRepository.releaseReservedStockAtomically(101L, 10L)).thenReturn(0);

		assertThatThrownBy(() -> inventoryService.releaseReservation(501L)).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("Unable to release");

		assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.RESERVED);
	}
}

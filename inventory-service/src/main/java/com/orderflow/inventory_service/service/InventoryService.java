
package com.orderflow.inventory_service.service;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.orderflow.inventory_service.entity.Inventory;
import com.orderflow.inventory_service.entity.InventoryReservation;
import com.orderflow.inventory_service.enums.ReservationStatus;
import com.orderflow.inventory_service.exception.InsufficientStockException;
import com.orderflow.inventory_service.exception.ResourceNotFoundException;
import com.orderflow.inventory_service.repository.InventoryRepository;
import com.orderflow.inventory_service.repository.InventoryReservationRepository;

@Service
public class InventoryService {

    private static final Logger log =
            LoggerFactory.getLogger(InventoryService.class);

    private final InventoryRepository inventoryRepository;
    private final InventoryReservationRepository reservationRepository;

    public InventoryService(
            InventoryRepository inventoryRepository,
            InventoryReservationRepository reservationRepository) {

        this.inventoryRepository = inventoryRepository;
        this.reservationRepository = reservationRepository;
    }

    // ---------------------------------------------------------
    // CREATE INVENTORY
    // ---------------------------------------------------------

    @Transactional
    public Inventory createInventory(Long productId, Long initialQuantity) {

        validatePositive(productId, "Product ID");

        if (initialQuantity == null || initialQuantity < 0) {
            throw new IllegalArgumentException(
                    "Initial quantity cannot be null or negative");
        }

        log.info(
                "Creating inventory. productId={}, initialQuantity={}",
                productId,
                initialQuantity
        );

        if (inventoryRepository.existsByProductId(productId)) {

            log.warn(
                    "Inventory already exists. productId={}",
                    productId
            );

            throw new IllegalStateException(
                    "Inventory already exists for product ID: " + productId
            );
        }

        Inventory inventory = new Inventory(productId, initialQuantity);

        Inventory savedInventory = inventoryRepository.save(inventory);

        log.info(
                "Inventory created successfully. inventoryId={}, productId={}, onHandQuantity={}",
                savedInventory.getId(),
                savedInventory.getProductId(),
                savedInventory.getOnHandQuantity()
        );

        return savedInventory;
    }

    // ---------------------------------------------------------
    // GET INVENTORY
    // ---------------------------------------------------------

    @Transactional(readOnly = true)
    public Inventory getInventoryByProductId(Long productId) {

        validatePositive(productId, "Product ID");

        log.debug(
                "Fetching inventory. productId={}",
                productId
        );

        Inventory inventory = inventoryRepository
                .findByProductId(productId)
                .orElseThrow(() -> {

                    log.warn(
                            "Inventory not found. productId={}",
                            productId
                    );

                    return new ResourceNotFoundException(
                            "Inventory not found for product ID: " + productId
                    );
                });

        log.debug(
                "Inventory retrieved. productId={}, onHand={}, reserved={}, available={}",
                productId,
                inventory.getOnHandQuantity(),
                inventory.getReservedQuantity(),
                inventory.getAvailableQuantity()
        );

        return inventory;
    }

    // ---------------------------------------------------------
    // ADD STOCK
    // ---------------------------------------------------------

    @Transactional
    public Inventory addStock(Long productId, Long quantity) {

        validatePositive(productId, "Product ID");

        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException(
                    "Stock quantity must be greater than zero");
        }

        log.info(
                "Adding stock. productId={}, quantity={}",
                productId,
                quantity
        );

        int updatedRows =
                inventoryRepository.addStockAtomically(productId, quantity);

        if (updatedRows == 0) {

            log.warn(
                    "Cannot add stock. Inventory not found. productId={}",
                    productId
            );

            throw new ResourceNotFoundException(
                    "Inventory not found for product ID: " + productId
            );
        }

        Inventory updatedInventory = inventoryRepository
                .findByProductId(productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Inventory not found for product ID: " + productId
                ));

        log.info(
                "Stock added successfully. productId={}, addedQuantity={}, onHandQuantity={}, availableQuantity={}",
                productId,
                quantity,
                updatedInventory.getOnHandQuantity(),
                updatedInventory.getAvailableQuantity()
        );

        return updatedInventory;
    }

    // ---------------------------------------------------------
    // RESERVE STOCK - LEGACY NUMERIC ORDER ID
    // ---------------------------------------------------------

    @Transactional
    public InventoryReservation reserveStock(
            Long orderId,
            Long productId,
            Long quantity) {

        validatePositive(orderId, "Order ID");
        validatePositive(productId, "Product ID");
        validateReservationQuantity(quantity);

        log.info(
                "Legacy reservation requested. orderId={}, productId={}, quantity={}",
                orderId,
                productId,
                quantity
        );

        // Insert only when this order-product pair does not exist.
        int insertedRows = reservationRepository.insertIfAbsent(
                orderId,
                productId,
                quantity
        );

        // -----------------------------------------------------
        // IDEMPOTENT RETRY
        // -----------------------------------------------------

        if (insertedRows == 0) {

            InventoryReservation existingReservation =
                    reservationRepository
                            .findByOrderIdAndProductId(orderId, productId)
                            .orElseThrow(() -> new IllegalStateException(
                                    "Reservation conflict occurred but existing reservation was not found"
                            ));

            if (!existingReservation.getQuantity().equals(quantity)) {

                log.warn(
                        "Legacy reservation retry conflict. orderId={}, productId={}, existingQuantity={}, requestedQuantity={}",
                        orderId,
                        productId,
                        existingReservation.getQuantity(),
                        quantity
                );

                throw new IllegalStateException(
                        "Reservation already exists with a different quantity"
                );
            }

            log.info(
                    "Legacy idempotent retry. Returning existing reservation. reservationId={}, orderId={}, productId={}, status={}",
                    existingReservation.getId(),
                    orderId,
                    productId,
                    existingReservation.getStatus()
            );

            return existingReservation;
        }

        // -----------------------------------------------------
        // ATOMIC STOCK RESERVATION
        // -----------------------------------------------------

        reserveAvailableStock(orderId.toString(), productId, quantity);

        InventoryReservation reservation =
                reservationRepository
                        .findByOrderIdAndProductId(orderId, productId)
                        .orElseThrow(() -> new IllegalStateException(
                                "Reservation was inserted but could not be retrieved"
                        ));

        log.info(
                "Legacy stock reserved successfully. reservationId={}, orderId={}, productId={}, quantity={}, status={}",
                reservation.getId(),
                reservation.getOrderId(),
                reservation.getProductId(),
                reservation.getQuantity(),
                reservation.getStatus()
        );

        return reservation;
    }

    // ---------------------------------------------------------
    // RESERVE STOCK - NEW UUID ORDER ID
    // ---------------------------------------------------------

    @Transactional
    public InventoryReservation reserveStock(
            UUID orderUuid,
            Long productId,
            Long quantity) {

        if (orderUuid == null) {
            throw new IllegalArgumentException("Order ID is required");
        }

        validatePositive(productId, "Product ID");
        validateReservationQuantity(quantity);

        log.info(
                "UUID reservation requested. orderUuid={}, productId={}, quantity={}",
                orderUuid,
                productId,
                quantity
        );

        // Insert only when this UUID-order/product pair does not exist.
        int insertedRows = reservationRepository.insertIfAbsentByOrderUuid(
                orderUuid,
                productId,
                quantity
        );

        // -----------------------------------------------------
        // IDEMPOTENT RETRY
        // -----------------------------------------------------

        if (insertedRows == 0) {

            InventoryReservation existingReservation =
                    reservationRepository
                            .findByOrderUuidAndProductId(orderUuid, productId)
                            .orElseThrow(() -> new IllegalStateException(
                                    "UUID reservation conflict occurred but existing reservation was not found"
                            ));

            if (!existingReservation.getQuantity().equals(quantity)) {

                log.warn(
                        "UUID reservation retry conflict. orderUuid={}, productId={}, existingQuantity={}, requestedQuantity={}",
                        orderUuid,
                        productId,
                        existingReservation.getQuantity(),
                        quantity
                );

                throw new IllegalStateException(
                        "Reservation already exists with a different quantity"
                );
            }

            log.info(
                    "UUID idempotent retry. Returning existing reservation. reservationId={}, orderUuid={}, productId={}, status={}",
                    existingReservation.getId(),
                    orderUuid,
                    productId,
                    existingReservation.getStatus()
            );

            return existingReservation;
        }

        // -----------------------------------------------------
        // ATOMIC STOCK RESERVATION
        // -----------------------------------------------------

        reserveAvailableStock(orderUuid.toString(), productId, quantity);

        InventoryReservation reservation =
                reservationRepository
                        .findByOrderUuidAndProductId(orderUuid, productId)
                        .orElseThrow(() -> new IllegalStateException(
                                "UUID reservation was inserted but could not be retrieved"
                        ));

        log.info(
                "UUID stock reserved successfully. reservationId={}, orderUuid={}, productId={}, quantity={}, status={}",
                reservation.getId(),
                reservation.getOrderUuid(),
                reservation.getProductId(),
                reservation.getQuantity(),
                reservation.getStatus()
        );

        return reservation;
    }

    // ---------------------------------------------------------
    // COMMON ATOMIC STOCK RESERVATION
    // ---------------------------------------------------------

    private void reserveAvailableStock(
            String orderReference,
            Long productId,
            Long quantity) {

        int updatedRows =
                inventoryRepository.reserveStockAtomically(productId, quantity);

        if (updatedRows == 0) {

            boolean inventoryExists =
                    inventoryRepository.existsByProductId(productId);

            if (!inventoryExists) {

                log.warn(
                        "Reservation failed. Inventory not found. orderReference={}, productId={}",
                        orderReference,
                        productId
                );

                throw new ResourceNotFoundException(
                        "Inventory not found for product ID: " + productId
                );
            }

            log.warn(
                    "Reservation rejected due to insufficient stock. orderReference={}, productId={}, requestedQuantity={}",
                    orderReference,
                    productId,
                    quantity
            );

            throw new InsufficientStockException(
                    "Insufficient stock for product ID: " + productId
            );
        }
    }

    // ---------------------------------------------------------
    // CONFIRM RESERVATION
    // ---------------------------------------------------------

    @Transactional
    public InventoryReservation confirmReservation(Long reservationId) {

        validatePositive(reservationId, "Reservation ID");

        log.info(
                "Confirming reservation. reservationId={}",
                reservationId
        );

        InventoryReservation reservation =
                reservationRepository
                        .findByIdForUpdate(reservationId)
                        .orElseThrow(() -> {

                            log.warn(
                                    "Reservation not found for confirmation. reservationId={}",
                                    reservationId
                            );

                            return new ResourceNotFoundException(
                                    "Reservation not found with ID: " + reservationId
                            );
                        });

        if (reservation.getStatus() != ReservationStatus.RESERVED) {

            log.warn(
                    "Reservation cannot be confirmed. reservationId={}, currentStatus={}",
                    reservationId,
                    reservation.getStatus()
            );

            throw new IllegalStateException(
                    "Only RESERVED reservations can be confirmed"
            );
        }

        int updatedRows =
                inventoryRepository.confirmReservedStockAtomically(
                        reservation.getProductId(),
                        reservation.getQuantity()
                );

        if (updatedRows == 0) {

            log.error(
                    "Stock confirmation failed. reservationId={}, productId={}, quantity={}",
                    reservationId,
                    reservation.getProductId(),
                    reservation.getQuantity()
            );

            throw new IllegalStateException(
                    "Unable to confirm reserved stock"
            );
        }

        reservation.confirm();

        log.info(
                "Reservation confirmed successfully. reservationId={}, legacyOrderId={}, orderUuid={}, productId={}, quantity={}",
                reservation.getId(),
                reservation.getOrderId(),
                reservation.getOrderUuid(),
                reservation.getProductId(),
                reservation.getQuantity()
        );

        return reservation;
    }

    // ---------------------------------------------------------
    // RELEASE RESERVATION
    // ---------------------------------------------------------

    @Transactional
    public InventoryReservation releaseReservation(Long reservationId) {

        validatePositive(reservationId, "Reservation ID");

        log.info(
                "Releasing reservation. reservationId={}",
                reservationId
        );

        InventoryReservation reservation =
                reservationRepository
                        .findByIdForUpdate(reservationId)
                        .orElseThrow(() -> {

                            log.warn(
                                    "Reservation not found for release. reservationId={}",
                                    reservationId
                            );

                            return new ResourceNotFoundException(
                                    "Reservation not found with ID: " + reservationId
                            );
                        });

        if (reservation.getStatus() != ReservationStatus.RESERVED) {

            log.warn(
                    "Reservation cannot be released. reservationId={}, currentStatus={}",
                    reservationId,
                    reservation.getStatus()
            );

            throw new IllegalStateException(
                    "Only RESERVED reservations can be released"
            );
        }

        int updatedRows =
                inventoryRepository.releaseReservedStockAtomically(
                        reservation.getProductId(),
                        reservation.getQuantity()
                );

        if (updatedRows == 0) {

            log.error(
                    "Stock release failed. reservationId={}, productId={}, quantity={}",
                    reservationId,
                    reservation.getProductId(),
                    reservation.getQuantity()
            );

            throw new IllegalStateException(
                    "Unable to release reserved stock"
            );
        }

        reservation.release();

        log.info(
                "Reservation released successfully. reservationId={}, legacyOrderId={}, orderUuid={}, productId={}, quantity={}",
                reservation.getId(),
                reservation.getOrderId(),
                reservation.getOrderUuid(),
                reservation.getProductId(),
                reservation.getQuantity()
        );

        return reservation;
    }

    // ---------------------------------------------------------
    // VALIDATION HELPERS
    // ---------------------------------------------------------

    private void validatePositive(Long value, String fieldName) {

        if (value == null || value <= 0) {
            throw new IllegalArgumentException(
                    fieldName + " must be a positive number"
            );
        }
    }

    private void validateReservationQuantity(Long quantity) {

        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException(
                    "Reservation quantity must be greater than zero"
            );
        }
    }
}

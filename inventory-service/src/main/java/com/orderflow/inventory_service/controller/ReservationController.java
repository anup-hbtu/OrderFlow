
package com.orderflow.inventory_service.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.orderflow.inventory_service.dto.request.CreateReservationRequest;
import com.orderflow.inventory_service.dto.response.ReservationResponse;
import com.orderflow.inventory_service.entity.InventoryReservation;
import com.orderflow.inventory_service.service.InventoryService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/inventory/reservations")
public class ReservationController {

    private final InventoryService inventoryService;

    public ReservationController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    // ---------------------------------------------------------
    // RESERVE STOCK
    // ---------------------------------------------------------

    @PostMapping
    public ResponseEntity<ReservationResponse> reserveStock(
            @Valid @RequestBody CreateReservationRequest request) {

        InventoryReservation reservation =
                inventoryService.reserveStock(
                        request.getOrderId(),
                        request.getProductId(),
                        request.getQuantity()
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ReservationResponse.fromEntity(reservation));
    }

    // ---------------------------------------------------------
    // CONFIRM RESERVATION
    // ---------------------------------------------------------

    @PostMapping("/{reservationId}/confirm")
    public ResponseEntity<ReservationResponse> confirmReservation(
            @PathVariable("reservationId") Long reservationId) {

        InventoryReservation reservation =
                inventoryService.confirmReservation(reservationId);

        return ResponseEntity.ok(
                ReservationResponse.fromEntity(reservation)
        );
    }

    // ---------------------------------------------------------
    // RELEASE RESERVATION
    // ---------------------------------------------------------

    @PostMapping("/{reservationId}/release")
    public ResponseEntity<ReservationResponse> releaseReservation(
            @PathVariable("reservationId") Long reservationId) {

        InventoryReservation reservation =
                inventoryService.releaseReservation(reservationId);

        return ResponseEntity.ok(
                ReservationResponse.fromEntity(reservation)
        );
    }
}


package com.orderflow.inventory_service.controller;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.orderflow.inventory_service.entity.InventoryReservation;
import com.orderflow.inventory_service.exception.ResourceNotFoundException;
import com.orderflow.inventory_service.exception.InsufficientStockException;
import com.orderflow.inventory_service.service.InventoryService;

@WebMvcTest(controllers = ReservationController.class)
class ReservationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InventoryService inventoryService;

    private static final UUID ORDER_UUID =
            UUID.fromString("01c2614d-92d8-4d9e-ae28-cd674a65b914");

    // --------------------------------------------------
    // 1. CREATE RESERVATION SUCCESSFULLY
    // --------------------------------------------------

    @Test
    void shouldCreateReservationSuccessfully() throws Exception {

        InventoryReservation reservation =
                new InventoryReservation(ORDER_UUID, 101L, 10L);

        when(inventoryService.reserveStock(ORDER_UUID, 101L, 10L))
                .thenReturn(reservation);

        mockMvc.perform(post("/api/inventory/reservations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "orderId": "01c2614d-92d8-4d9e-ae28-cd674a65b914",
                            "productId": 101,
                            "quantity": 10
                        }
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").isEmpty())
                .andExpect(jsonPath("$.orderUuid").value(ORDER_UUID.toString()))
                .andExpect(jsonPath("$.productId").value(101))
                .andExpect(jsonPath("$.quantity").value(10))
                .andExpect(jsonPath("$.status").value("RESERVED"));

        verify(inventoryService).reserveStock(ORDER_UUID, 101L, 10L);
    }

    // --------------------------------------------------
    // 2. CONFIRM RESERVATION SUCCESSFULLY
    // --------------------------------------------------

    @Test
    void shouldConfirmReservationSuccessfully() throws Exception {

        // Legacy reservation is deliberately retained in this test.
        InventoryReservation reservation =
                new InventoryReservation(1001L, 101L, 10L);

        reservation.confirm();

        when(inventoryService.confirmReservation(501L))
                .thenReturn(reservation);

        mockMvc.perform(post("/api/inventory/reservations/501/confirm"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isEmpty())
                .andExpect(jsonPath("$.orderId").value(1001))
                .andExpect(jsonPath("$.orderUuid").isEmpty())
                .andExpect(jsonPath("$.productId").value(101))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.quantity").value(10));

        verify(inventoryService).confirmReservation(501L);
    }

    // --------------------------------------------------
    // 3. RELEASE RESERVATION SUCCESSFULLY
    // --------------------------------------------------

    @Test
    void shouldReleaseReservationSuccessfully() throws Exception {

        InventoryReservation reservation =
                new InventoryReservation(ORDER_UUID, 101L, 10L);

        reservation.release();

        when(inventoryService.releaseReservation(501L))
                .thenReturn(reservation);

        mockMvc.perform(post("/api/inventory/reservations/501/release"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderUuid").value(ORDER_UUID.toString()))
                .andExpect(jsonPath("$.status").value("RELEASED"))
                .andExpect(jsonPath("$.quantity").value(10));

        verify(inventoryService).releaseReservation(501L);
    }

    // --------------------------------------------------
    // 4. RESERVATION NOT FOUND
    // --------------------------------------------------

    @Test
    void shouldReturn404WhenReservationDoesNotExist() throws Exception {

        when(inventoryService.confirmReservation(999L))
                .thenThrow(new ResourceNotFoundException(
                        "Reservation not found: 999"));

        mockMvc.perform(post("/api/inventory/reservations/999/confirm"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message")
                        .value("Reservation not found: 999"));

        verify(inventoryService).confirmReservation(999L);
    }

    // --------------------------------------------------
    // 5. INSUFFICIENT STOCK
    // --------------------------------------------------

    @Test
    void shouldReturn409WhenStockIsInsufficient() throws Exception {

        when(inventoryService.reserveStock(ORDER_UUID, 101L, 100L))
                .thenThrow(new InsufficientStockException(
                        "Insufficient stock for product ID: 101"));

        mockMvc.perform(post("/api/inventory/reservations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "orderId": "01c2614d-92d8-4d9e-ae28-cd674a65b914",
                            "productId": 101,
                            "quantity": 100
                        }
                        """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("Insufficient stock for product ID: 101"));

        verify(inventoryService).reserveStock(ORDER_UUID, 101L, 100L);
    }

    // --------------------------------------------------
    // 6. RESERVATION QUANTITY VALIDATION
    // --------------------------------------------------

    @Test
    void shouldReturn400WhenReservationQuantityIsInvalid()
            throws Exception {

        mockMvc.perform(post("/api/inventory/reservations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "orderId": "01c2614d-92d8-4d9e-ae28-cd674a65b914",
                            "productId": 101,
                            "quantity": 0
                        }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message")
                        .value("quantity: Quantity must be greater than zero"));

        verifyNoInteractions(inventoryService);
    }

    // --------------------------------------------------
    // 7. MALFORMED JSON
    // --------------------------------------------------

    @Test
    void shouldReturn400WhenRequestBodyContainsMalformedJson()
            throws Exception {

        mockMvc.perform(post("/api/inventory/reservations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "orderId": "01c2614d-92d8-4d9e-ae28-cd674a65b914",
                            "productId": 101,
                            "quantity":
                        }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message")
                        .value("Malformed or unreadable request body"))
                .andExpect(jsonPath("$.path")
                        .value("/api/inventory/reservations"));

        verifyNoInteractions(inventoryService);
    }

    // --------------------------------------------------
    // 8. CONFIRM ALREADY CONFIRMED RESERVATION
    // --------------------------------------------------

    @Test
    void shouldReturn409WhenConfirmingAlreadyConfirmedReservation()
            throws Exception {

        when(inventoryService.confirmReservation(501L))
                .thenThrow(new IllegalStateException(
                        "Only RESERVED reservations can be confirmed"));

        mockMvc.perform(post("/api/inventory/reservations/501/confirm"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message")
                        .value("Only RESERVED reservations can be confirmed"));

        verify(inventoryService).confirmReservation(501L);
    }

    // --------------------------------------------------
    // 9. RELEASE ALREADY RELEASED RESERVATION
    // --------------------------------------------------

    @Test
    void shouldReturn409WhenReleasingAlreadyReleasedReservation()
            throws Exception {

        when(inventoryService.releaseReservation(501L))
                .thenThrow(new IllegalStateException(
                        "Only RESERVED reservations can be released"));

        mockMvc.perform(post("/api/inventory/reservations/501/release"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message")
                        .value("Only RESERVED reservations can be released"));

        verify(inventoryService).releaseReservation(501L);
    }

    // --------------------------------------------------
    // 10. INVALID RESERVATION ID
    // --------------------------------------------------

    @Test
    void shouldReturn400WhenReservationIdIsInvalid()
            throws Exception {

        when(inventoryService.confirmReservation(-1L))
                .thenThrow(new IllegalArgumentException(
                        "Reservation ID must be a positive number"));

        mockMvc.perform(post("/api/inventory/reservations/-1/confirm"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message")
                        .value("Reservation ID must be a positive number"));

        verify(inventoryService).confirmReservation(-1L);
    }
}

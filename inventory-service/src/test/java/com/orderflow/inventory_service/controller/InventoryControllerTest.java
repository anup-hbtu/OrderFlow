
package com.orderflow.inventory_service.controller;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.orderflow.inventory_service.entity.Inventory;
import com.orderflow.inventory_service.exception.ResourceNotFoundException;
import com.orderflow.inventory_service.service.InventoryService;

@WebMvcTest(controllers = InventoryController.class)
class InventoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InventoryService inventoryService;


    // --------------------------------------------------
    // 1. CREATE INVENTORY SUCCESSFULLY
    // --------------------------------------------------

    @Test
    void shouldCreateInventorySuccessfully() throws Exception {

        Inventory inventory = new Inventory(101L, 100L);

        when(inventoryService.createInventory(101L, 100L))
                .thenReturn(inventory);

        mockMvc.perform(post("/api/inventory")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "productId": 101,
                            "initialQuantity": 100
                        }
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productId").value(101))
                .andExpect(jsonPath("$.onHandQuantity").value(100))
                .andExpect(jsonPath("$.reservedQuantity").value(0))
                .andExpect(jsonPath("$.availableQuantity").value(100));

        verify(inventoryService).createInventory(101L, 100L);
    }


    // --------------------------------------------------
    // 2. GET INVENTORY SUCCESSFULLY
    // --------------------------------------------------

    @Test
    void shouldGetInventorySuccessfully() throws Exception {

        Inventory inventory = new Inventory(101L, 100L);

        when(inventoryService.getInventoryByProductId(101L))
                .thenReturn(inventory);

        mockMvc.perform(get("/api/inventory/101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId").value(101))
                .andExpect(jsonPath("$.onHandQuantity").value(100))
                .andExpect(jsonPath("$.availableQuantity").value(100));

        verify(inventoryService).getInventoryByProductId(101L);
    }


    // --------------------------------------------------
    // 3. INVENTORY NOT FOUND
    // --------------------------------------------------

    @Test
    void shouldReturn404WhenInventoryDoesNotExist() throws Exception {

        when(inventoryService.getInventoryByProductId(999L))
                .thenThrow(new ResourceNotFoundException(
                        "Inventory not found for product ID: 999"));

        mockMvc.perform(get("/api/inventory/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message")
                        .value("Inventory not found for product ID: 999"))
                .andExpect(jsonPath("$.path").value("/api/inventory/999"));

        verify(inventoryService).getInventoryByProductId(999L);
    }


    // --------------------------------------------------
    // 4. ADD STOCK SUCCESSFULLY
    // --------------------------------------------------

    @Test
    void shouldAddStockSuccessfully() throws Exception {

        Inventory inventory = new Inventory(101L, 150L);

        when(inventoryService.addStock(101L, 50L))
                .thenReturn(inventory);

        mockMvc.perform(patch("/api/inventory/101/stock")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "quantity": 50
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId").value(101))
                .andExpect(jsonPath("$.onHandQuantity").value(150))
                .andExpect(jsonPath("$.availableQuantity").value(150));

        verify(inventoryService).addStock(101L, 50L);
    }


    // --------------------------------------------------
    // 5. NEGATIVE STOCK QUANTITY VALIDATION
    // --------------------------------------------------

    @Test
    void shouldReturn400WhenStockQuantityIsNegative() throws Exception {

        mockMvc.perform(patch("/api/inventory/101/stock")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "quantity": -10
                        }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message")
                        .value("quantity: Quantity must be greater than zero"));

        verifyNoInteractions(inventoryService);
    }


    // --------------------------------------------------
    // 6. DUPLICATE INVENTORY - HTTP 409
    // --------------------------------------------------

    @Test
    void shouldReturn409WhenInventoryAlreadyExists() throws Exception {

        when(inventoryService.createInventory(101L, 100L))
                .thenThrow(new IllegalStateException(
                        "Inventory already exists for product ID: 101"));

        mockMvc.perform(post("/api/inventory")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "productId": 101,
                            "initialQuantity": 100
                        }
                        """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message")
                        .value("Inventory already exists for product ID: 101"))
                .andExpect(jsonPath("$.path").value("/api/inventory"));

        verify(inventoryService).createInventory(101L, 100L);
    }


    // --------------------------------------------------
    // 7. ADD STOCK TO NON-EXISTING INVENTORY - HTTP 404
    // --------------------------------------------------

    @Test
    void shouldReturn404WhenAddingStockToNonExistingInventory()
            throws Exception {

        when(inventoryService.addStock(999L, 50L))
                .thenThrow(new ResourceNotFoundException(
                        "Inventory not found for product ID: 999"));

        mockMvc.perform(patch("/api/inventory/999/stock")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "quantity": 50
                        }
                        """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message")
                        .value("Inventory not found for product ID: 999"))
                .andExpect(jsonPath("$.path")
                        .value("/api/inventory/999/stock"));

        verify(inventoryService).addStock(999L, 50L);
    }


    // --------------------------------------------------
    // 8. NEGATIVE INITIAL QUANTITY - HTTP 400
    // --------------------------------------------------

    @Test
    void shouldReturn400WhenInitialQuantityIsNegative()
            throws Exception {

        mockMvc.perform(post("/api/inventory")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "productId": 101,
                            "initialQuantity": -10
                        }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"));

        verifyNoInteractions(inventoryService);
    }


    // --------------------------------------------------
    // 9. UNEXPECTED EXCEPTION - HTTP 500
    // --------------------------------------------------

    @Test
    void shouldReturn500WhenUnexpectedExceptionOccurs()
            throws Exception {

        when(inventoryService.getInventoryByProductId(101L))
                .thenThrow(new RuntimeException(
                        "Database connection failed"));

        mockMvc.perform(get("/api/inventory/101"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.error")
                        .value("Internal Server Error"))
                .andExpect(jsonPath("$.message")
                        .value("An unexpected internal server error occurred"));

        verify(inventoryService).getInventoryByProductId(101L);
    }
}

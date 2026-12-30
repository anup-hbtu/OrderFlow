
package com.orderflow.order.service;

import com.orderflow.order.client.InventoryClient;
import com.orderflow.order.client.ProductClient;
import com.orderflow.order.dto.request.CreateOrderItemRequest;
import com.orderflow.order.dto.request.CreateOrderRequest;
import com.orderflow.order.dto.request.InventoryReservationRequest;
import com.orderflow.order.dto.response.InventoryReservationResponse;
import com.orderflow.order.dto.response.ProductResponse;
import com.orderflow.order.entity.Order;
import com.orderflow.order.entity.OrderItem;
import com.orderflow.order.entity.OrderStatus;
import com.orderflow.order.exception.ProductInactiveException;
import com.orderflow.order.exception.ProductNotFoundException;
import com.orderflow.order.exception.ProductServiceException;
import com.orderflow.order.repository.OrderRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductClient productClient;

    @Mock
    private InventoryClient inventoryClient;

    @Mock
    private OrderPersistenceService orderPersistenceService;

    @InjectMocks
    private OrderService orderService;

    private static final UUID CUSTOMER_ID =
            UUID.fromString(
                    "550e8400-e29b-41d4-a716-446655440000");

    private Order savedOrder;

    // ------------------------------------------------
    // Test Data Helpers
    // ------------------------------------------------

    private ProductResponse createProduct(
            Long id,
            String name,
            String price,
            boolean active) {

        return new ProductResponse(
                id,
                name,
                "Test product description",
                new BigDecimal(price),
                "SKU-" + id,
                10,
                active);
    }

    private CreateOrderRequest createRequest(
            CreateOrderItemRequest... items) {

        return new CreateOrderRequest(
                CUSTOMER_ID,
                List.of(items));
    }

    private InventoryReservationResponse createReservation(
            Long reservationId,
            UUID orderId,
            Long productId,
            Long quantity) {

        return new InventoryReservationResponse(
                reservationId,
                null,
                orderId,
                productId,
                quantity,
                "RESERVED",
                null,
                null);
    }

    private void mockPendingOrderSave() {

        when(orderPersistenceService.savePendingOrder(any(Order.class)))
                .thenAnswer(invocation -> {
                    savedOrder = invocation.getArgument(0);
                    return savedOrder;
                });
    }

    // ------------------------------------------------
    // T1: Successful single product order
    // ------------------------------------------------

    @Test
    void createOrder_withActiveProduct_shouldCreateOrder() {

        ProductResponse product = createProduct(
                2L, "Samsung Galaxy S26", "89999.00", true);

        when(productClient.getProductById(2L))
                .thenReturn(product);

        mockPendingOrderSave();

        when(inventoryClient.reserveStock(
                any(InventoryReservationRequest.class)))
                .thenAnswer(invocation -> {

                    InventoryReservationRequest request =
                            invocation.getArgument(0);

                    return createReservation(
                            101L,
                            request.orderId(),
                            request.productId(),
                            request.quantity());
                });

        when(orderPersistenceService.markOrderConfirmed(any(UUID.class)))
                .thenAnswer(invocation -> {
                    savedOrder.setStatus(OrderStatus.CONFIRMED);
                    return savedOrder;
                });

        Order result = orderService.createOrder(
                createRequest(new CreateOrderItemRequest(2L, 2)));

        assertNotNull(result);
        assertNotNull(result.getId());

        assertEquals(CUSTOMER_ID, result.getCustomerId());
        assertEquals(OrderStatus.CONFIRMED, result.getStatus());

        assertEquals(
                new BigDecimal("179998.00"),
                result.getTotalAmount());

        assertEquals(1, result.getItems().size());

        OrderItem item = result.getItems().get(0);

        assertEquals(2L, item.getProductId());
        assertEquals("Samsung Galaxy S26", item.getProductName());
        assertEquals(new BigDecimal("89999.00"), item.getUnitPrice());
        assertEquals(2, item.getQuantity());
        assertEquals(new BigDecimal("179998.00"), item.getSubtotal());

        assertSame(result, item.getOrder());

        verify(productClient).getProductById(2L);

        verify(inventoryClient).reserveStock(
                any(InventoryReservationRequest.class));

        verify(orderPersistenceService)
                .savePendingOrder(any(Order.class));

        verify(orderPersistenceService)
                .markOrderConfirmed(result.getId());
    }

    // ------------------------------------------------
    // T2: Multiple products and total calculation
    // ------------------------------------------------

    @Test
    void createOrder_withMultipleProducts_shouldCalculateCorrectTotal() {

        when(productClient.getProductById(2L))
                .thenReturn(createProduct(
                        2L, "Samsung Galaxy S26", "89999.00", true));

        when(productClient.getProductById(3L))
                .thenReturn(createProduct(
                        3L, "OnePlus 15", "64999.00", true));

        mockPendingOrderSave();

        when(inventoryClient.reserveStock(
                any(InventoryReservationRequest.class)))
                .thenAnswer(invocation -> {

                    InventoryReservationRequest request =
                            invocation.getArgument(0);

                    return createReservation(
                            request.productId() + 100,
                            request.orderId(),
                            request.productId(),
                            request.quantity());
                });

        when(orderPersistenceService.markOrderConfirmed(any(UUID.class)))
                .thenAnswer(invocation -> {
                    savedOrder.setStatus(OrderStatus.CONFIRMED);
                    return savedOrder;
                });

        Order result = orderService.createOrder(createRequest(
                new CreateOrderItemRequest(2L, 2),
                new CreateOrderItemRequest(3L, 1)));

        assertEquals(2, result.getItems().size());

        assertEquals(
                new BigDecimal("244997.00"),
                result.getTotalAmount());

        assertEquals(
                new BigDecimal("179998.00"),
                result.getItems().get(0).getSubtotal());

        assertEquals(
                new BigDecimal("64999.00"),
                result.getItems().get(1).getSubtotal());

        assertEquals(OrderStatus.CONFIRMED, result.getStatus());

        verify(inventoryClient, times(2))
                .reserveStock(any(InventoryReservationRequest.class));

        verify(orderPersistenceService)
                .markOrderConfirmed(result.getId());
    }

    // ------------------------------------------------
    // T3: Inactive product
    // ------------------------------------------------

    @Test
    void createOrder_withInactiveProduct_shouldThrowException() {

        when(productClient.getProductById(1L))
                .thenReturn(createProduct(
                        1L, "iPhone 17 Pro", "129999.00", false));

        assertThrows(
                ProductInactiveException.class,
                () -> orderService.createOrder(
                        createRequest(
                                new CreateOrderItemRequest(1L, 1))));

        verify(orderPersistenceService, never())
                .savePendingOrder(any(Order.class));

        verifyNoInteractions(inventoryClient);
    }

    // ------------------------------------------------
    // T4: Product does not exist
    // ------------------------------------------------

    @Test
    void createOrder_withMissingProduct_shouldThrowException() {

        when(productClient.getProductById(99999L))
                .thenThrow(new ProductNotFoundException(
                        "Product not found with ID: 99999"));

        assertThrows(
                ProductNotFoundException.class,
                () -> orderService.createOrder(
                        createRequest(
                                new CreateOrderItemRequest(99999L, 1))));

        verify(orderPersistenceService, never())
                .savePendingOrder(any(Order.class));

        verifyNoInteractions(inventoryClient);
    }

    // ------------------------------------------------
    // T5: Product Service unavailable
    // ------------------------------------------------

    @Test
    void createOrder_whenProductServiceUnavailable_shouldThrowException() {

        when(productClient.getProductById(2L))
                .thenThrow(new ProductServiceException(
                        "Unable to communicate with Product Service"));

        assertThrows(
                ProductServiceException.class,
                () -> orderService.createOrder(
                        createRequest(
                                new CreateOrderItemRequest(2L, 1))));

        verify(orderPersistenceService, never())
                .savePendingOrder(any(Order.class));

        verifyNoInteractions(inventoryClient);
    }

    // ------------------------------------------------
    // T6: Second product lookup fails
    // ------------------------------------------------

    @Test
    void createOrder_whenSecondProductFails_shouldNotSaveOrder() {

        when(productClient.getProductById(2L))
                .thenReturn(createProduct(
                        2L, "Samsung Galaxy S26", "89999.00", true));

        when(productClient.getProductById(99999L))
                .thenThrow(new ProductNotFoundException(
                        "Product not found with ID: 99999"));

        assertThrows(
                ProductNotFoundException.class,
                () -> orderService.createOrder(createRequest(
                        new CreateOrderItemRequest(2L, 1),
                        new CreateOrderItemRequest(99999L, 1))));

        verify(orderPersistenceService, never())
                .savePendingOrder(any(Order.class));

        verifyNoInteractions(inventoryClient);
    }

    // ------------------------------------------------
    // T7: Inventory reservation fails
    // ------------------------------------------------

    @Test
    void createOrder_whenInventoryReservationFails_shouldMarkOrderFailed() {

        when(productClient.getProductById(2L))
                .thenReturn(createProduct(
                        2L, "Samsung Galaxy S26", "89999.00", true));

        mockPendingOrderSave();

        RuntimeException inventoryFailure =
                new RuntimeException("Insufficient stock");

        when(inventoryClient.reserveStock(
                any(InventoryReservationRequest.class)))
                .thenThrow(inventoryFailure);

        when(orderPersistenceService.markOrderFailed(any(UUID.class)))
                .thenAnswer(invocation -> {
                    savedOrder.setStatus(OrderStatus.FAILED);
                    return savedOrder;
                });

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> orderService.createOrder(
                        createRequest(
                                new CreateOrderItemRequest(2L, 2))));

        assertSame(inventoryFailure, exception);

        verify(orderPersistenceService)
                .markOrderFailed(savedOrder.getId());

        verify(inventoryClient, never())
                .releaseReservation(anyLong());
    }

    // ------------------------------------------------
    // T8: Second reservation fails; first is released
    // ------------------------------------------------

    @Test
    void createOrder_whenSecondReservationFails_shouldReleaseFirst() {

        when(productClient.getProductById(2L))
                .thenReturn(createProduct(
                        2L, "Samsung", "89999.00", true));

        when(productClient.getProductById(3L))
                .thenReturn(createProduct(
                        3L, "OnePlus", "64999.00", true));

        mockPendingOrderSave();

        when(inventoryClient.reserveStock(
                argThat(request ->
                        request != null &&
                        Long.valueOf(2L).equals(request.productId()))))
                .thenAnswer(invocation -> {

                    InventoryReservationRequest request =
                            invocation.getArgument(0);

                    return createReservation(
                            101L,
                            request.orderId(),
                            2L,
                            1L);
                });

        when(inventoryClient.reserveStock(
                argThat(request ->
                        request != null &&
                        Long.valueOf(3L).equals(request.productId()))))
                .thenThrow(new RuntimeException("Insufficient stock"));

        when(orderPersistenceService.markOrderFailed(any(UUID.class)))
                .thenAnswer(invocation -> {
                    savedOrder.setStatus(OrderStatus.FAILED);
                    return savedOrder;
                });

        assertThrows(
                RuntimeException.class,
                () -> orderService.createOrder(createRequest(
                        new CreateOrderItemRequest(2L, 1),
                        new CreateOrderItemRequest(3L, 1))));

        verify(inventoryClient).releaseReservation(101L);

        verify(orderPersistenceService)
                .markOrderFailed(savedOrder.getId());

        assertEquals(OrderStatus.FAILED, savedOrder.getStatus());
    }

    // ------------------------------------------------
    // T9: Compensation fails
    // ------------------------------------------------

    @Test
    void createOrder_whenCompensationFails_shouldPreserveOriginalException() {

        when(productClient.getProductById(2L))
                .thenReturn(createProduct(
                        2L, "Samsung", "89999.00", true));

        when(productClient.getProductById(3L))
                .thenReturn(createProduct(
                        3L, "OnePlus", "64999.00", true));

        mockPendingOrderSave();

        when(inventoryClient.reserveStock(
                argThat(request ->
                        request != null &&
                        Long.valueOf(2L).equals(request.productId()))))
                .thenAnswer(invocation -> {

                    InventoryReservationRequest request =
                            invocation.getArgument(0);

                    return createReservation(
                            101L,
                            request.orderId(),
                            2L,
                            1L);
                });

        RuntimeException originalFailure =
                new RuntimeException("Second reservation failed");

        when(inventoryClient.reserveStock(
                argThat(request ->
                        request != null &&
                        Long.valueOf(3L).equals(request.productId()))))
                .thenThrow(originalFailure);

        doThrow(new RuntimeException("Release failed"))
                .when(inventoryClient)
                .releaseReservation(101L);

        when(orderPersistenceService.markOrderFailed(any(UUID.class)))
                .thenAnswer(invocation -> {
                    savedOrder.setStatus(OrderStatus.FAILED);
                    return savedOrder;
                });

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> orderService.createOrder(createRequest(
                        new CreateOrderItemRequest(2L, 1),
                        new CreateOrderItemRequest(3L, 1))));

        assertSame(originalFailure, exception);

        assertEquals(1, exception.getSuppressed().length);

        assertEquals(
                "Release failed",
                exception.getSuppressed()[0].getMessage());

        verify(orderPersistenceService)
                .markOrderFailed(savedOrder.getId());
    }

    // ------------------------------------------------
    // T10: Duplicate product IDs are aggregated
    // ------------------------------------------------

    @Test
    void createOrder_withDuplicateProductIds_shouldAggregateReservationQuantity() {

        when(productClient.getProductById(2L))
                .thenReturn(createProduct(
                        2L, "Samsung", "89999.00", true));

        mockPendingOrderSave();

        when(inventoryClient.reserveStock(
                any(InventoryReservationRequest.class)))
                .thenAnswer(invocation -> {

                    InventoryReservationRequest request =
                            invocation.getArgument(0);

                    return createReservation(
                            101L,
                            request.orderId(),
                            request.productId(),
                            request.quantity());
                });

        when(orderPersistenceService.markOrderConfirmed(any(UUID.class)))
                .thenAnswer(invocation -> {
                    savedOrder.setStatus(OrderStatus.CONFIRMED);
                    return savedOrder;
                });

        Order result = orderService.createOrder(createRequest(
                new CreateOrderItemRequest(2L, 2),
                new CreateOrderItemRequest(2L, 3)));

        assertEquals(2, result.getItems().size());

        assertEquals(OrderStatus.CONFIRMED, result.getStatus());

        ArgumentCaptor<InventoryReservationRequest> captor =
                ArgumentCaptor.forClass(
                        InventoryReservationRequest.class);

        verify(inventoryClient).reserveStock(captor.capture());

        assertEquals(2L, captor.getValue().productId());
        assertEquals(5L, captor.getValue().quantity());
    }

    // ------------------------------------------------
    // T11: Confirmation persistence fails
    // ------------------------------------------------

    @Test
    void createOrder_whenConfirmationPersistenceFails_shouldReleaseReservation() {

        when(productClient.getProductById(2L))
                .thenReturn(createProduct(
                        2L, "Samsung", "89999.00", true));

        mockPendingOrderSave();

        when(inventoryClient.reserveStock(
                any(InventoryReservationRequest.class)))
                .thenReturn(createReservation(
                        101L,
                        UUID.randomUUID(),
                        2L,
                        1L));

        RuntimeException confirmationFailure =
                new RuntimeException("Database confirmation failed");

        when(orderPersistenceService.markOrderConfirmed(any(UUID.class)))
                .thenThrow(confirmationFailure);

        when(orderPersistenceService.markOrderFailed(any(UUID.class)))
                .thenAnswer(invocation -> {
                    savedOrder.setStatus(OrderStatus.FAILED);
                    return savedOrder;
                });

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> orderService.createOrder(
                        createRequest(
                                new CreateOrderItemRequest(2L, 1))));

        assertSame(confirmationFailure, exception);

        verify(inventoryClient).releaseReservation(101L);

        verify(orderPersistenceService)
                .markOrderFailed(savedOrder.getId());
    }

    // ------------------------------------------------
    // T12: Failure marking also fails
    // ------------------------------------------------

    @Test
    void createOrder_whenMarkingOrderFailedFails_shouldPreserveOriginalFailure() {

        when(productClient.getProductById(2L))
                .thenReturn(createProduct(
                        2L, "Samsung", "89999.00", true));

        mockPendingOrderSave();

        RuntimeException inventoryFailure =
                new RuntimeException("Inventory unavailable");

        when(inventoryClient.reserveStock(
                any(InventoryReservationRequest.class)))
                .thenThrow(inventoryFailure);

        RuntimeException databaseFailure =
                new RuntimeException("Unable to update order status");

        when(orderPersistenceService.markOrderFailed(any(UUID.class)))
                .thenThrow(databaseFailure);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> orderService.createOrder(
                        createRequest(
                                new CreateOrderItemRequest(2L, 1))));

        assertSame(inventoryFailure, exception);

        assertEquals(1, exception.getSuppressed().length);

        assertSame(
                databaseFailure,
                exception.getSuppressed()[0]);
    }
}

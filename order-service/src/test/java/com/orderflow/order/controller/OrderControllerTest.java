
package com.orderflow.order.controller;
import org.springframework.context.annotation.Import;
import com.orderflow.order.mapper.OrderMapper;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.orderflow.order.entity.Order;
import com.orderflow.order.entity.OrderItem;
import com.orderflow.order.entity.OrderStatus;
import com.orderflow.order.exception.OrderCannotBeCancelledException;
import com.orderflow.order.exception.OrderNotFoundException;
import com.orderflow.order.mapper.OrderMapper;
import com.orderflow.order.service.OrderService;

@WebMvcTest(OrderController.class)
@Import(OrderMapper.class)
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    @Autowired
    private OrderMapper orderMapper;

    private static final UUID ORDER_ID =
            UUID.fromString("550e8400-e29b-41d4-a716-446655440001");

    private static final UUID CUSTOMER_ID =
            UUID.fromString("550e8400-e29b-41d4-a716-446655440000");

    // --------------------------------------------------
    // Test data helper
    // --------------------------------------------------

    private Order createOrder() {

        Order order = new Order(CUSTOMER_ID);

        OrderItem item = new OrderItem(
                2L,
                "Samsung Galaxy S26",
                new BigDecimal("89999.00"),
                2
        );

        order.addItem(item);
        order.setTotalAmount(new BigDecimal("179998.00"));

        return order;
    }

    // --------------------------------------------------
    // T1: Create order successfully
    // --------------------------------------------------

    @Test
    void createOrder_shouldReturn201Created() throws Exception {

        Order order = createOrder();

        when(orderService.createOrder(any()))
                .thenReturn(order);

        mockMvc.perform(post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "customerId": "550e8400-e29b-41d4-a716-446655440000",
                      "items": [
                        {
                          "productId": 2,
                          "quantity": 2
                        }
                      ]
                    }
                    """))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.customerId")
                        .value(CUSTOMER_ID.toString()))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.totalAmount").value(179998.00))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].productId").value(2))
                .andExpect(jsonPath("$.items[0].productName")
                        .value("Samsung Galaxy S26"));
    }

    // --------------------------------------------------
    // T2: Get order by ID
    // --------------------------------------------------

    @Test
    void getOrderById_shouldReturn200() throws Exception {

        when(orderService.getOrderById(ORDER_ID))
                .thenReturn(createOrder());

        mockMvc.perform(get("/api/orders/{id}", ORDER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId")
                        .value(CUSTOMER_ID.toString()))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.items.length()").value(1));
    }

    // --------------------------------------------------
    // T3: Get nonexistent order
    // --------------------------------------------------

    @Test
    void getOrderById_whenNotFound_shouldReturn404() throws Exception {

        when(orderService.getOrderById(ORDER_ID))
                .thenThrow(new OrderNotFoundException(ORDER_ID));

        mockMvc.perform(get("/api/orders/{id}", ORDER_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message")
                        .value("Order not found with ID: " + ORDER_ID))
                .andExpect(jsonPath("$.path")
                        .value("/api/orders/" + ORDER_ID));
    }

    // --------------------------------------------------
    // T4: Get all orders
    // --------------------------------------------------

    @Test
    void getAllOrders_shouldReturn200() throws Exception {

        when(orderService.getAllOrders())
                .thenReturn(List.of(createOrder(), createOrder()));

        mockMvc.perform(get("/api/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[1].status").value("PENDING"));
    }

    // --------------------------------------------------
    // T5: Get orders by customer ID
    // --------------------------------------------------

    @Test
    void getOrdersByCustomerId_shouldReturn200() throws Exception {

        when(orderService.getOrdersByCustomerId(CUSTOMER_ID))
                .thenReturn(List.of(createOrder()));

        mockMvc.perform(
                get("/api/orders/customer/{customerId}", CUSTOMER_ID)
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].customerId")
                        .value(CUSTOMER_ID.toString()));
    }

    // --------------------------------------------------
    // T6: Cancel pending order
    // --------------------------------------------------

    @Test
    void cancelOrder_shouldReturn200() throws Exception {

        Order order = createOrder();
        order.setStatus(OrderStatus.CANCELLED);

        when(orderService.cancelOrder(ORDER_ID))
                .thenReturn(order);

        mockMvc.perform(
                patch("/api/orders/{id}/cancel", ORDER_ID)
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    // --------------------------------------------------
    // T7: Cancel non-pending order
    // --------------------------------------------------

    @Test
    void cancelOrder_whenNotAllowed_shouldReturn409() throws Exception {

        when(orderService.cancelOrder(ORDER_ID))
                .thenThrow(
                        new OrderCannotBeCancelledException(
                                ORDER_ID,
                                "CONFIRMED"
                        )
                );

        mockMvc.perform(
                patch("/api/orders/{id}/cancel", ORDER_ID)
        )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Order " + ORDER_ID
                                + " cannot be cancelled because its current status is CONFIRMED"));
    }

    // --------------------------------------------------
    // T8: Invalid create request
    // --------------------------------------------------

    @Test
    void createOrder_withInvalidRequest_shouldReturn400()
            throws Exception {

        mockMvc.perform(post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "customerId": null,
                      "items": []
                    }
                    """))
                .andExpect(status().isBadRequest());
    }
}

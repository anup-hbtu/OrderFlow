
package com.orderflow.order.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
import com.orderflow.order.exception.OrderCannotBeCancelledException;
import com.orderflow.order.exception.OrderNotFoundException;
import com.orderflow.order.exception.ProductInactiveException;
import com.orderflow.order.repository.OrderRepository;

@Service
public class OrderService {

	private final OrderRepository orderRepository;
	private final ProductClient productClient;
	private final InventoryClient inventoryClient;
	private final OrderPersistenceService orderPersistenceService;

	public OrderService(OrderRepository orderRepository, ProductClient productClient, InventoryClient inventoryClient,
			OrderPersistenceService orderPersistenceService) {

		this.orderRepository = orderRepository;
		this.productClient = productClient;
		this.inventoryClient = inventoryClient;
		this.orderPersistenceService = orderPersistenceService;
	}

	// 1. Create order using Saga orchestration
	public Order createOrder(CreateOrderRequest request) {

		Order order = new Order(request.customerId());

		BigDecimal totalAmount = BigDecimal.ZERO;

		// Aggregate quantities for inventory reservation.
		Map<Long, Long> reservationQuantities = new LinkedHashMap<>();

		// Step 1: Validate products and prepare order items.
		for (CreateOrderItemRequest itemRequest : request.items()) {

			ProductResponse product = productClient.getProductById(itemRequest.productId());

			if (!product.active()) {
				throw new ProductInactiveException("Product is inactive: " + product.id());
			}

			BigDecimal unitPrice = product.price();

			OrderItem orderItem = new OrderItem(product.id(), product.name(), unitPrice, itemRequest.quantity());

			order.addItem(orderItem);

			totalAmount = totalAmount.add(orderItem.getSubtotal());

			reservationQuantities.merge(product.id(), itemRequest.quantity().longValue(), Math::addExact);
		}

		order.setTotalAmount(totalAmount);

		// Step 2: Persist PENDING order in its own transaction.
		Order savedOrder = orderPersistenceService.savePendingOrder(order);

		List<Long> successfulReservationIds = new ArrayList<>();

		try {

			// Step 3: Reserve inventory for each distinct product.
			for (Map.Entry<Long, Long> entry : reservationQuantities.entrySet()) {

				InventoryReservationRequest reservationRequest = new InventoryReservationRequest(savedOrder.getId(),
						entry.getKey(), entry.getValue());

				InventoryReservationResponse reservation = inventoryClient.reserveStock(reservationRequest);

				if (reservation == null || reservation.id() == null) {
					throw new IllegalStateException("Inventory Service returned an invalid reservation response "
							+ "for product ID: " + entry.getKey());
				}

				successfulReservationIds.add(reservation.id());
			}

			// Step 4: All reservations succeeded.
			return orderPersistenceService.markOrderConfirmed(savedOrder.getId());

		} catch (RuntimeException originalException) {

			// Step 5: Compensate successful reservations in reverse order.
			for (int i = successfulReservationIds.size() - 1; i >= 0; i--) {

				Long reservationId = successfulReservationIds.get(i);

				try {

					inventoryClient.releaseReservation(reservationId);

				} catch (RuntimeException compensationException) {

					originalException.addSuppressed(compensationException);
				}
			}

			// Step 6: Mark the order as FAILED.
			try {

				orderPersistenceService.markOrderFailed(savedOrder.getId());

			} catch (RuntimeException persistenceException) {

				originalException.addSuppressed(persistenceException);
			}

			throw originalException;
		}
	}

	// 2. Get order by ID
	@Transactional(readOnly = true)
	public Order getOrderById(UUID id) {

		return orderRepository.findWithItemsById(id).orElseThrow(() -> new OrderNotFoundException(id));
	}

	// 3. Get all orders
	@Transactional(readOnly = true)
	public List<Order> getAllOrders() {

		return orderRepository.findAll();
	}

	// 4. Get orders by customer ID
	@Transactional(readOnly = true)
	public List<Order> getOrdersByCustomerId(UUID customerId) {

		return orderRepository.findWithItemsByCustomerId(customerId);
	}

	// 5. Cancel order
	@Transactional
	public Order cancelOrder(UUID id) {

		Order order = orderRepository.findWithItemsById(id).orElseThrow(() -> new OrderNotFoundException(id));

		if (order.getStatus() != OrderStatus.PENDING) {

			throw new OrderCannotBeCancelledException(id, order.getStatus().name());
		}

		order.setStatus(OrderStatus.CANCELLED);

		return orderRepository.save(order);
	}
}

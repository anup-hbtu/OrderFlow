
package com.orderflow.order.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.orderflow.order.entity.Order;
import com.orderflow.order.entity.OrderStatus;
import com.orderflow.order.exception.OrderNotFoundException;
import com.orderflow.order.repository.OrderRepository;

@Service
public class OrderPersistenceService {

	private final OrderRepository orderRepository;

	public OrderPersistenceService(OrderRepository orderRepository) {
		this.orderRepository = orderRepository;
	}

	@Transactional
	public Order savePendingOrder(Order order) {
		order.setStatus(OrderStatus.PENDING);
		return orderRepository.save(order);
	}

	@Transactional
	public Order markOrderConfirmed(UUID orderId) {

		Order order = orderRepository.findWithItemsById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));

		order.setStatus(OrderStatus.CONFIRMED);

		return orderRepository.save(order);
	}

	@Transactional
	public Order markOrderFailed(UUID orderId) {

		Order order = orderRepository.findById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));

		order.setStatus(OrderStatus.FAILED);

		return orderRepository.save(order);
	}
}

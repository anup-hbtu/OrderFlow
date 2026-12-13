
package com.orderflow.inventory_service.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import jakarta.validation.Valid;

import com.orderflow.inventory_service.dto.request.AddStockRequest;
import com.orderflow.inventory_service.dto.request.CreateInventoryRequest;
import com.orderflow.inventory_service.dto.response.InventoryResponse;
import com.orderflow.inventory_service.entity.Inventory;

import com.orderflow.inventory_service.service.InventoryService;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

	private final InventoryService inventoryService;

	public InventoryController(InventoryService inventoryService) {
		this.inventoryService = inventoryService;
	}

	@PostMapping
	public ResponseEntity<InventoryResponse> createInventory(@Valid @RequestBody CreateInventoryRequest request) {

		Inventory inventory = inventoryService.createInventory(request.getProductId(), request.getInitialQuantity());

		InventoryResponse response = InventoryResponse.fromEntity(inventory);

		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	@GetMapping("/{productId}")
	public ResponseEntity<InventoryResponse> getInventory(@PathVariable Long productId) {

		Inventory inventory = inventoryService.getInventoryByProductId(productId);

		InventoryResponse response = InventoryResponse.fromEntity(inventory);

		return ResponseEntity.ok(response);
	}

	@PatchMapping("/{productId}/stock")
	public ResponseEntity<InventoryResponse> addStock(@PathVariable Long productId,
			@Valid @RequestBody AddStockRequest request) {

		Inventory inventory = inventoryService.addStock(productId, request.getQuantity());

		InventoryResponse response = InventoryResponse.fromEntity(inventory);

		return ResponseEntity.ok(response);
	}

}

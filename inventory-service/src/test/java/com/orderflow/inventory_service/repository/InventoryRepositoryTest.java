
package com.orderflow.inventory_service.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import com.orderflow.inventory_service.entity.Inventory;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true"
})
class InventoryRepositoryTest {

    @Autowired
    private InventoryRepository inventoryRepository;

    @Test
    void shouldSaveAndFindInventoryByProductId() {

        // Arrange
        Inventory inventory = new Inventory(501L, 100L);

        // Act
        Inventory savedInventory = inventoryRepository.save(inventory);

        Optional<Inventory> result =
                inventoryRepository.findByProductId(501L);

        // Assert
        assertThat(savedInventory.getId()).isNotNull();
        assertThat(result).isPresent();
        assertThat(result.get().getProductId()).isEqualTo(501L);
        assertThat(result.get().getOnHandQuantity()).isEqualTo(100L);
        assertThat(result.get().getReservedQuantity()).isEqualTo(0L);
        assertThat(result.get().getAvailableQuantity()).isEqualTo(100L);
    }

    @Test
    void shouldCheckWhetherInventoryExistsForProduct() {

        // Arrange
        Inventory inventory = new Inventory(502L, 50L);
        inventoryRepository.save(inventory);

        // Act & Assert
        assertThat(inventoryRepository.existsByProductId(502L)).isTrue();
        assertThat(inventoryRepository.existsByProductId(999L)).isFalse();
    }
}


package com.orderflow.inventory_service.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.orderflow.inventory_service.entity.Inventory;
import com.orderflow.inventory_service.entity.InventoryReservation;
import com.orderflow.inventory_service.repository.InventoryRepository;
import com.orderflow.inventory_service.repository.InventoryReservationRepository;
import com.orderflow.inventory_service.service.InventoryService;

@SpringBootTest
@Testcontainers
class InventoryTransactionIntegrationTest {

    @Container
    static PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:16-alpine")
                    .withDatabaseName("orderflow_test")
                    .withUsername("test")
                    .withPassword("test");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {

        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private InventoryRepository inventoryRepository;

    @Autowired
    private InventoryReservationRepository reservationRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;


    // ---------------------------------------------------------
    // TEST 1: Transaction rollback when reservation insert fails
    // ---------------------------------------------------------

    @Test
    void shouldRollbackStockReservationWhenReservationInsertFails() {

        Long productId = 910001L;
        Long orderId = 990001L;
        Long quantity = 5L;

        inventoryRepository.saveAndFlush(
                new Inventory(productId, 20L));

        try {

            jdbcTemplate.execute("""
                    CREATE OR REPLACE FUNCTION inventory.reject_reservation_insert()
                    RETURNS TRIGGER AS $$
                    BEGIN
                        RAISE EXCEPTION 'Simulated reservation insert failure'
                        USING ERRCODE = '23514';
                    END;
                    $$ LANGUAGE plpgsql;
                    """);

            jdbcTemplate.execute("""
                    CREATE TRIGGER trg_test_reject_reservation
                    BEFORE INSERT ON inventory.inventory_reservations
                    FOR EACH ROW
                    EXECUTE FUNCTION inventory.reject_reservation_insert();
                    """);

            assertThatThrownBy(() ->
                    inventoryService.reserveStock(orderId, productId, quantity))
                    .isInstanceOf(DataAccessException.class);

            Long onHandQuantity = jdbcTemplate.queryForObject(
                    """
                    SELECT on_hand_quantity
                    FROM inventory.inventory
                    WHERE product_id = ?
                    """,
                    Long.class,
                    productId);

            Long reservedQuantity = jdbcTemplate.queryForObject(
                    """
                    SELECT reserved_quantity
                    FROM inventory.inventory
                    WHERE product_id = ?
                    """,
                    Long.class,
                    productId);

            Long reservationCount = jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*)
                    FROM inventory.inventory_reservations
                    WHERE order_id = ?
                    """,
                    Long.class,
                    orderId);

            assertThat(onHandQuantity).isEqualTo(20L);
            assertThat(reservedQuantity).isZero();
            assertThat(reservationCount).isZero();

        } finally {

            // Always clean up test database objects.
            jdbcTemplate.execute("""
                    DROP TRIGGER IF EXISTS trg_test_reject_reservation
                    ON inventory.inventory_reservations;
                    """);

            jdbcTemplate.execute("""
                    DROP FUNCTION IF EXISTS inventory.reject_reservation_insert();
                    """);
        }
    }


    // ---------------------------------------------------------
    // TEST 2: Same request twice must not reserve stock twice
    // ---------------------------------------------------------

    @Test
    void shouldNotReserveStockTwiceForDuplicateRequest() {

        Long productId = 910002L;
        Long orderId = 990002L;
        Long quantity = 5L;

        inventoryRepository.saveAndFlush(
                new Inventory(productId, 20L));

        // First request.
        InventoryReservation firstReservation =
                inventoryService.reserveStock(orderId, productId, quantity);

        // Retry the exact same request.
        InventoryReservation secondReservation =
                inventoryService.reserveStock(orderId, productId, quantity);

        assertThat(firstReservation.getId())
                .isNotNull()
                .isEqualTo(secondReservation.getId());

        assertThat(secondReservation.getOrderId()).isEqualTo(orderId);
        assertThat(secondReservation.getProductId()).isEqualTo(productId);
        assertThat(secondReservation.getQuantity()).isEqualTo(quantity);

        Long onHandQuantity = jdbcTemplate.queryForObject(
                """
                SELECT on_hand_quantity
                FROM inventory.inventory
                WHERE product_id = ?
                """,
                Long.class,
                productId);

        Long reservedQuantity = jdbcTemplate.queryForObject(
                """
                SELECT reserved_quantity
                FROM inventory.inventory
                WHERE product_id = ?
                """,
                Long.class,
                productId);

        Long reservationCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM inventory.inventory_reservations
                WHERE order_id = ?
                  AND product_id = ?
                """,
                Long.class,
                orderId,
                productId);

        assertThat(onHandQuantity).isEqualTo(20L);
        assertThat(reservedQuantity).isEqualTo(5L);
        assertThat(reservationCount).isEqualTo(1L);
    }


    // ---------------------------------------------------------
    // TEST 3: Same order/product with different quantity rejected
    // ---------------------------------------------------------

    @Test
    void shouldRejectDuplicateReservationWithDifferentQuantity() {

        Long productId = 910003L;
        Long orderId = 990003L;

        inventoryRepository.saveAndFlush(
                new Inventory(productId, 20L));

        // First request reserves 5 units.
        InventoryReservation originalReservation =
                inventoryService.reserveStock(orderId, productId, 5L);

        // Retry attempts to reserve 8 units.
        assertThatThrownBy(() ->
                inventoryService.reserveStock(orderId, productId, 8L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("different quantity");

        Long reservedQuantity = jdbcTemplate.queryForObject(
                """
                SELECT reserved_quantity
                FROM inventory.inventory
                WHERE product_id = ?
                """,
                Long.class,
                productId);

        Long reservationQuantity = jdbcTemplate.queryForObject(
                """
                SELECT quantity
                FROM inventory.inventory_reservations
                WHERE order_id = ?
                  AND product_id = ?
                """,
                Long.class,
                orderId,
                productId);

        Long reservationCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM inventory.inventory_reservations
                WHERE order_id = ?
                  AND product_id = ?
                """,
                Long.class,
                orderId,
                productId);

        assertThat(originalReservation.getQuantity()).isEqualTo(5L);
        assertThat(reservedQuantity).isEqualTo(5L);
        assertThat(reservationQuantity).isEqualTo(5L);
        assertThat(reservationCount).isEqualTo(1L);
    }


    // ---------------------------------------------------------
    // TEST 4: Concurrent duplicate requests
    // ---------------------------------------------------------

    @Test
    void shouldReserveStockOnlyOnceForConcurrentDuplicateRequests()
            throws Exception {

        Long productId = 910004L;
        Long orderId = 990004L;
        Long quantity = 5L;

        inventoryRepository.saveAndFlush(
                new Inventory(productId, 20L));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch startSignal = new CountDownLatch(1);

        try {

            // Both requests wait for the same start signal.
            Future<InventoryReservation> firstRequest =
                    executor.submit(() -> {
                        startSignal.await();
                        return inventoryService.reserveStock(
                                orderId, productId, quantity);
                    });

            Future<InventoryReservation> secondRequest =
                    executor.submit(() -> {
                        startSignal.await();
                        return inventoryService.reserveStock(
                                orderId, productId, quantity);
                    });

            // Release both requests together.
            startSignal.countDown();

            InventoryReservation firstReservation =
                    firstRequest.get(30, TimeUnit.SECONDS);

            InventoryReservation secondReservation =
                    secondRequest.get(30, TimeUnit.SECONDS);

            // Both calls must return the same reservation.
            assertThat(firstReservation.getId())
                    .isNotNull()
                    .isEqualTo(secondReservation.getId());

            Long onHandQuantity = jdbcTemplate.queryForObject(
                    """
                    SELECT on_hand_quantity
                    FROM inventory.inventory
                    WHERE product_id = ?
                    """,
                    Long.class,
                    productId);

            Long reservedQuantity = jdbcTemplate.queryForObject(
                    """
                    SELECT reserved_quantity
                    FROM inventory.inventory
                    WHERE product_id = ?
                    """,
                    Long.class,
                    productId);

            Long reservationCount = jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*)
                    FROM inventory.inventory_reservations
                    WHERE order_id = ?
                      AND product_id = ?
                    """,
                    Long.class,
                    orderId,
                    productId);

            assertThat(onHandQuantity).isEqualTo(20L);
            assertThat(reservedQuantity).isEqualTo(5L);
            assertThat(reservationCount).isEqualTo(1L);

        } finally {

            executor.shutdownNow();
        }
    }
}

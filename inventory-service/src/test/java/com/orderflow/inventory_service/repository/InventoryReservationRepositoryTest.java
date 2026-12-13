
package com.orderflow.inventory_service.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import com.orderflow.inventory_service.entity.InventoryReservation;
import com.orderflow.inventory_service.enums.ReservationStatus;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true"
})
class InventoryReservationRepositoryTest {

    @Autowired
    private InventoryReservationRepository reservationRepository;

    @Test
    void shouldSaveAndFindReservationsByOrderId() {

        // Arrange
        InventoryReservation reservation =
                new InventoryReservation(1001L, 101L, 2L);

        // Act
        InventoryReservation savedReservation =
                reservationRepository.save(reservation);

        List<InventoryReservation> reservations =
                reservationRepository.findByOrderId(1001L);

        // Assert
        assertThat(savedReservation.getId()).isNotNull();
        assertThat(reservations).hasSize(1);
        assertThat(reservations.get(0).getOrderId()).isEqualTo(1001L);
        assertThat(reservations.get(0).getProductId()).isEqualTo(101L);
        assertThat(reservations.get(0).getQuantity()).isEqualTo(2L);
        assertThat(reservations.get(0).getStatus())
                .isEqualTo(ReservationStatus.RESERVED);
    }

    @Test
    void shouldFindReservationsByOrderIdAndStatus() {

        // Arrange
        InventoryReservation reservation1 =
                new InventoryReservation(2001L, 101L, 2L);

        InventoryReservation reservation2 =
                new InventoryReservation(2001L, 102L, 3L);

        reservation2.release();

        reservationRepository.saveAll(List.of(reservation1, reservation2));

        // Act
        List<InventoryReservation> reservedReservations =
                reservationRepository.findByOrderIdAndStatus(
                        2001L, ReservationStatus.RESERVED);

        // Assert
        assertThat(reservedReservations).hasSize(1);
        assertThat(reservedReservations.get(0).getProductId())
                .isEqualTo(101L);
        assertThat(reservedReservations.get(0).getStatus())
                .isEqualTo(ReservationStatus.RESERVED);
    }
}

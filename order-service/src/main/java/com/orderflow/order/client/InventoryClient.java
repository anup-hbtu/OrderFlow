
package com.orderflow.order.client;

import com.orderflow.order.dto.request.InventoryReservationRequest;
import com.orderflow.order.dto.response.InventoryReservationResponse;
import com.orderflow.order.exception.InventoryConflictException;
import com.orderflow.order.exception.InventoryResourceNotFoundException;
import com.orderflow.order.exception.InventoryServiceException;
import com.orderflow.order.exception.InventoryServiceUnavailableException;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class InventoryClient {

    private final RestClient inventoryRestClient;

    public InventoryClient(
            @Qualifier("inventoryRestClient") RestClient inventoryRestClient) {
        this.inventoryRestClient = inventoryRestClient;
    }

    public InventoryReservationResponse reserveStock(
            InventoryReservationRequest request) {

        try {
            return inventoryRestClient.post()
                    .uri("/api/inventory/reservations")
                    .body(request)
                    .retrieve()
                    .body(InventoryReservationResponse.class);

        } catch (HttpStatusCodeException ex) {
            throw translateInventoryException(
                    ex,
                    "reserve inventory for product ID: " + request.productId());

        } catch (ResourceAccessException ex) {
            throw new InventoryServiceUnavailableException(
                    "Inventory Service is currently unavailable while reserving product ID: "
                            + request.productId(),
                    ex);

        } catch (RestClientException ex) {
            throw new InventoryServiceException(
                    "Unexpected error while communicating with Inventory Service for product ID: "
                            + request.productId(),
                    ex);
        }
    }

    public void releaseReservation(Long reservationId) {

        try {
            inventoryRestClient.post()
                    .uri("/api/inventory/reservations/{reservationId}/release",
                            reservationId)
                    .retrieve()
                    .toBodilessEntity();

        } catch (HttpStatusCodeException ex) {
            throw translateInventoryException(
                    ex,
                    "release inventory reservation ID: " + reservationId);

        } catch (ResourceAccessException ex) {
            throw new InventoryServiceUnavailableException(
                    "Inventory Service is currently unavailable while releasing reservation ID: "
                            + reservationId,
                    ex);

        } catch (RestClientException ex) {
            throw new InventoryServiceException(
                    "Unexpected error while releasing inventory reservation ID: "
                            + reservationId,
                    ex);
        }
    }

    private RuntimeException translateInventoryException(
            HttpStatusCodeException ex,
            String operation) {

        int statusCode = ex.getStatusCode().value();

        if (statusCode == 409) {
            return new InventoryConflictException(
                    "Inventory conflict while attempting to " + operation,
                    ex);
        }

        if (statusCode == 404) {
            return new InventoryResourceNotFoundException(
                    "Inventory resource not found while attempting to " + operation,
                    ex);
        }

        if (ex.getStatusCode().is5xxServerError()) {
            return new InventoryServiceUnavailableException(
                    "Inventory Service returned an unsuccessful response while attempting to "
                            + operation,
                    ex);
        }

        return new InventoryServiceException(
                "Inventory Service returned HTTP " + statusCode
                        + " while attempting to " + operation,
                ex);
    }
}

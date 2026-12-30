
package com.orderflow.order.client;

import com.orderflow.order.dto.response.ProductResponse;
import com.orderflow.order.exception.ProductNotFoundException;
import com.orderflow.order.exception.ProductServiceException;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class ProductClient {

	private final RestClient productRestClient;

	public ProductClient(@Qualifier("productRestClient") RestClient productRestClient) {

		this.productRestClient = productRestClient;
	}

	public ProductResponse getProductById(Long productId) {

		try {

			return productRestClient.get().uri("/api/products/{id}", productId).retrieve().body(ProductResponse.class);

		} catch (HttpClientErrorException.NotFound ex) {

			throw new ProductNotFoundException("Product not found with ID: " + productId);

		} catch (RestClientException ex) {

			throw new ProductServiceException("Unable to communicate with Product Service", ex);
		}
	}
}


package com.orderflow.order.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

	@Bean
	public RestClient productRestClient(@Value("${services.product.base-url}") String productBaseUrl) {

		return RestClient.builder().baseUrl(productBaseUrl).build();
	}

	@Bean
	public RestClient inventoryRestClient(@Value("${services.inventory.base-url}") String inventoryBaseUrl) {

		return RestClient.builder().baseUrl(inventoryBaseUrl).build();
	}
}

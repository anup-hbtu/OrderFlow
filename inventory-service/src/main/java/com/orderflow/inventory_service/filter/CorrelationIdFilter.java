
package com.orderflow.inventory_service.filter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    private static final String CORRELATION_ID_HEADER =
            "X-Correlation-ID";

    private static final String MDC_CORRELATION_ID =
            "correlationId";

    private static final Pattern VALID_CORRELATION_ID =
            Pattern.compile("[A-Za-z0-9._-]{1,64}");

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String correlationId =
                request.getHeader(CORRELATION_ID_HEADER);

        // Accept a valid ID from an upstream service.
        // Otherwise, generate a new one.
        if (correlationId == null
                || !VALID_CORRELATION_ID.matcher(correlationId).matches()) {

            correlationId = UUID.randomUUID().toString();
        }

        try {
            // Make the ID available to logging statements.
            MDC.put(MDC_CORRELATION_ID, correlationId);

            // Return the ID to the client.
            response.setHeader(
                    CORRELATION_ID_HEADER,
                    correlationId);

            filterChain.doFilter(request, response);

        } finally {
            // Important: prevent thread-pool leakage.
            MDC.remove(MDC_CORRELATION_ID);
        }
    }
}

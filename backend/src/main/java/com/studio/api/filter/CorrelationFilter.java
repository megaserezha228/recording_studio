package com.studio.api.filter;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationFilter extends OncePerRequestFilter {
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        String value = req.getHeader("X-Correlation-ID");
        UUID id;
        try {
            id = UUID.fromString(value == null ? "" : value);
        } catch (IllegalArgumentException e) {
            id = UUID.randomUUID();
        }
        try (var ignored = MDC.putCloseable("correlationId", id.toString())) {
            res.setHeader("X-Correlation-ID", id.toString());
            chain.doFilter(req, res);
        }
    }
}

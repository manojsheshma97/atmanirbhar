package dev.atmanirbhar;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.HashMap;

/** Turns away an address that sends far more requests than people do. Counted in memory, so it stays cheap. */
@Component
@Order(0)
class FloodGuard extends OncePerRequestFilter {
    static final int MAX_PER_MINUTE = 600;

    private final ClientAddress addresses;
    private Map<String, Integer> counts = new HashMap<>();
    private long minute;

    FloodGuard(ClientAddress addresses) {
        this.addresses = addresses;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (allows(addresses.of(request), System.nanoTime() / 60_000_000_000L)) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(429);
        response.setHeader(HttpHeaders.RETRY_AFTER, "60");
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter().write("{\"status\":429,\"code\":\"too_many\"}");
    }

    synchronized boolean allows(String address, long now) {
        if (now != minute) { // a new minute starts empty, so the list cannot keep growing
            minute = now;
            counts = new HashMap<>();
        }
        return counts.merge(address, 1, Integer::sum) <= MAX_PER_MINUTE;
    }
}

package io.pulseroute.product;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.concurrent.ThreadLocalRandom;

@Component @Profile("chaos")
public class ChaosRequestFilter extends OncePerRequestFilter {
    private final ChaosState state;
    public ChaosRequestFilter(ChaosState state) { this.state=state; }
    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        if (request.getRequestURI().startsWith("/chaos/")) { chain.doFilter(request, response); return; }
        try { Thread.sleep(state.latencyMs()); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); response.sendError(503, "Request interrupted"); return; }
        if (ThreadLocalRandom.current().nextInt(100) < state.errorPercent()) { response.sendError(500, "Injected chaos failure"); return; }
        chain.doFilter(request, response);
    }
}

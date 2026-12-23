package io.pulseroute.gateway;

import io.pulseroute.lb.InstanceStatsRepository;
import io.pulseroute.lb.StrategyRegistry;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.util.UUID;

@Component
public class GatewayTrackingFilter implements GlobalFilter, Ordered {
    private final InstanceStatsRepository stats;
    private final StrategyRegistry strategies;
    private final PulseRouteMetrics metrics;
    public GatewayTrackingFilter(InstanceStatsRepository stats, StrategyRegistry strategies, PulseRouteMetrics metrics) { this.stats = stats; this.strategies = strategies; this.metrics=metrics; }

    // Run immediately after ReactiveLoadBalancerClientFilter (10150), when the
    // exchange URL contains the selected concrete instance instead of lb://service.
    @Override public int getOrder() { return 10151; }

    @Override public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String requestId = exchange.getRequest().getHeaders().getFirst("X-Request-Id");
        if (requestId == null || requestId.isBlank()) requestId = UUID.randomUUID().toString();
        final String responseRequestId = requestId;
        ServerHttpRequest request = exchange.getRequest().mutate().headers(headers -> headers.set("X-Request-Id", responseRequestId)).build();
        ServerWebExchange tracked = exchange.mutate().request(request).build();

        Route route = tracked.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        URI target = tracked.getAttribute(ServerWebExchangeUtils.GATEWAY_REQUEST_URL_ATTR);
        if (route == null || target == null || target.getHost() == null) return chain.filter(tracked);
        String serviceId = route.getUri().getHost();
        if (serviceId == null) return chain.filter(tracked);
        InstanceStatsRepository.InstanceStats instance = stats.start(serviceId, target.getHost(), target.getPort());
        String instanceLabel = target.getHost() + ":" + target.getPort();
        metrics.bind(serviceId, instanceLabel, instance);
        String algorithm = strategies.current(serviceId);
        long startedAt = System.nanoTime();
        tracked.getResponse().beforeCommit(() -> {
            tracked.getResponse().getHeaders().set("X-Request-Id", responseRequestId);
            tracked.getResponse().getHeaders().set("X-Served-By", target.getHost() + ":" + target.getPort());
            tracked.getResponse().getHeaders().set("X-Algorithm", algorithm);
            return Mono.empty();
        });
        return chain.filter(tracked).doFinally(signal -> {
            HttpStatusCode status = tracked.getResponse().getStatusCode();
            boolean failed = signal == reactor.core.publisher.SignalType.ON_ERROR || (status != null && status.is5xxServerError());
            long elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L;
            stats.finish(instance, elapsedMs, failed, 0.3);
            metrics.complete(serviceId, instanceLabel, algorithm, elapsedMs, failed);
        });
    }
}

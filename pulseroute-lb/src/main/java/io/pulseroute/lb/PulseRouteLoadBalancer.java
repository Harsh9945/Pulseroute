package io.pulseroute.lb;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.DefaultResponse;
import org.springframework.cloud.client.loadbalancer.EmptyResponse;
import org.springframework.cloud.client.loadbalancer.Request;
import org.springframework.cloud.client.loadbalancer.Response;
import org.springframework.cloud.loadbalancer.core.ReactorServiceInstanceLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import reactor.core.publisher.Mono;

public class PulseRouteLoadBalancer implements ReactorServiceInstanceLoadBalancer {
    private final String serviceId;
    private final ObjectProvider<ServiceInstanceListSupplier> supplier;
    private final StrategyRegistry strategies;
    private final InstanceStatsRepository stats;
    public PulseRouteLoadBalancer(String serviceId, ObjectProvider<ServiceInstanceListSupplier> supplier,
                                  StrategyRegistry strategies, InstanceStatsRepository stats) {
        this.serviceId = serviceId; this.supplier = supplier; this.strategies = strategies; this.stats = stats;
    }
    @Override public Mono<Response<ServiceInstance>> choose(Request request) {
        ServiceInstanceListSupplier source = supplier.getIfAvailable();
        if (source == null) return Mono.just(new EmptyResponse());
        return source.get(request).next().map(instances -> {
            if (instances.isEmpty()) return new EmptyResponse();
            stats.clearMissing(serviceId, instances);
            var eligible = stats.eligible(serviceId, instances);
            var candidates = eligible.isEmpty() ? instances : eligible;
            ServiceInstance selected = strategies.forService(serviceId).select(candidates, stats);
            stats.register(serviceId, selected);
            return new DefaultResponse(selected);
        });
    }
}

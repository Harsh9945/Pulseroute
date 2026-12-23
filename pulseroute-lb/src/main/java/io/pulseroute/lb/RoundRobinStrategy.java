package io.pulseroute.lb;

import org.springframework.cloud.client.ServiceInstance;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class RoundRobinStrategy implements LoadBalancingStrategy {
    private final ConcurrentHashMap<String, AtomicInteger> counters = new ConcurrentHashMap<>();
    @Override public String name() { return "ROUND_ROBIN"; }
    @Override public ServiceInstance select(List<ServiceInstance> instances, InstanceStatsRepository stats) {
        List<ServiceInstance> sorted = instances.stream().sorted(java.util.Comparator.comparing(ServiceInstance::getInstanceId)).toList();
        AtomicInteger counter = counters.computeIfAbsent(sorted.getFirst().getServiceId(), ignored -> new AtomicInteger());
        return sorted.get(Math.floorMod(counter.getAndIncrement(), sorted.size()));
    }
}

package io.pulseroute.lb;

import org.springframework.cloud.client.ServiceInstance;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class LeastConnectionsStrategy implements LoadBalancingStrategy {
    @Override public String name() { return "LEAST_CONNECTIONS"; }
    @Override public ServiceInstance select(List<ServiceInstance> instances, InstanceStatsRepository stats) {
        int minimum = Integer.MAX_VALUE;
        List<ServiceInstance> candidates = new ArrayList<>();
        for (ServiceInstance instance : instances) {
            int active = stats.get(instance.getServiceId(), instance).active.get();
            if (active < minimum) {
                minimum = active;
                candidates.clear();
                candidates.add(instance);
            } else if (active == minimum) {
                candidates.add(instance);
            }
        }
        return candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
    }
}

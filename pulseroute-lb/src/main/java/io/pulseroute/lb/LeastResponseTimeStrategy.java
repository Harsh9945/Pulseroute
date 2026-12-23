package io.pulseroute.lb;

import org.springframework.cloud.client.ServiceInstance;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class LeastResponseTimeStrategy implements LoadBalancingStrategy {
    @Override public String name() { return "LEAST_RESPONSE_TIME"; }
    @Override public ServiceInstance select(List<ServiceInstance> instances, InstanceStatsRepository stats) {
        double minimum = Double.POSITIVE_INFINITY;
        List<ServiceInstance> candidates = new ArrayList<>();
        for (ServiceInstance instance : instances) {
            double latency = stats.get(instance.getServiceId(), instance).ewmaLatencyMs;
            if (latency < minimum) {
                minimum = latency;
                candidates.clear();
                candidates.add(instance);
            } else if (Double.compare(latency, minimum) == 0) {
                candidates.add(instance);
            }
        }
        return candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
    }
}

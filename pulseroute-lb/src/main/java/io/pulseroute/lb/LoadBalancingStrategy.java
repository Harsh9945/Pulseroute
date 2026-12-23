package io.pulseroute.lb;

import org.springframework.cloud.client.ServiceInstance;
import java.util.List;

public interface LoadBalancingStrategy {
    String name();
    ServiceInstance select(List<ServiceInstance> instances, InstanceStatsRepository stats);
}

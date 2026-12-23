package io.pulseroute.lb;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.ServiceInstance;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class AdaptiveStrategyConcurrencyTest {
    private final List<ServiceInstance> instances = List.of(
            new DefaultServiceInstance("one", "PRODUCT-SERVICE", "10.0.0.1", 8080, false),
            new DefaultServiceInstance("two", "PRODUCT-SERVICE", "10.0.0.2", 8080, false),
            new DefaultServiceInstance("three", "PRODUCT-SERVICE", "10.0.0.3", 8080, false));

    @Test
    void leastConnectionsSelectsWhenScoresChangeBetweenReads() {
        assertNotNull(new LeastConnectionsStrategy().select(instances, new ChangingStats()));
    }

    @Test
    void leastResponseTimeSelectsWhenScoresChangeBetweenReads() {
        assertNotNull(new LeastResponseTimeStrategy().select(instances, new ChangingStats()));
    }

    private static final class ChangingStats extends InstanceStatsRepository {
        private final AtomicInteger reads = new AtomicInteger();
        private final InstanceStats initial = new InstanceStats();
        private final InstanceStats changed = new InstanceStats();

        private ChangingStats() {
            initial.active.set(0);
            changed.active.set(1);
            initial.ewmaLatencyMs = 100;
            changed.ewmaLatencyMs = 200;
        }

        @Override
        public InstanceStats get(String service, ServiceInstance instance) {
            return reads.incrementAndGet() <= instancesSize() ? initial : changed;
        }

        private int instancesSize() {
            return 3;
        }
    }
}

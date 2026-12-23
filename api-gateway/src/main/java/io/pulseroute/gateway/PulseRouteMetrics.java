package io.pulseroute.gateway;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.pulseroute.lb.InstanceStatsRepository;
import org.springframework.stereotype.Component;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class PulseRouteMetrics {
    private final MeterRegistry registry;
    private final Set<String> registeredGauges = ConcurrentHashMap.newKeySet();
    public PulseRouteMetrics(MeterRegistry registry) { this.registry=registry; }
    public void bind(String service, String instance, InstanceStatsRepository.InstanceStats state) {
        if (state == null) return;
        String key=service + ":" + instance;
        if (registeredGauges.add(key)) {
            registry.gauge("pulseroute_active_requests", java.util.List.of(io.micrometer.core.instrument.Tag.of("service", service), io.micrometer.core.instrument.Tag.of("instance", instance)), state, s -> s.activeRequests());
            registry.gauge("pulseroute_instance_ewma_latency_ms", java.util.List.of(io.micrometer.core.instrument.Tag.of("service", service), io.micrometer.core.instrument.Tag.of("instance", instance)), state, s -> s.ewmaLatencyMs());
        }
    }
    public void complete(String service, String instance, String algorithm, long elapsedMs, boolean failed) {
        String outcome=failed ? "failure" : "success";
        registry.counter("pulseroute_requests_total", "service", service, "instance", instance, "algorithm", algorithm, "outcome", outcome).increment();
        Timer.builder("pulseroute_request_duration").tags("service", service, "instance", instance, "algorithm", algorithm)
                .publishPercentileHistogram().serviceLevelObjectives(Duration.ofMillis(5), Duration.ofMillis(10), Duration.ofMillis(25), Duration.ofMillis(50),
                        Duration.ofMillis(100), Duration.ofMillis(250), Duration.ofMillis(500), Duration.ofSeconds(1), Duration.ofMillis(2500))
                .register(registry).record(Duration.ofMillis(elapsedMs));
    }
}

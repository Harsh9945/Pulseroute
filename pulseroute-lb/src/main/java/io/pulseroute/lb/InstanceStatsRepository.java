package io.pulseroute.lb;

import org.springframework.cloud.client.ServiceInstance;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.LongAdder;

public class InstanceStatsRepository {
    private final ConcurrentHashMap<String, InstanceStats> values = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> addressToId = new ConcurrentHashMap<>();
    private String key(String service, ServiceInstance instance) { return service + ":" + instance.getInstanceId(); }
    public InstanceStats get(String service, ServiceInstance instance) { return values.computeIfAbsent(key(service, instance), ignored -> new InstanceStats()); }
    public void register(String service, ServiceInstance instance) {
        get(service, instance);
        addressToId.put(address(service, instance.getHost(), instance.getPort()), instance.getInstanceId());
    }
    public InstanceStats start(String service, String host, int port) {
        String id = addressToId.get(address(service, host, port));
        if (id == null) return null;
        InstanceStats state = values.get(service + ":" + id);
        if (state != null) { state.active.incrementAndGet(); state.requests.increment(); }
        return state;
    }
    public void finish(InstanceStats state, long elapsedMs, boolean failed, double alpha) {
        if (state == null) return;
        state.active.updateAndGet(value -> Math.max(0, value - 1));
        state.record(elapsedMs, failed, alpha);
    }
    public int activeRequests(InstanceStats state) { return state == null ? 0 : state.active.get(); }
    public List<ServiceInstance> eligible(String service, List<ServiceInstance> instances) {
        long now = System.currentTimeMillis();
        return instances.stream().filter(instance -> {
            InstanceStats state = get(service, instance);
            if (state.excludedUntil == 0) return true;
            if (now < state.excludedUntil) return false;
            return state.trialInProgress.compareAndSet(false, true);
        }).toList();
    }
    public List<InstanceView> snapshot(String service) {
        return values.entrySet().stream().filter(e -> e.getKey().startsWith(service + ":"))
                .map(e -> new InstanceView(e.getKey().substring(service.length() + 1), e.getValue().active.get(), e.getValue().requests.sum(),
                        e.getValue().failures.sum(), e.getValue().ewmaLatencyMs, e.getValue().averageLatency(), e.getValue().p95Latency(),
                        e.getValue().excludedUntil > System.currentTimeMillis()))
                .sorted(Comparator.comparing(InstanceView::instanceId)).toList();
    }
    public void reset(String service) { values.keySet().removeIf(key -> key.startsWith(service + ":")); addressToId.keySet().removeIf(key -> key.startsWith(service + ":")); }
    public void clearMissing(String service, List<ServiceInstance> instances) {
        var current = instances.stream().map(ServiceInstance::getInstanceId).collect(java.util.stream.Collectors.toSet());
        values.keySet().removeIf(key -> key.startsWith(service + ":") && !current.contains(key.substring(service.length() + 1)));
        addressToId.keySet().removeIf(key -> key.startsWith(service + ":") && !current.contains(addressToId.get(key)));
    }
    private String address(String service, String host, int port) { return service + ":" + host + ":" + port; }
    public static final class InstanceStats {
        final AtomicInteger active = new AtomicInteger();
        final LongAdder requests = new LongAdder();
        final LongAdder failures = new LongAdder();
        final AtomicBoolean trialInProgress = new AtomicBoolean();
        private final long[] samples = new long[1000];
        private int sampleCount, sampleCursor, consecutiveFailures;
        private long cooldownMs = 15000;
        volatile long excludedUntil;
        volatile double ewmaLatencyMs = 100.0;
        public int activeRequests() { return active.get(); }
        public double ewmaLatencyMs() { return ewmaLatencyMs; }
        synchronized void record(long latencyMs, boolean failed, double alpha) {
            ewmaLatencyMs = alpha * latencyMs + (1.0 - alpha) * ewmaLatencyMs;
            samples[sampleCursor] = latencyMs; sampleCursor = (sampleCursor + 1) % samples.length; sampleCount = Math.min(sampleCount + 1, samples.length);
            trialInProgress.set(false);
            if (failed) {
                failures.increment(); consecutiveFailures++;
                if (consecutiveFailures >= 3 || excludedUntil > 0) { excludedUntil = System.currentTimeMillis() + cooldownMs; cooldownMs = Math.min(60000, cooldownMs * 2); }
            } else { consecutiveFailures = 0; excludedUntil = 0; cooldownMs = 15000; }
        }
        synchronized double averageLatency() { if (sampleCount == 0) return 0; long sum=0; for(int i=0;i<sampleCount;i++) sum+=samples[i]; return (double)sum/sampleCount; }
        synchronized double p95Latency() { if(sampleCount==0) return 0; long[] sorted=java.util.Arrays.copyOf(samples,sampleCount); java.util.Arrays.sort(sorted); return sorted[(int)Math.ceil(sorted.length*0.95)-1]; }
    }
    public record InstanceView(String instanceId, int activeRequests, long totalRequests, long failedRequests, double ewmaLatencyMs,
                               double averageLatencyMs, double p95LatencyMs, boolean excluded) {}
}

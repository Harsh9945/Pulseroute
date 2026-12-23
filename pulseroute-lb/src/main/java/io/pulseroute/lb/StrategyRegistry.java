package io.pulseroute.lb;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

public class StrategyRegistry {
    private final Map<String, LoadBalancingStrategy> strategies;
    private final ConcurrentHashMap<String, AtomicReference<String>> active = new ConcurrentHashMap<>();
    private final String defaultName;
    public StrategyRegistry(List<LoadBalancingStrategy> strategies, String defaultName) {
        this.strategies = strategies.stream().collect(java.util.stream.Collectors.toUnmodifiableMap(s -> normalize(s.name()), s -> s));
        this.defaultName = normalize(defaultName);
        if (!this.strategies.containsKey(this.defaultName)) throw new IllegalArgumentException("Unknown default algorithm: " + defaultName);
    }
    public LoadBalancingStrategy forService(String service) {
        String name = active.computeIfAbsent(service, ignored -> new AtomicReference<>(defaultName)).get();
        return strategies.get(name);
    }
    public String current(String service) { return active.computeIfAbsent(service, ignored -> new AtomicReference<>(defaultName)).get(); }
    public void set(String service, String name) {
        String normalized = normalize(name);
        if (!strategies.containsKey(normalized)) throw new IllegalArgumentException("Unsupported algorithm: " + name);
        active.computeIfAbsent(service, ignored -> new AtomicReference<>(defaultName)).set(normalized);
    }
    public List<String> names() { return strategies.values().stream().map(LoadBalancingStrategy::name).sorted().toList(); }
    private static String normalize(String value) { return value.trim().replace('-', '_').replace(' ', '_').toUpperCase(Locale.ROOT); }
}

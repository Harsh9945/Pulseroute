package io.pulseroute.gateway;

import io.pulseroute.lb.InstanceStatsRepository;
import io.pulseroute.lb.StrategyRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Map;

@RestController
@RequestMapping("/admin/lb")
public class LoadBalancerAdminController {
    private final StrategyRegistry strategies;
    private final InstanceStatsRepository stats;
    private final String[] keys;
    public LoadBalancerAdminController(StrategyRegistry strategies, InstanceStatsRepository stats,
            @Value("${pulseroute.admin.keys:}") String configuredKeys) {
        this.strategies = strategies; this.stats = stats;
        this.keys = Arrays.stream(configuredKeys.split(",")).map(String::trim).filter(s -> !s.isBlank()).toArray(String[]::new);
    }
    @GetMapping("/algorithms") public Map<String, Object> algorithms(@RequestHeader(value="X-Admin-Key", required=false) String key) {
        authorize(key); return Map.of("algorithms", strategies.names());
    }
    @GetMapping("/{service}/algorithm") public Map<String, String> current(@PathVariable String service,
            @RequestHeader(value="X-Admin-Key", required=false) String key) {
        authorize(key); return Map.of("service", service, "algorithm", strategies.current(service));
    }
    @PutMapping("/{service}/algorithm") public Map<String, String> change(@PathVariable String service,
            @RequestBody AlgorithmRequest request, @RequestHeader(value="X-Admin-Key", required=false) String key) {
        authorize(key);
        try { strategies.set(service, request.algorithm()); }
        catch (IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage()); }
        return Map.of("service", service, "algorithm", strategies.current(service));
    }
    @GetMapping("/{service}/stats") public Map<String, Object> snapshot(@PathVariable String service,
            @RequestHeader(value="X-Admin-Key", required=false) String key) {
        authorize(key); return Map.of("service", service, "algorithm", strategies.current(service), "instances", stats.snapshot(service));
    }
    @PostMapping("/{service}/reset") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@PathVariable String service, @RequestHeader(value="X-Admin-Key", required=false) String key) {
        authorize(key); stats.reset(service);
    }
    private void authorize(String supplied) {
        if (Arrays.stream(keys).anyMatch(key -> key.startsWith("local-pulseroute-admin-key-change-before-use"))) {
            throw new IllegalStateException("The default PulseRoute admin key is a development placeholder; configure PULSEROUTE_ADMIN_KEYS before enabling admin endpoints.");
        }
        if (supplied == null || keys.length == 0 || Arrays.stream(keys).noneMatch(k -> MessageDigest.isEqual(k.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8)))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid admin key");
        }
    }
    public record AlgorithmRequest(String algorithm) {}
}

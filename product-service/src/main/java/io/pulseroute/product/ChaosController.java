package io.pulseroute.product;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Map;

@RestController @Profile("chaos") @RequestMapping("/chaos")
public class ChaosController {
    private final ChaosState state;
    private final String[] adminKeys;
    public ChaosController(ChaosState state, @Value("${PULSEROUTE_ADMIN_KEYS:}") String configuredKeys) {
        this.state=state; this.adminKeys=Arrays.stream(configuredKeys.split(",")).map(String::trim).filter(s -> !s.isBlank()).toArray(String[]::new);
    }
    @PostMapping("/latency") public Map<String, Object> latency(@RequestParam long ms, @RequestHeader(value="X-Admin-Key", required=false) String key) {
        authorize(key); if (ms < 0 || ms > 10000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ms must be between 0 and 10000");
        state.setLatency(ms); return status();
    }
    @PostMapping("/error-rate") public Map<String, Object> errorRate(@RequestParam int pct, @RequestHeader(value="X-Admin-Key", required=false) String key) {
        authorize(key); if (pct < 0 || pct > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "pct must be between 0 and 100");
        state.setErrorPercent(pct); return status();
    }
    @PostMapping("/reset") public Map<String, Object> reset(@RequestHeader(value="X-Admin-Key", required=false) String key) { authorize(key); state.reset(); return status(); }
    private Map<String, Object> status() { return Map.of("latencyMs", state.latencyMs(), "errorPercent", state.errorPercent()); }
    private void authorize(String supplied) {
        if (supplied == null || adminKeys.length == 0 || Arrays.stream(adminKeys).noneMatch(k -> MessageDigest.isEqual(k.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8))))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid admin key");
    }
}

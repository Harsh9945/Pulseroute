package io.pulseroute.product;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

@Component @Profile("chaos")
public class ChaosState {
    private final AtomicLong latencyMs = new AtomicLong();
    private final AtomicInteger errorPercent = new AtomicInteger();
    public long latencyMs() { return latencyMs.get(); }
    public int errorPercent() { return errorPercent.get(); }
    public void setLatency(long value) { latencyMs.set(value); }
    public void setErrorPercent(int value) { errorPercent.set(value); }
    public void reset() { latencyMs.set(0); errorPercent.set(0); }
}

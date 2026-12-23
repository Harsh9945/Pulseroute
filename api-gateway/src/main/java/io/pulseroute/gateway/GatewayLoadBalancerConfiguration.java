package io.pulseroute.gateway;

import io.pulseroute.lb.InstanceStatsRepository;
import io.pulseroute.lb.LeastConnectionsStrategy;
import io.pulseroute.lb.LeastResponseTimeStrategy;
import io.pulseroute.lb.LoadBalancingStrategy;
import io.pulseroute.lb.RoundRobinStrategy;
import io.pulseroute.lb.StrategyRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class GatewayLoadBalancerConfiguration {
    @Bean InstanceStatsRepository instanceStatsRepository() { return new InstanceStatsRepository(); }
    @Bean RoundRobinStrategy roundRobinStrategy() { return new RoundRobinStrategy(); }
    @Bean LeastConnectionsStrategy leastConnectionsStrategy() { return new LeastConnectionsStrategy(); }
    @Bean LeastResponseTimeStrategy leastResponseTimeStrategy() { return new LeastResponseTimeStrategy(); }
    @Bean StrategyRegistry strategyRegistry(List<LoadBalancingStrategy> strategies,
            @Value("${pulseroute.loadbalancer.default-algorithm:ROUND_ROBIN}") String defaultName) {
        return new StrategyRegistry(strategies, defaultName);
    }
}

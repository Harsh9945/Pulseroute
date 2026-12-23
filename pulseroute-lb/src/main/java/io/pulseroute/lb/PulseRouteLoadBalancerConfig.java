package io.pulseroute.lb;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.cloud.loadbalancer.core.ReactorServiceInstanceLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

public class PulseRouteLoadBalancerConfig {
    @Bean
    ReactorServiceInstanceLoadBalancer pulseRouteLoadBalancer(Environment environment,
            LoadBalancerClientFactory factory, StrategyRegistry strategies, InstanceStatsRepository stats) {
        String serviceId = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
        ObjectProvider<ServiceInstanceListSupplier> supplier = factory.getLazyProvider(serviceId, ServiceInstanceListSupplier.class);
        return new PulseRouteLoadBalancer(serviceId, supplier, strategies, stats);
    }
}

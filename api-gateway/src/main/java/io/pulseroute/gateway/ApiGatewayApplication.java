package io.pulseroute.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClients;
import io.pulseroute.lb.PulseRouteLoadBalancerConfig;

@SpringBootApplication
@LoadBalancerClients(defaultConfiguration = PulseRouteLoadBalancerConfig.class)
public class ApiGatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}

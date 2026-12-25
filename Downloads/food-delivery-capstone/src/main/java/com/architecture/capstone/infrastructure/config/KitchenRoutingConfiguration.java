package com.architecture.capstone.infrastructure.config;

import com.architecture.capstone.domain.routing.KitchenRoutingStrategy;
import com.architecture.capstone.domain.routing.KitchenRoutingStrategyFactory;
import com.architecture.capstone.domain.routing.RoutingPolicy;
import com.architecture.capstone.infrastructure.routing.MeteredRoutingStrategyDecorator;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** Composition root: Factory picks the Strategy from config, Decorator adds metrics. */
@Configuration
@EnableAsync
public class KitchenRoutingConfiguration {

    @Bean
    public KitchenRoutingStrategy kitchenRoutingStrategy(
            @Value("${kitchen.routing.policy:LOAD_BALANCED}") RoutingPolicy policy, MeterRegistry registry) {
        return new MeteredRoutingStrategyDecorator(KitchenRoutingStrategyFactory.create(policy), registry);
    }
}

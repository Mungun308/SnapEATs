package com.architecture.capstone.infrastructure.routing;

import com.architecture.capstone.domain.model.KitchenStation;
import com.architecture.capstone.domain.model.MenuCategory;
import com.architecture.capstone.domain.routing.KitchenRoutingStrategy;
import com.architecture.capstone.domain.routing.RoutingPolicy;
import com.architecture.capstone.domain.vo.StationLoad;
import io.micrometer.core.instrument.MeterRegistry;

/**
 * GoF <b>Decorator</b> (Structural): wraps any KitchenRoutingStrategy and adds a Micrometer counter
 * {@code kitchen.routing.decisions{station,policy}} without the strategy or the domain knowing.
 * Visible at /actuator/metrics/kitchen.routing.decisions.
 */
public final class MeteredRoutingStrategyDecorator implements KitchenRoutingStrategy {

    private final KitchenRoutingStrategy delegate;
    private final MeterRegistry registry;

    public MeteredRoutingStrategyDecorator(KitchenRoutingStrategy delegate, MeterRegistry registry) {
        this.delegate = delegate;
        this.registry = registry;
    }

    @Override
    public KitchenStation selectStation(MenuCategory category, StationLoad currentLoad) {
        KitchenStation station = delegate.selectStation(category, currentLoad);
        registry.counter("kitchen.routing.decisions",
                "station", station.name(), "policy", delegate.policy().name()).increment();
        return station;
    }

    @Override
    public RoutingPolicy policy() {
        return delegate.policy();
    }
}

package com.architecture.capstone.domain.routing;

import java.util.Objects;

/**
 * GoF <b>Factory</b> (Creational): hides which concrete Strategy class belongs to a policy name,
 * so configuration (application.yml) only speaks the business word, never a class name.
 */
public final class KitchenRoutingStrategyFactory {

    private KitchenRoutingStrategyFactory() {
    }

    public static KitchenRoutingStrategy create(RoutingPolicy policy) {
        Objects.requireNonNull(policy, "routing policy must not be null");
        return switch (policy) {
            case CATEGORY_BASED -> new CategoryBasedRoutingStrategy();
            case LOAD_BALANCED -> new LoadBalancedRoutingStrategy();
        };
    }
}

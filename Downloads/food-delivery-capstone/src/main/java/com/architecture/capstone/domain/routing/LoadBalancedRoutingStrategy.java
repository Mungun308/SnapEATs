package com.architecture.capstone.domain.routing;

import com.architecture.capstone.domain.model.KitchenStation;
import com.architecture.capstone.domain.model.MenuCategory;
import com.architecture.capstone.domain.vo.StationLoad;

import java.util.Comparator;

/**
 * Concrete Strategy: chooses the capable station with the fewest queued lines.
 * Ties are broken in favour of the primary station (capableStations is ordered primary-first).
 */
public final class LoadBalancedRoutingStrategy implements KitchenRoutingStrategy {

    @Override
    public KitchenStation selectStation(MenuCategory category, StationLoad currentLoad) {
        return category.capableStations().stream()
                .min(Comparator.comparingInt(currentLoad::queuedAt)) // stream min is stable -> primary wins ties
                .orElseThrow();
    }

    @Override
    public RoutingPolicy policy() {
        return RoutingPolicy.LOAD_BALANCED;
    }
}

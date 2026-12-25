package com.architecture.capstone.domain.routing;

import com.architecture.capstone.domain.model.KitchenStation;
import com.architecture.capstone.domain.model.MenuCategory;
import com.architecture.capstone.domain.vo.StationLoad;

/** Concrete Strategy: static mapping category -> primary station. */
public final class CategoryBasedRoutingStrategy implements KitchenRoutingStrategy {

    @Override
    public KitchenStation selectStation(MenuCategory category, StationLoad currentLoad) {
        return category.primaryStation();
    }

    @Override
    public RoutingPolicy policy() {
        return RoutingPolicy.CATEGORY_BASED;
    }
}

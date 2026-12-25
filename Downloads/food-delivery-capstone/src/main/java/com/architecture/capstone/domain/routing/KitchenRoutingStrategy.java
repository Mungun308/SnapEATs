package com.architecture.capstone.domain.routing;

import com.architecture.capstone.domain.model.KitchenStation;
import com.architecture.capstone.domain.model.MenuCategory;
import com.architecture.capstone.domain.vo.StationLoad;

/**
 * GoF <b>Strategy</b>: the algorithm that decides which kitchen station prepares a given item.
 * Swappable at configuration time without touching the FoodOrder aggregate.
 */
public interface KitchenRoutingStrategy {

    KitchenStation selectStation(MenuCategory category, StationLoad currentLoad);

    RoutingPolicy policy();
}
